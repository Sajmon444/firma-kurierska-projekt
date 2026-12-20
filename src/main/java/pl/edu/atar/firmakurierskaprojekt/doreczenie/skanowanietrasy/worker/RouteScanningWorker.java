package pl.edu.atar.firmakurierskaprojekt.doreczenie.skanowanietrasy.worker;

import io.camunda.client.CamundaClient;
import io.camunda.client.annotation.JobWorker;
import io.camunda.client.annotation.Variable;
import io.camunda.client.api.response.ActivatedJob;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.skanowanietrasy.service.RouteAssignment;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.skanowanietrasy.service.RouteScanningService;

import java.util.Map;
import java.util.Optional;

/**
 * Obsługuje zadanie serwisowe skanowania paczki i wyznaczania trasy w procesie doręczenia.
 *
 * @author Szymon Pawełczyk
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class RouteScanningWorker {

    private final RouteScanningService routeScanningService;
    private final CamundaClient camundaClient;

    /**
     * Wykonuje zadanie {@code skanowanie_i_wyznaczanie_trasy}, weryfikując uprzedni odbiór paczki
     * przez kuriera oraz przypisując region logistyczny i trasę w sortowni. W razie przekroczenia
     * terminu odbioru anuluje instancję procesu w silniku Camunda 8.
     *
     * @param job       aktywne zadanie pobrane z silnika Camunda
     * @param packageId identyfikator paczki przekazany w zmiennych procesu
     * @return mapa zmiennych wyjściowych przekazywana do silnika Camunda
     */
    @JobWorker(type = "skanowanie_i_wyznaczanie_trasy")
    public Map<String, Object> handleRouteScanning(ActivatedJob job, @Variable Long packageId) {
        log.info("Uruchomiono worker skanowanie_i_wyznaczanie_trasy dla paczki ID: {}.", packageId);
        Optional<RouteAssignment> assignment = routeScanningService.scanAndAssignRoute(packageId);

        if (assignment.isEmpty()) {
            long instanceKey = job.getProcessInstanceKey();
            camundaClient.newCancelInstanceCommand(instanceKey).send().join();
            log.info("Anulowano instancję procesu Camunda (ID: {}) z powodu braku odbioru paczki przez kuriera w terminie.",
                    instanceKey);
            return Map.of("pickedUp", false);
        }

        return Map.of(
                "pickedUp", true,
                "region", assignment.get().region(),
                "route", assignment.get().route()
        );
    }
}
