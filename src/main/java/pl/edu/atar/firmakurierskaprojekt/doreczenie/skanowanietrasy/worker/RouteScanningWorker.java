package pl.edu.atar.firmakurierskaprojekt.doreczenie.skanowanietrasy.worker;

import io.camunda.client.annotation.JobWorker;
import io.camunda.client.annotation.Variable;
import io.camunda.client.exception.CamundaError;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.skanowanietrasy.service.RouteAssignment;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.skanowanietrasy.service.RouteScanningService;

import java.time.Duration;
import java.util.Map;

/**
 * @author Szymon Pawełczyk
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class RouteScanningWorker {

    private final RouteScanningService routeScanningService;

    @JobWorker(
            type = "skanowanie_i_wyznaczanie_trasy",
            fetchVariables = {"packageId"},
            timeout = 30_000L,
            retryBackoff = 5_000L
    )
    public Map<String, Object> handleRouteScanning(@Variable Long packageId) {
        log.info("Uruchomiono worker skanowanie_i_wyznaczanie_trasy dla paczki ID: {}.", packageId);
        try {
            RouteAssignment assignment = routeScanningService.scanAndAssignRoute(packageId);
            return Map.of(
                    "region", assignment.region(),
                    "route", assignment.route()
            );
        } catch (IllegalArgumentException ex) {
            throw CamundaError.jobError(ex.getMessage(), Map.of(), 0, Duration.ZERO, ex);
        }
    }
}
