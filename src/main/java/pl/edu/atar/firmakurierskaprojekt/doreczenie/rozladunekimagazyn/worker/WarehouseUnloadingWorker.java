package pl.edu.atar.firmakurierskaprojekt.doreczenie.rozladunekimagazyn.worker;

import io.camunda.client.annotation.JobWorker;
import io.camunda.client.annotation.Variable;
import io.camunda.client.exception.CamundaError;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.rozladunekimagazyn.service.WarehouseUnloadingService;

import java.time.Duration;
import java.util.Map;

/**
 * Worker Camundy obsługujący zadanie rozładunku i rejestracji paczki w magazynie.
 *
 * @author Szymon Pawełczyk
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class WarehouseUnloadingWorker {

    private final WarehouseUnloadingService warehouseUnloadingService;

    /**
     * Przyjmuje paczkę w magazynie docelowego oddziału.
     *
     * @param packageId identyfikator paczki
     * @return mapa zmiennych wyjściowych zawierająca flagę {@code inWarehouse}
     */
    @JobWorker(
            type = "rozladunek_i_magazyn",
            fetchVariables = {"packageId"},
            timeout = 30_000L,
            retryBackoff = 5_000L
    )
    public Map<String, Object> handleWarehouseUnloading(@Variable Long packageId) {
        log.info("Uruchomiono worker rozladunek_i_magazyn dla paczki ID: {}.", packageId);
        try {
            warehouseUnloadingService.unloadAndRegisterInWarehouse(packageId);
            return Map.of("inWarehouse", true);
        } catch (IllegalArgumentException ex) {
            throw CamundaError.jobError(ex.getMessage(), Map.of(), 0, Duration.ZERO, ex);
        }
    }
}
