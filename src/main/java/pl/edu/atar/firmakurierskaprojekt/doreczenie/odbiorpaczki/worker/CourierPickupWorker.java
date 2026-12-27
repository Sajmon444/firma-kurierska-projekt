package pl.edu.atar.firmakurierskaprojekt.doreczenie.odbiorpaczki.worker;

import io.camunda.client.annotation.JobWorker;
import io.camunda.client.annotation.Variable;
import io.camunda.client.api.response.ActivatedJob;
import io.camunda.client.exception.CamundaError;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.jpa.AwaitingConfirmationException;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.odbiorpaczki.service.CourierPickupService;

import java.time.Duration;
import java.util.Map;

/**
 * @author Szymon Pawełczyk
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class CourierPickupWorker {

    public static final String ERR_BRAK_ODBIORU_W_TERMINIE = "BRAK_ODBIORU_W_TERMINIE";
    private static final Duration AWAITING_BACKOFF = Duration.ofMinutes(5);

    private final CourierPickupService courierPickupService;

    @JobWorker(
            type = "odbior_paczki_z_punktu",
            fetchVariables = {"packageId"},
            timeout = 30_000L,
            retryBackoff = 5_000L
    )
    public Map<String, Object> handleCourierPickup(ActivatedJob job, @Variable Long packageId) {
        log.info("Uruchomiono worker odbior_paczki_z_punktu dla paczki ID: {}.", packageId);
        try {
            boolean pickedUp = courierPickupService.pickupPackage(packageId);
            if (!pickedUp) {
                throw CamundaError.bpmnError(
                        ERR_BRAK_ODBIORU_W_TERMINIE,
                        "Przekroczono termin odbioru paczki ID: " + packageId,
                        Map.of("pickedUp", false)
                );
            }
            return Map.of("pickedUp", true);
        } catch (AwaitingConfirmationException ex) {
            throw CamundaError.jobError(ex.getMessage(), Map.of(), Math.max(1, job.getRetries()), AWAITING_BACKOFF, ex);
        } catch (IllegalArgumentException ex) {
            throw CamundaError.jobError(ex.getMessage(), Map.of(), 0, Duration.ZERO, ex);
        }
    }
}
