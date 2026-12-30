package pl.edu.atar.firmakurierskaprojekt.doreczenie.optymalizacjatras.worker;

import io.camunda.client.annotation.JobWorker;
import io.camunda.client.annotation.Variable;
import io.camunda.client.api.response.ActivatedJob;
import io.camunda.client.exception.CamundaError;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.optymalizacjatras.service.RouteOptimizationResult;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.optymalizacjatras.service.RouteOptimizationService;

import java.time.Duration;
import java.util.Map;

/**
 * Worker Camundy obsługujący zadanie optymalizacji tras i przypisania paczki do kuriera.
 *
 * @author Szymon Pawełczyk
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class RouteOptimizationWorker {

    private static final Duration CAPACITY_RETRY_BACKOFF = Duration.ofMinutes(2);

    private final RouteOptimizationService routeOptimizationService;

    /**
     * Przypisuje paczkę do kuriera i zwraca wynik jako zmienne procesu BPMN.
     *
     * @param job       aktywowane zadanie Camundy
     * @param packageId identyfikator paczki
     * @return mapa zawierająca {@code courier}, {@code subArea} oraz {@code deliveryOrder}
     */
    @JobWorker(
            type = "optymalizacja_tras_i_przypisanie",
            fetchVariables = {"packageId"},
            timeout = 30_000L,
            retryBackoff = 5_000L
    )
    public Map<String, Object> handleRouteOptimization(ActivatedJob job, @Variable Long packageId) {
        log.info("Uruchomiono worker optymalizacja_tras_i_przypisanie dla paczki ID: {}.", packageId);
        try {
            RouteOptimizationResult result = routeOptimizationService.optimizeAndAssignCourier(packageId);
            return Map.of(
                    "courier", result.courierName(),
                    "subArea", result.subArea(),
                    "deliveryOrder", result.deliveryOrder()
            );
        } catch (IllegalArgumentException ex) {
            throw CamundaError.jobError(ex.getMessage(), Map.of(), 0, Duration.ZERO, ex);
        } catch (IllegalStateException ex) {
            int remainingRetries = Math.max(0, job.getRetries() - 1);
            throw CamundaError.jobError(ex.getMessage(), Map.of(), remainingRetries, CAPACITY_RETRY_BACKOFF, ex);
        }
    }
}
