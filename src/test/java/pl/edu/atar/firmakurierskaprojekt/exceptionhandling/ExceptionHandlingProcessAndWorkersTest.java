package pl.edu.atar.firmakurierskaprojekt.exceptionhandling;

import io.camunda.client.api.response.ActivatedJob;
import io.camunda.client.exception.JobError;
import io.camunda.zeebe.model.bpmn.Bpmn;
import io.camunda.zeebe.model.bpmn.BpmnModelInstance;
import io.camunda.zeebe.model.bpmn.instance.BusinessRuleTask;
import io.camunda.zeebe.model.bpmn.instance.ExclusiveGateway;
import io.camunda.zeebe.model.bpmn.instance.Message;
import io.camunda.zeebe.model.bpmn.instance.Process;
import io.camunda.zeebe.model.bpmn.instance.ServiceTask;
import io.camunda.zeebe.model.bpmn.instance.zeebe.ZeebeSubscription;
import io.camunda.zeebe.model.bpmn.instance.zeebe.ZeebeTaskDefinition;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.ClassPathResource;
import pl.edu.atar.firmakurierskaprojekt.config.DroolsConfig;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.jpa.PackageEntity;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.jpa.PackageRepository;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.jpa.PackageSize;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.jpa.PackageStatus;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.zakonczeniedoreczenia.service.DeliveryCompletionService;
import pl.edu.atar.firmakurierskaprojekt.exceptionhandling.ewaluacjaregul.service.ExceptionRulesService;
import pl.edu.atar.firmakurierskaprojekt.exceptionhandling.ewaluacjaregul.worker.ExceptionRulesWorker;
import pl.edu.atar.firmakurierskaprojekt.exceptionhandling.jpa.DeliveryExceptionEntity;
import pl.edu.atar.firmakurierskaprojekt.exceptionhandling.jpa.DeliveryExceptionRepository;
import pl.edu.atar.firmakurierskaprojekt.exceptionhandling.jpa.DeliveryExceptionStatus;
import pl.edu.atar.firmakurierskaprojekt.exceptionhandling.odbieraniepaczki.service.PickupConfirmationService;
import pl.edu.atar.firmakurierskaprojekt.exceptionhandling.odbieraniepaczki.worker.PickupConfirmationWorker;
import pl.edu.atar.firmakurierskaprojekt.exceptionhandling.pobieraniekontekstu.service.ContextFetchService;
import pl.edu.atar.firmakurierskaprojekt.exceptionhandling.pobieraniekontekstu.worker.ContextFetchWorker;
import pl.edu.atar.firmakurierskaprojekt.exceptionhandling.rozliczeniekosztow.service.ReturnSettlementService;
import pl.edu.atar.firmakurierskaprojekt.exceptionhandling.rozliczeniekosztow.worker.ReturnSettlementWorker;
import pl.edu.atar.firmakurierskaprojekt.exceptionhandling.statusawizoplanowanie.service.RetrySchedulingService;
import pl.edu.atar.firmakurierskaprojekt.exceptionhandling.statusawizoplanowanie.worker.RetrySchedulingWorker;
import pl.edu.atar.firmakurierskaprojekt.exceptionhandling.wysylkapowiadomieniapin.service.PudoNotificationService;
import pl.edu.atar.firmakurierskaprojekt.exceptionhandling.wysylkapowiadomieniapin.worker.PudoNotificationWorker;
import pl.edu.atar.firmakurierskaprojekt.exceptionhandling.zleceniepodjecia.service.ReturnPickupOrderService;
import pl.edu.atar.firmakurierskaprojekt.exceptionhandling.zleceniepodjecia.worker.ReturnPickupOrderWorker;
import pl.edu.atar.firmakurierskaprojekt.exceptionhandling.zmianarelacji.service.LogisticRelationService;
import pl.edu.atar.firmakurierskaprojekt.exceptionhandling.zmianarelacji.worker.LogisticRelationWorker;

import java.io.InputStream;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Testy definicji modelu BPMN {@code Exception_handling.bpmn} oraz workerów obsługujących
 * podproces {@code Process_ExceptionHandling}.
 */
@Tag("common")
class ExceptionHandlingProcessAndWorkersTest {

    @Test
    void shouldValidateExceptionHandlingBpmnModelTasksGatewaysAndStringCorrelationKey() throws Exception {
        ClassPathResource resource = new ClassPathResource("bpmn/Exception_handling.bpmn");
        BpmnModelInstance modelInstance;
        try (InputStream is = resource.getInputStream()) {
            modelInstance = Bpmn.readModelFromStream(is);
        }

        Bpmn.validateModel(modelInstance);

        Process process = modelInstance.getModelElementById("Process_ExceptionHandling");
        assertThat(process).isNotNull();
        assertThat(process.isExecutable()).isTrue();

        Map<String, String> expectedServiceTasks = Map.of(
                "Activity_PobranieKontekstu", "pobierz-kontekst",
                "Activity_WysylkaPowiadomieniaPIN", "awizuj-paczke",
                "Activity_PotwierdzenieOdbioru", "potwierdz-odbior-w-punkcie",
                "Activity_ZleceniePodjeciaZwrotu", "zlec-podjecie",
                "Activity_StatusAwizoPlanowanie", "zaplanuj-ponowienie",
                "Activity_ZmianaRelacjiLogistycznej", "zmien-odbiorce",
                "Activity_RozliczenieKosztow", "rozlicz-zwrot"
        );

        expectedServiceTasks.forEach((taskId, expectedType) -> {
            ServiceTask task = modelInstance.getModelElementById(taskId);
            assertThat(task).as("ServiceTask %s", taskId).isNotNull();
            ZeebeTaskDefinition def = task.getSingleExtensionElement(ZeebeTaskDefinition.class);
            assertThat(def).isNotNull();
            assertThat(def.getType()).isEqualTo(expectedType);
        });

        BusinessRuleTask ruleTask = modelInstance.getModelElementById("Activity_EwaluacjaRegul");
        assertThat(ruleTask.getSingleExtensionElement(ZeebeTaskDefinition.class).getType())
                .isEqualTo("wybierz-sciezke");

        ExclusiveGateway pathGateway = modelInstance.getModelElementById("Gateway_KwalifikacjaSciezki");
        assertThat(pathGateway.getDefault().getId()).isEqualTo("Flow_SciezkaC");

        ExclusiveGateway reasonGateway = modelInstance.getModelElementById("Gateway_CzyPodanoPrzyczyne");
        assertThat(reasonGateway.getDefault().getId()).isEqualTo("Flow_DoRejestracji");

        Message pickupMsg = modelInstance.getModelElementById("Message_Odebrano");
        ZeebeSubscription subscription = pickupMsg.getSingleExtensionElement(ZeebeSubscription.class);
        assertThat(subscription.getCorrelationKey()).isEqualTo("=string(id_paczki)");
    }

    @Test
    void shouldSynchronizePackageAndExceptionEntitiesAcrossAllWorkers() {
        DeliveryExceptionRepository exceptionRepo = mock(DeliveryExceptionRepository.class);
        PackageRepository packageRepo = mock(PackageRepository.class);
        DeliveryCompletionService completionService = mock(DeliveryCompletionService.class);

        DeliveryExceptionEntity exception = DeliveryExceptionEntity.builder()
                .id(20L)
                .packageId(50L)
                .reportedByLogin("SYSTEM_DORECZENIE")
                .reasonCode("PRZEKIEROWANIE")
                .status(DeliveryExceptionStatus.REPORTED)
                .build();
        PackageEntity pkg = PackageEntity.builder()
                .id(50L)
                .senderLogin("prawdziwy_nadawca")
                .recipientName("Jan Kowalski")
                .packageSize(PackageSize.SMALL)
                .deliveryAttempts(1)
                .notes("ostrożnie szkło")
                .status(PackageStatus.OUT_FOR_DELIVERY)
                .build();

        when(exceptionRepo.findById(20L)).thenReturn(Optional.of(exception));
        when(exceptionRepo.getByIdOrThrow(20L)).thenCallRealMethod();
        when(exceptionRepo.resolveOrThrow(20L, 50L)).thenCallRealMethod();
        when(packageRepo.findById(50L)).thenReturn(Optional.of(pkg));
        when(packageRepo.getByIdOrThrow(50L)).thenCallRealMethod();

        when(exceptionRepo.findById(999L)).thenReturn(Optional.empty());
        when(exceptionRepo.getByIdOrThrow(999L)).thenCallRealMethod();
        when(exceptionRepo.resolveOrThrow(999L, 999L)).thenCallRealMethod();

        ContextFetchWorker contextWorker = new ContextFetchWorker(new ContextFetchService(exceptionRepo, packageRepo));
        assertThat(contextWorker.handleFetchContext(20L, 50L))
                .containsEntry("liczba_prob", 1)
                .containsEntry("gabaryt", "S")
                .containsEntry("opcje_dodatkowe", "ostrożnie szkło");

        ActivatedJob rulesJob = mock(ActivatedJob.class);
        when(rulesJob.getVariablesAsMap()).thenReturn(Map.of("gabaryt", "S", "liczba_prob", 1));
        ExceptionRulesWorker rulesWorker = new ExceptionRulesWorker(
                new ExceptionRulesService(new DroolsConfig().kieContainer(), exceptionRepo)
        );
        assertThat(rulesWorker.handleSelectPath(rulesJob, 20L, 50L))
                .containsEntry("sciezka", "PRZEKIEROWANIE");
        assertThat(exception.getStatus()).isEqualTo(DeliveryExceptionStatus.EVALUATED);

        PudoNotificationWorker pudoWorker = new PudoNotificationWorker(
                new PudoNotificationService(exceptionRepo, packageRepo)
        );
        assertThat(pudoWorker.handleNotifyPackage(20L, 50L)).containsEntry("status", "W punkcie");
        String firstPin = pkg.getPickupCode();
        assertThat(firstPin).matches("\\d{6}");
        assertThat(pkg.getStatus()).isEqualTo(PackageStatus.IN_LOCKER);
        assertThat(exception.getStatus()).isEqualTo(DeliveryExceptionStatus.REDIRECTED);
        // Ponowne wywołanie jest idempotentne — nie nadpisuje wygenerowanego kodu PIN
        pudoWorker.handleNotifyPackage(20L, 50L);
        assertThat(pkg.getPickupCode()).isEqualTo(firstPin);

        PickupConfirmationWorker pickupWorker = new PickupConfirmationWorker(
                new PickupConfirmationService(exceptionRepo, completionService)
        );
        assertThat(pickupWorker.handleConfirmPickup(20L, 50L)).containsEntry("status", "Odebrana w punkcie");
        assertThat(exception.getStatus()).isEqualTo(DeliveryExceptionStatus.RESOLVED);
        verify(completionService).confirmDelivery(50L);

        RetrySchedulingWorker retryWorker = new RetrySchedulingWorker(
                new RetrySchedulingService(exceptionRepo, packageRepo)
        );
        assertThat(retryWorker.handleScheduleRetry(20L, 50L))
                .containsEntry("status", "Zaplanowano ponowienie")
                .containsEntry("liczba_prob", 2);
        assertThat(pkg.getDeliveryAttempts()).isEqualTo(2);
        assertThat(exception.getStatus()).isEqualTo(DeliveryExceptionStatus.RETRY_SCHEDULED);

        ReturnPickupOrderWorker pickupOrderWorker = new ReturnPickupOrderWorker(
                new ReturnPickupOrderService(packageRepo)
        );
        assertThat(pickupOrderWorker.handleCreatePickupOrder(50L))
                .containsEntry("zlecenie_podjecia", "ZP-50");

        ActivatedJob relationJob = mock(ActivatedJob.class);
        when(relationJob.getVariablesAsMap()).thenReturn(Map.of());
        LogisticRelationWorker relationWorker = new LogisticRelationWorker(
                new LogisticRelationService(exceptionRepo, packageRepo)
        );
        // Mimo że zgłaszającym było konto SYSTEM_DORECZENIE, odbiorcą zwrotu zostaje prawdziwy nadawca paczki
        assertThat(relationWorker.handleChangeRecipient(relationJob, 20L, 50L))
                .containsEntry("odbiorca", "prawdziwy_nadawca");
        assertThat(pkg.getRecipientName()).isEqualTo("prawdziwy_nadawca");
        assertThat(exception.getStatus()).isEqualTo(DeliveryExceptionStatus.RETURN_INITIATED);

        ReturnSettlementWorker settlementWorker = new ReturnSettlementWorker(
                new ReturnSettlementService(exceptionRepo, completionService)
        );
        assertThat(settlementWorker.handleSettleReturn(20L, 50L))
                .containsEntry("status", "Zwrócona i rozliczona")
                .containsEntry("dokument_rozliczenia", "ZW-50");
        assertThat(exception.getStatus()).isEqualTo(DeliveryExceptionStatus.RETURNED);
        verify(completionService).processReturn(50L);

        assertThatThrownBy(() -> settlementWorker.handleSettleReturn(999L, 999L))
                .isInstanceOf(JobError.class);
    }
}
