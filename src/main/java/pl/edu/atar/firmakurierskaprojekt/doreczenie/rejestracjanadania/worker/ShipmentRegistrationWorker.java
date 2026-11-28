package pl.edu.atar.firmakurierskaprojekt.doreczenie.rejestracjanadania.worker;

import io.camunda.client.CamundaClient;
import io.camunda.client.annotation.JobWorker;
import io.camunda.client.annotation.Variable;
import io.camunda.client.api.response.ActivatedJob;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.rejestracjanadania.service.ShipmentRegistrationService;

import java.util.Map;

/**
 * Obsługuje zadanie serwisowe rejestracji nadania i zmiany statusu paczki na {@code Nadana}.
 *
 * @author Szymon Pawełczyk
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ShipmentRegistrationWorker {

    private final ShipmentRegistrationService shipmentRegistrationService;
    private final CamundaClient camundaClient;

    /**
     * Wykonuje zadanie {@code rejestracja_nadania}, rejestrując nadanie paczki w systemie
     * lub anulując instancję procesu w przypadku przekroczenia terminu na umieszczenie paczki.
     *
     * @param job       aktywne zadanie pobrane z silnika Camunda
     * @param packageId identyfikator paczki przekazany w zmiennych procesu
     * @return mapa zmiennych wyjściowych przekazywana do silnika Camunda
     */
    @JobWorker(type = "rejestracja_nadania")
    public Map<String, Object> handleShipmentRegistration(ActivatedJob job, @Variable Long packageId) {
        log.info("Uruchomiono worker rejestracja_nadania dla paczki ID: {}.", packageId);
        boolean registered = shipmentRegistrationService.registerShipment(packageId);

        if (!registered) {
            long instanceKey = job.getProcessInstanceKey();
            camundaClient.newCancelInstanceCommand(instanceKey).send().join();
            log.info("Anulowano instancję procesu Camunda (ID: {}) z powodu anulowania przesyłki przed nadaniem.",
                    instanceKey);
            return Map.of("registered", false);
        }

        return Map.of("registered", true);
    }
}
