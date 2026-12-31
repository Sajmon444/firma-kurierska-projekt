package pl.edu.atar.firmakurierskaprojekt.reklamacja.rozpatrzenieiwyplata.worker;

import io.camunda.client.annotation.JobWorker;
import io.camunda.client.annotation.Variable;
import io.camunda.client.api.response.ActivatedJob;
import io.camunda.client.exception.CamundaError;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import pl.edu.atar.firmakurierskaprojekt.reklamacja.rozpatrzenieiwyplata.service.ClaimDecisionService;

import java.time.Duration;
import java.util.Map;

/**
 * Grupuje workery Camundy obsługujące automatyczne uznanie ({@code claim-auto-approve}),
 * automatyczne odrzucenie formalne ({@code claim-auto-reject}) oraz zlecenie wypłaty
 * odszkodowania ({@code claim-payout}) w procesie {@code Process_Claims}.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ClaimDecisionWorker {

    private final ClaimDecisionService claimDecisionService;

    /**
     * Obsługuje zadanie automatycznego uznania reklamacji w trybie fast-track.
     *
     * @param claimId identyfikator reklamacji
     * @return mapa zawierająca zmienne {@code decyzja} oraz {@code uzasadnienie}
     */
    @JobWorker(
            type = "claim-auto-approve",
            fetchVariables = {"claimId"},
            timeout = 30_000L,
            retryBackoff = 5_000L
    )
    public Map<String, Object> autoApprove(@Variable(name = "claimId") Long claimId) {
        log.info("Uruchomiono worker claim-auto-approve dla reklamacji ID: {}.", claimId);
        try {
            return claimDecisionService.autoApprove(claimId);
        } catch (IllegalArgumentException ex) {
            throw CamundaError.jobError(ex.getMessage(), Map.of(), 0, Duration.ZERO, ex);
        }
    }

    /**
     * Obsługuje zadanie automatycznego odrzucenia formalnego reklamacji.
     *
     * @param claimId identyfikator reklamacji
     * @return mapa zawierająca zmienne {@code decyzja} oraz {@code uzasadnienie}
     */
    @JobWorker(
            type = "claim-auto-reject",
            fetchVariables = {"claimId"},
            timeout = 30_000L,
            retryBackoff = 5_000L
    )
    public Map<String, Object> autoReject(@Variable(name = "claimId") Long claimId) {
        log.info("Uruchomiono worker claim-auto-reject dla reklamacji ID: {}.", claimId);
        try {
            return claimDecisionService.autoReject(claimId);
        } catch (IllegalArgumentException ex) {
            throw CamundaError.jobError(ex.getMessage(), Map.of(), 0, Duration.ZERO, ex);
        }
    }

    /**
     * Obsługuje zadanie wygenerowania zlecenia wypłaty odszkodowania.
     *
     * @param job     aktywowane zadanie z silnika Camunda 8
     * @param claimId identyfikator reklamacji
     * @return mapa zawierająca zmienną {@code zlecenieWyplaty}
     */
    @JobWorker(
            type = "claim-payout",
            fetchVariables = {"claimId"},
            timeout = 30_000L,
            retryBackoff = 5_000L
    )
    public Map<String, Object> payout(
            ActivatedJob job,
            @Variable(name = "claimId") Long claimId
    ) {
        log.info("Uruchomiono worker claim-payout dla reklamacji ID: {}.", claimId);
        try {
            return claimDecisionService.createPayoutOrder(claimId, job.getProcessInstanceKey());
        } catch (IllegalArgumentException ex) {
            throw CamundaError.jobError(ex.getMessage(), Map.of(), 0, Duration.ZERO, ex);
        }
    }
}