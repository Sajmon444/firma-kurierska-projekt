package pl.edu.atar.firmakurierskaprojekt.doreczenie.umieszczeniepaczki.worker;

import io.camunda.client.CamundaClient;
import io.camunda.client.annotation.JobWorker;
import io.camunda.client.annotation.Variable;
import io.camunda.client.api.response.ActivatedJob;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.umieszczeniepaczki.service.PackagePlacementService;

import java.util.Map;

/**
 * Obsługuje etap umieszczenia paczki w punkcie oraz rejestracji nadania w procesie doręczenia.
 *
 * @author Szymon Pawełczyk
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class PackagePlacementWorker {

    private final PackagePlacementService packagePlacementService;
    private final CamundaClient camundaClient;

    /**
     * Wykonuje zadanie {@code rejestracja_nadania} po kroku umieszczenia paczki w punkcie.
     * W razie przekroczenia limitu 3 dni anuluje instancję procesu w silniku Camunda 8.
     *
     * @param job       aktywne zadanie pobrane z silnika Camunda
     * @param packageId identyfikator paczki przekazany w zmiennych procesu
     * @return mapa zmiennych wyjściowych przekazywana do silnika Camunda
     */
    @JobWorker(type = "rejestracja_nadania")
    public Map<String, Object> handlePackagePlacement(ActivatedJob job, @Variable Long packageId) {
        log.info("Uruchomiono worker rejestracja_nadania dla paczki ID: {}.", packageId);
        boolean placed = packagePlacementService.confirmPackagePlaced(packageId);

        if (!placed) {
            long instanceKey = job.getProcessInstanceKey();
            camundaClient.newCancelInstanceCommand(instanceKey).send().join();
            log.info("Anulowano instancję procesu Camunda (ID: {}) z powodu nieumieszczenia paczki w terminie 3 dni.",
                    instanceKey);
            return Map.of("placed", false);
        }

        return Map.of("placed", true);
    }
}
