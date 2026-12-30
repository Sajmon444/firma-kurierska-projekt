package pl.edu.atar.firmakurierskaprojekt.doreczenie.umieszczeniepaczki.worker;

import io.camunda.client.annotation.JobWorker;
import io.camunda.client.annotation.Variable;
import io.camunda.client.api.response.ActivatedJob;
import io.camunda.client.exception.CamundaError;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.jpa.AwaitingConfirmationException;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.umieszczeniepaczki.service.PackagePlacementService;

import java.time.Duration;
import java.util.Map;

/**
 * Worker Camundy obsługujący zadanie weryfikacji umieszczenia paczki w punkcie nadania.
 *
 * @author Szymon Pawełczyk
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class PackagePlacementWorker {

    /** Kod błędu BPMN zgłaszany po anulowaniu paczki z powodu przekroczenia limitu 72 godzin. */
    public static final String ERR_PRZESYLKA_ANULOWANA = "PRZESYLKA_ANULOWANA";
    private static final Duration AWAITING_BACKOFF = Duration.ofMinutes(5);

    private final PackagePlacementService packagePlacementService;

    /**
     * Sprawdza status umieszczenia paczki i planuje ponowienie zadania, jeśli potwierdzenie jeszcze nie nadeszło.
     *
     * @param job       aktywowane zadanie Camundy
     * @param packageId identyfikator paczki
     * @return mapa zmiennych wyjściowych zawierająca flagę {@code placed}
     */
    @JobWorker(
            type = "umieszczenie_paczki_w_punkcie",
            fetchVariables = {"packageId"},
            timeout = 30_000L,
            retryBackoff = 5_000L
    )
    public Map<String, Object> handlePackagePlacement(ActivatedJob job, @Variable Long packageId) {
        log.info("Uruchomiono worker umieszczenie_paczki_w_punkcie dla paczki ID: {}.", packageId);
        try {
            boolean placed = packagePlacementService.confirmPackagePlaced(packageId);
            if (!placed) {
                throw CamundaError.bpmnError(
                        ERR_PRZESYLKA_ANULOWANA,
                        "Przekroczono limit 72h na umieszczenie paczki ID: " + packageId,
                        Map.of("placed", false)
                );
            }
            return Map.of("placed", true);
        } catch (AwaitingConfirmationException ex) {
            throw CamundaError.jobError(ex.getMessage(), Map.of(), Math.max(1, job.getRetries()), AWAITING_BACKOFF, ex);
        } catch (IllegalArgumentException ex) {
            throw CamundaError.jobError(ex.getMessage(), Map.of(), 0, Duration.ZERO, ex);
        }
    }
}
