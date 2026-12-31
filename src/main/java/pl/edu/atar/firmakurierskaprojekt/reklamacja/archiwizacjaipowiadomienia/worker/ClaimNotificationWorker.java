package pl.edu.atar.firmakurierskaprojekt.reklamacja.archiwizacjaipowiadomienia.worker;

import io.camunda.client.annotation.JobWorker;
import io.camunda.client.annotation.Variable;
import io.camunda.client.api.response.ActivatedJob;
import io.camunda.client.exception.CamundaError;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import pl.edu.atar.firmakurierskaprojekt.reklamacja.archiwizacjaipowiadomienia.service.ClaimNotificationService;

import java.time.Duration;
import java.util.Map;

/**
 * Grupuje workery Camundy obsługujące archiwizację decyzji reklamacyjnej ({@code claim-archive})
 * oraz powiadomienie klienta o uznaniu ({@code claim-notify-approval}) lub odrzuceniu
 * ({@code claim-notify-rejection}) reklamacji w procesie {@code Process_Claims}.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ClaimNotificationWorker {

    private final ClaimNotificationService claimNotificationService;

    /**
     * Archiwizuje końcową decyzję o uznaniu bądź odrzuceniu reklamacji w bazie danych.
     *
     * @param job     aktywowane zadanie z silnika Camunda 8
     * @param claimId identyfikator reklamacji
     * @return mapa zawierająca {@code decyzja}, {@code uzasadnienie} oraz {@code zarchiwizowano}
     */
    @JobWorker(
            type = "claim-archive",
            fetchVariables = {"claimId", "decyzja", "uzasadnienie"},
            timeout = 30_000L,
            retryBackoff = 5_000L
    )
    public Map<String, Object> archive(
            ActivatedJob job,
            @Variable(name = "claimId") Long claimId
    ) {
        log.info("Uruchomiono worker claim-archive (element={}) dla reklamacji ID: {}.", job.getElementId(), claimId);
        try {
            return claimNotificationService.archiveClaim(claimId, job.getElementId(), job.getVariablesAsMap());
        } catch (IllegalArgumentException ex) {
            throw CamundaError.jobError(ex.getMessage(), Map.of(), 0, Duration.ZERO, ex);
        }
    }

    /**
     * Przygotowuje powiadomienie o pozytywnym rozpatrzeniu reklamacji i wypłacie odszkodowania.
     *
     * @param claimId identyfikator reklamacji
     * @return mapa zawierająca zmienną {@code powiadomienie}
     */
    @JobWorker(
            type = "claim-notify-approval",
            fetchVariables = {"claimId"},
            timeout = 30_000L,
            retryBackoff = 5_000L
    )
    public Map<String, Object> notifyApproval(@Variable(name = "claimId") Long claimId) {
        log.info("Uruchomiono worker claim-notify-approval dla reklamacji ID: {}.", claimId);
        try {
            return claimNotificationService.notifyApproval(claimId);
        } catch (IllegalArgumentException ex) {
            throw CamundaError.jobError(ex.getMessage(), Map.of(), 0, Duration.ZERO, ex);
        }
    }

    /**
     * Przygotowuje powiadomienie o odrzuceniu reklamacji wraz z uzasadnieniem decyzji.
     *
     * @param job     aktywowane zadanie z silnika Camunda 8
     * @param claimId identyfikator reklamacji
     * @return mapa zawierająca zmienną {@code powiadomienie}
     */
    @JobWorker(
            type = "claim-notify-rejection",
            fetchVariables = {"claimId", "uzasadnienie"},
            timeout = 30_000L,
            retryBackoff = 5_000L
    )
    public Map<String, Object> notifyRejection(
            ActivatedJob job,
            @Variable(name = "claimId") Long claimId
    ) {
        log.info("Uruchomiono worker claim-notify-rejection dla reklamacji ID: {}.", claimId);
        try {
            return claimNotificationService.notifyRejection(claimId, job.getVariablesAsMap().get("uzasadnienie"));
        } catch (IllegalArgumentException ex) {
            throw CamundaError.jobError(ex.getMessage(), Map.of(), 0, Duration.ZERO, ex);
        }
    }
}