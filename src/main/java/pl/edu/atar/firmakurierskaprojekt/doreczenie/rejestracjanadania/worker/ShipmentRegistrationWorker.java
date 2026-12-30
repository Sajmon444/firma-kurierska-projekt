package pl.edu.atar.firmakurierskaprojekt.doreczenie.rejestracjanadania.worker;

import io.camunda.client.annotation.JobWorker;
import io.camunda.client.annotation.Variable;
import io.camunda.client.exception.CamundaError;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.rejestracjanadania.service.ShipmentRegistrationService;

import java.time.Duration;
import java.util.Map;

/**
 * Worker Camundy obsługujący zadanie rejestracji nadania paczki.
 *
 * @author Szymon Pawełczyk
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ShipmentRegistrationWorker {

    private final ShipmentRegistrationService shipmentRegistrationService;

    /**
     * Rejestruje nadanie wskazanej paczki.
     *
     * @param packageId identyfikator paczki
     * @return mapa zmiennych wyjściowych zawierająca flagę {@code registered}
     */
    @JobWorker(
            type = "rejestracja_nadania",
            fetchVariables = {"packageId"},
            timeout = 30_000L,
            retryBackoff = 5_000L
    )
    public Map<String, Object> handleShipmentRegistration(@Variable Long packageId) {
        log.info("Uruchomiono worker rejestracja_nadania dla paczki ID: {}.", packageId);
        try {
            shipmentRegistrationService.registerShipment(packageId);
            return Map.of("registered", true);
        } catch (IllegalArgumentException | IllegalStateException ex) {
            throw CamundaError.jobError(ex.getMessage(), Map.of(), 0, Duration.ZERO, ex);
        }
    }
}
