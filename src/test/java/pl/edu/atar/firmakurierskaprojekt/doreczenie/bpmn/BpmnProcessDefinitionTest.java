package pl.edu.atar.firmakurierskaprojekt.doreczenie.bpmn;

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

import java.io.InputStream;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@Tag("common")
class BpmnProcessDefinitionTest {

    @Test
    void shouldValidateBpmnModelAndImplementedTasksUpToZmianaStatusuWydana() throws Exception {
        ClassPathResource resource = new ClassPathResource("bpmn/doreczenie.bpmn");
        BpmnModelInstance modelInstance;
        try (InputStream is = resource.getInputStream()) {
            modelInstance = Bpmn.readModelFromStream(is);
        }

        Bpmn.validateModel(modelInstance);

        Process process = modelInstance.getModelElementById("doreczenie_przesylki");
        assertThat(process).isNotNull();
        assertThat(process.isExecutable()).isTrue();

        List<String> expectedTaskIds = List.of(
                "ServiceTask_WprowadzenieParametrowIOplacenie",
                "ServiceTask_GenerowanieEtykiety",
                "ServiceTask_RejestracjaNadania",
                "ServiceTask_SkanowanieIWyznaczanieTrasy",
                "ServiceTask_OptymalizacjaTrasIPrzypisanie",
                "ServiceTask_ZmianaStatusuWydana"
        );
        List<String> expectedTaskTypes = List.of(
                "wprowadzenie_parametrow_i_oplacenie",
                "generowanie_etykiety",
                "rejestracja_nadania",
                "skanowanie_i_wyznaczanie_trasy",
                "optymalizacja_tras_i_przypisanie",
                "zmiana_statusu_wydana"
        );

        for (int i = 0; i < expectedTaskIds.size(); i++) {
            ServiceTask task = modelInstance.getModelElementById(expectedTaskIds.get(i));
            assertThat(task).isNotNull();
            ZeebeTaskDefinition def = task.getSingleExtensionElement(ZeebeTaskDefinition.class);
            assertThat(def).isNotNull();
            assertThat(def.getType()).isEqualTo(expectedTaskTypes.get(i));
        }

        ServiceTask releaseTask = modelInstance.getModelElementById("ServiceTask_ZmianaStatusuWydana");
        assertThat(releaseTask.getOutgoing())
                .extracting(flow -> flow.getTarget().getId())
                .containsExactly("Gateway_WeryfikacjaWariantuDoreczenia");

        ExclusiveGateway gateway = modelInstance.getModelElementById("Gateway_WeryfikacjaWariantuDoreczenia");
        assertThat(gateway.getOutgoing()).hasSize(2);
        List<String> conditions = gateway.getOutgoing().stream()
                .map(SequenceFlow::getConditionExpression)
                .filter(expr -> expr != null)
                .map(expr -> expr.getTextContent().trim())
                .toList();
        assertThat(conditions).containsExactly("= wariant = \"DOM\"");
        assertThat(gateway.getDefault()).isNotNull();
        assertThat(gateway.getDefault().getName()).isEqualTo("SKRYTKA");
    }
}
