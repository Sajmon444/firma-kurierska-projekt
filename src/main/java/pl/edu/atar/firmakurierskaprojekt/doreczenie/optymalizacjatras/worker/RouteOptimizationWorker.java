package pl.edu.atar.firmakurierskaprojekt.doreczenie.optymalizacjatras.worker;

import io.camunda.client.annotation.JobWorker;
import io.camunda.client.annotation.Variable;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.optymalizacjatras.service.RouteOptimizationResult;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.optymalizacjatras.service.RouteOptimizationService;

import java.util.Map;

/**
 * Obsługuje zadanie serwisowe optymalizacji tras i przypisania paczki do kuriera w procesie doręczenia.
 *
 * @author Szymon Pawełczyk
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class RouteOptimizationWorker {

    private final RouteOptimizationService routeOptimizationService;

    /**
     * Wykonuje zadanie {@code optymalizacja_tras_i_przypisanie}, przypisując paczkę do wolnego kuriera
     * i przekazując wynik do silnika Camunda 8.
     *
     * @param packageId identyfikator paczki przekazany w zmiennych procesu
     * @return mapa zmiennych wyjściowych zawierająca nazwę kuriera, podobszar oraz kolejność doręczenia
     */
    @JobWorker(type = "optymalizacja_tras_i_przypisanie")
    public Map<String, Object> handleRouteOptimization(@Variable Long packageId) {
        log.info("Uruchomiono worker optymalizacja_tras_i_przypisanie dla paczki ID: {}.", packageId);
        RouteOptimizationResult result = routeOptimizationService.optimizeAndAssignCourier(packageId);

        return Map.of(
                "courier", result.courierName(),
                "subArea", result.subArea(),
                "deliveryOrder", result.deliveryOrder()
        );
    }
}
