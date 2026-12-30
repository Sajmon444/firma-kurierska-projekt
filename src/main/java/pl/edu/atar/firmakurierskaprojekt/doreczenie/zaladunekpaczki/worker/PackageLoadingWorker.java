package pl.edu.atar.firmakurierskaprojekt.doreczenie.zaladunekpaczki.worker;

import io.camunda.client.annotation.JobWorker;
import io.camunda.client.annotation.Variable;
import io.camunda.client.exception.CamundaError;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.zaladunekpaczki.service.PackageLoadingService;

import java.time.Duration;
import java.util.Map;

/**
 * Worker Camundy obsługujący zadanie załadunku paczki do pojazdu kuriera.
 *
 * @author Szymon Pawełczyk
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class PackageLoadingWorker {

    private final PackageLoadingService packageLoadingService;

    /**
     * Oznacza paczkę jako załadowaną do pojazdu.
     *
     * @param packageId identyfikator paczki
     * @return mapa zmiennych wyjściowych zawierająca flagę {@code loaded}
     */
    @JobWorker(
            type = "zaladunek_paczki",
            fetchVariables = {"packageId"},
            timeout = 30_000L,
            retryBackoff = 5_000L
    )
    public Map<String, Object> handlePackageLoading(@Variable Long packageId) {
        log.info("Uruchomiono worker zaladunek_paczki dla paczki ID: {}.", packageId);
        try {
            packageLoadingService.loadPackageIntoVehicle(packageId);
            return Map.of("loaded", true);
        } catch (IllegalArgumentException ex) {
            throw CamundaError.jobError(ex.getMessage(), Map.of(), 0, Duration.ZERO, ex);
        }
    }
}
