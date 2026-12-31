package pl.edu.atar.firmakurierskaprojekt.reklamacja.klasyfikacjaai.worker;

import io.camunda.client.annotation.JobWorker;
import io.camunda.client.annotation.Variable;
import io.camunda.client.api.response.ActivatedJob;
import io.camunda.client.exception.CamundaError;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import pl.edu.atar.firmakurierskaprojekt.reklamacja.klasyfikacjaai.service.ClaimClassificationService;

import java.time.Duration;
import java.util.Map;

/**
 * Worker Camundy obsługujący zadanie automatycznej klasyfikacji zgłoszenia reklamacyjnego
 * ({@code ai-claim-classification}) w procesie {@code Process_Claims}.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ClaimClassificationWorker {

    private final ClaimClassificationService claimClassificationService;

    /**
     * Klasyfikuje reklamację na podstawie opisu i zwraca kategorię oraz pewność klasyfikacji.
     *
     * @param job     aktywowane zadanie z silnika Camunda 8
     * @param claimId identyfikator reklamacji
     * @return mapa zawierająca zmienne {@code claimCategory} oraz {@code aiConfidence}
     */
    @JobWorker(
            type = "ai-claim-classification",
            fetchVariables = {"claimId", "claimCategory", "aiConfidence", "description", "opis"},
            timeout = 30_000L,
            retryBackoff = 5_000L
    )
    public Map<String, Object> classifyClaim(
            ActivatedJob job,
            @Variable(name = "claimId") Long claimId
    ) {
        log.info("Uruchomiono worker ai-claim-classification dla reklamacji ID: {}.", claimId);
        try {
            return claimClassificationService.classify(claimId, job.getVariablesAsMap());
        } catch (IllegalArgumentException ex) {
            throw CamundaError.jobError(ex.getMessage(), Map.of(), 0, Duration.ZERO, ex);
        }
    }
}