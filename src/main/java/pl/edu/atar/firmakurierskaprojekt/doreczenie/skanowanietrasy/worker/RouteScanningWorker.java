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
 * Worker Camundy obsługujący zadanie skanowania paczki i wyznaczania trasy w sortowni.
 *
 * @author Szymon Pawełczyk
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class RouteScanningWorker {

    private final RouteScanningService routeScanningService;

    /**
     * Skanuje paczkę i zwraca wyznaczony region oraz trasę jako zmienne procesu BPMN.
     *
     * @param packageId identyfikator paczki
     * @return mapa zawierająca {@code region} i {@code route}
     */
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
