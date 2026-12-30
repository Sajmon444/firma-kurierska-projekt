package pl.edu.atar.firmakurierskaprojekt.doreczenie.bpmn;

import io.camunda.zeebe.model.bpmn.Bpmn;
import io.camunda.zeebe.model.bpmn.BpmnModelInstance;
import io.camunda.zeebe.model.bpmn.instance.BoundaryEvent;
import io.camunda.zeebe.model.bpmn.instance.EndEvent;
import io.camunda.zeebe.model.bpmn.instance.ExclusiveGateway;
import io.camunda.zeebe.model.bpmn.instance.Process;
import io.camunda.zeebe.model.bpmn.instance.SequenceFlow;
import io.camunda.zeebe.model.bpmn.instance.ServiceTask;
import io.camunda.zeebe.model.bpmn.instance.zeebe.ZeebeTaskDefinition;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.ClassPathResource;

import java.io.InputStream;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * @author Szymon Pawełczyk
 */
@Tag("common")
class BpmnProcessDefinitionTest {

    @Test
    void shouldValidateFullBpmnModelAllServiceTasksAndErrorBoundaries() throws Exception {
        ClassPathResource resource = new ClassPathResource("bpmn/doreczenie.bpmn");
        BpmnModelInstance modelInstance;
        try (InputStream is = resource.getInputStream()) {
            modelInstance = Bpmn.readModelFromStream(is);
        }

        Bpmn.validateModel(modelInstance);

        Process process = modelInstance.getModelElementById("doreczenie_przesylki");
        assertThat(process).isNotNull();
        assertThat(process.isExecutable()).isTrue();

        Map<String, String> expectedTasks = Map.ofEntries(
                Map.entry("ServiceTask_WprowadzenieParametrowIOplacenie", "wprowadzenie_parametrow_i_oplacenie"),
                Map.entry("ServiceTask_GenerowanieEtykiety", "generowanie_etykiety"),
                Map.entry("ServiceTask_UmieszczeniePaczkiWPunkcie", "umieszczenie_paczki_w_punkcie"),
                Map.entry("ServiceTask_RejestracjaNadania", "rejestracja_nadania"),
                Map.entry("ServiceTask_OdbiorPaczkiZPunktu", "odbior_paczki_z_punktu"),
                Map.entry("ServiceTask_SkanowanieIWyznaczanieTrasy", "skanowanie_i_wyznaczanie_trasy"),
                Map.entry("ServiceTask_RozladunekIMagazyn", "rozladunek_i_magazyn"),
                Map.entry("ServiceTask_OptymalizacjaTrasIPrzypisanie", "optymalizacja_tras_i_przypisanie"),
                Map.entry("ServiceTask_ZaladunekPaczki", "zaladunek_paczki"),
                Map.entry("ServiceTask_ZmianaStatusuWydana", "zmiana_statusu_wydana"),
                Map.entry("ServiceTask_ProbaDoreczeniaPrzezKuriera", "proba_doreczenia_przez_kuriera"),
                Map.entry("ServiceTask_WyslanieKoduDoOdbiorcy", "wyslanie_kodu_do_odbiorcy"),
                Map.entry("ServiceTask_WyslaniePotwierdzeniaDoreczenia", "wyslanie_potwierdzenia_doreczenia"),
                Map.entry("ServiceTask_ProceduraZwrotu", "procedura_zwrotu")
        );

        expectedTasks.forEach((taskId, expectedType) -> {
            ServiceTask task = modelInstance.getModelElementById(taskId);
            assertThat(task).as("ServiceTask %s", taskId).isNotNull();
            ZeebeTaskDefinition def = task.getSingleExtensionElement(ZeebeTaskDefinition.class);
            assertThat(def).isNotNull();
            assertThat(def.getType()).isEqualTo(expectedType);
        });

        assertThat((BoundaryEvent) modelInstance.getModelElementById("BoundaryError_NiepoprawneParametry")).isNotNull();
        assertThat((BoundaryEvent) modelInstance.getModelElementById("BoundaryError_PrzesylkaAnulowana")).isNotNull();
        assertThat((BoundaryEvent) modelInstance.getModelElementById("BoundaryError_BrakOdbioru")).isNotNull();
        assertThat((EndEvent) modelInstance.getModelElementById("EndEvent_PrzesylkaAnulowana")).isNotNull();
        assertThat((EndEvent) modelInstance.getModelElementById("EndEvent_OdebraniePaczki")).isNotNull();
        assertThat((EndEvent) modelInstance.getModelElementById("EndEvent_PaczkaNiedostarczonaZwrot")).isNotNull();

        ExclusiveGateway gateway = modelInstance.getModelElementById("Gateway_WeryfikacjaWariantuDoreczenia");
        assertThat(gateway.getOutgoing()).hasSize(2);
        assertThat(gateway.getOutgoing().stream()
                .map(SequenceFlow::getConditionExpression)
                .filter(expr -> expr != null)
                .map(expr -> expr.getTextContent().trim())
                .toList()).containsExactly("= wariant = \"DOM\"");
        assertThat(gateway.getDefault().getName()).isEqualTo("SKRYTKA");
    }
}
