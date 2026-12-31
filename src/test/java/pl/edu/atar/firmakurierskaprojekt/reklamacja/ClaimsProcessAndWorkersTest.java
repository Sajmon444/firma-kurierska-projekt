package pl.edu.atar.firmakurierskaprojekt.reklamacja;

import io.camunda.client.api.response.ActivatedJob;
import io.camunda.client.exception.JobError;
import io.camunda.zeebe.model.bpmn.Bpmn;
import io.camunda.zeebe.model.bpmn.BpmnModelInstance;
import io.camunda.zeebe.model.bpmn.instance.ExclusiveGateway;
import io.camunda.zeebe.model.bpmn.instance.Process;
import io.camunda.zeebe.model.bpmn.instance.SequenceFlow;
import io.camunda.zeebe.model.bpmn.instance.ServiceTask;
import io.camunda.zeebe.model.bpmn.instance.zeebe.ZeebeTaskDefinition;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.ClassPathResource;
import pl.edu.atar.firmakurierskaprojekt.reklamacja.archiwizacjaipowiadomienia.service.ClaimNotificationService;
import pl.edu.atar.firmakurierskaprojekt.reklamacja.archiwizacjaipowiadomienia.worker.ClaimNotificationWorker;
import pl.edu.atar.firmakurierskaprojekt.reklamacja.jpa.ClaimEntity;
import pl.edu.atar.firmakurierskaprojekt.reklamacja.jpa.ClaimRepository;
import pl.edu.atar.firmakurierskaprojekt.reklamacja.jpa.ClaimStatus;
import pl.edu.atar.firmakurierskaprojekt.reklamacja.klasyfikacjaai.service.ClaimClassificationService;
import pl.edu.atar.firmakurierskaprojekt.reklamacja.klasyfikacjaai.worker.ClaimClassificationWorker;
import pl.edu.atar.firmakurierskaprojekt.reklamacja.rozpatrzenieiwyplata.service.ClaimDecisionService;
import pl.edu.atar.firmakurierskaprojekt.reklamacja.rozpatrzenieiwyplata.worker.ClaimDecisionWorker;

import java.io.InputStream;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * Testy definicji modelu BPMN {@code reklamacja.bpmn} oraz workerów obsługujących proces {@code Process_Claims}.
 */
@Tag("common")
class ClaimsProcessAndWorkersTest {

    @Test
    void shouldValidateClaimsBpmnModelTasksAndGateways() throws Exception {
        ClassPathResource resource = new ClassPathResource("bpmn/reklamacja.bpmn");
        BpmnModelInstance modelInstance;
        try (InputStream is = resource.getInputStream()) {
            modelInstance = Bpmn.readModelFromStream(is);
        }

        Process process = modelInstance.getModelElementById("Process_Claims");
        assertThat(process).isNotNull();
        assertThat(process.isExecutable()).isTrue();

        Map<String, String> expectedTasks = Map.of(
                "Task_AIClassification", "ai-claim-classification",
                "Task_DroolsDamage", "drools-damage-validation",
                "Task_DroolsLoss", "drools-loss-validation",
                "Task_DroolsDelay", "drools-delay-validation",
                "Task_AutoApprove", "claim-auto-approve",
                "Task_AutoReject", "claim-auto-reject",
                "Task_Payout", "claim-payout",
                "Task_SaveArchiveApproved", "claim-archive",
                "Task_NotifyApproved", "claim-notify-approval"
        );

        expectedTasks.forEach((taskId, expectedType) -> {
            ServiceTask task = modelInstance.getModelElementById(taskId);
            assertThat(task).as("ServiceTask %s", taskId).isNotNull();
            ZeebeTaskDefinition def = task.getSingleExtensionElement(ZeebeTaskDefinition.class);
            assertThat(def).isNotNull();
            assertThat(def.getType()).isEqualTo(expectedType);
        });

        ServiceTask notifyReject = modelInstance.getModelElementById("Task_NotifyReject");
        assertThat(notifyReject.getSingleExtensionElement(ZeebeTaskDefinition.class).getType())
                .isEqualTo("claim-notify-rejection");

        SequenceFlow aiCertain = modelInstance.getModelElementById("F_AI_Certain");
        assertThat(aiCertain.getConditionExpression().getTextContent())
                .contains("claimCategory = \"DAMAGE\"")
                .doesNotContain("claimCategory != null");

        ExclusiveGateway qualGateway = modelInstance.getModelElementById("Gateway_ClaimQualification");
        assertThat(qualGateway.getDefault().getId()).isEqualTo("F_ManualReview");
    }

    @Test
    void shouldClassifyDecideArchiveAndRaiseJobErrorOnMissingClaim() {
        ClaimRepository repository = mock(ClaimRepository.class);
        when(repository.getByIdOrThrow(anyMissingId(repository, 999L)))
                .thenThrow(new IllegalArgumentException("Nie znaleziono reklamacji o ID: 999"));

        ClaimEntity claim = ClaimEntity.builder()
                .id(10L)
                .packageId(5L)
                .claimantLogin("jan")
                .description("Paczka przyszła pognieciona i uszkodzona")
                .status(ClaimStatus.SUBMITTED)
                .build();
        when(repository.findById(10L)).thenReturn(Optional.of(claim));
        when(repository.getByIdOrThrow(10L)).thenCallRealMethod();

        ClaimClassificationWorker classificationWorker = new ClaimClassificationWorker(
                new ClaimClassificationService(repository)
        );
        ClaimDecisionWorker decisionWorker = new ClaimDecisionWorker(
                new ClaimDecisionService(repository)
        );
        ClaimNotificationWorker notificationWorker = new ClaimNotificationWorker(
                new ClaimNotificationService(repository)
        );

        ActivatedJob job = mock(ActivatedJob.class);
        when(job.getVariablesAsMap()).thenReturn(Map.of("claimId", 10L));
        when(job.getProcessInstanceKey()).thenReturn(777L);
        when(job.getElementId()).thenReturn("Task_SaveArchiveApproved");

        Map<String, Object> classified = classificationWorker.classifyClaim(job, 10L);
        assertThat(classified)
                .containsEntry("claimCategory", "DAMAGE")
                .containsEntry("aiConfidence", 0.85);
        assertThat(claim.getStatus()).isEqualTo(ClaimStatus.UNDER_REVIEW);

        Map<String, Object> approved = decisionWorker.autoApprove(10L);
        assertThat(approved)
                .containsEntry("decyzja", "Uznana")
                .doesNotContainKey("manualClaimApproved");
        assertThat(claim.getStatus()).isEqualTo(ClaimStatus.APPROVED);

        assertThat(decisionWorker.payout(job, 10L))
                .containsEntry("zlecenieWyplaty", "WYPL-777");

        assertThat(notificationWorker.archive(job, 10L))
                .containsEntry("zarchiwizowano", true)
                .containsEntry("decyzja", "Uznana");
        assertThat(notificationWorker.notifyApproval(10L))
                .containsKey("powiadomienie");

        assertThatThrownBy(() -> decisionWorker.autoApprove(999L))
                .isInstanceOf(JobError.class);
        assertThatThrownBy(() -> notificationWorker.notifyApproval(999L))
                .isInstanceOf(JobError.class);
    }

    private static Long anyMissingId(ClaimRepository repo, Long id) {
        when(repo.findById(id)).thenReturn(Optional.empty());
        return id;
    }
}
