package pl.edu.atar.firmakurierskaprojekt.reklamacja.klasyfikacjaai.worker;

import io.camunda.client.annotation.JobWorker;
import io.camunda.client.api.response.ActivatedJob;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import pl.edu.atar.firmakurierskaprojekt.reklamacja.klasyfikacjaai.service.ClaimClassificationService;

import java.util.Map;

/**
 * Worker Zeebe dla zadania {@code ai-claim-classification}.
 */
@Component
@RequiredArgsConstructor
public class ClaimClassificationWorker {

    private final ClaimClassificationService claimClassificationService;

    @JobWorker(type = "ai-claim-classification")
    public Map<String, Object> classifyClaim(ActivatedJob job) {
        Long claimId = extractLong(job.getVariablesAsMap().get("claimId"));
        return claimClassificationService.classify(claimId, job.getVariablesAsMap());
    }

    private static Long extractLong(Object value) {
        if (value == null) {
            return null;
        }
        if (value instanceof Number n) {
            return n.longValue();
        }
        try {
            return Long.parseLong(value.toString().trim());
        } catch (NumberFormatException ex) {
            return null;
        }
    }
}