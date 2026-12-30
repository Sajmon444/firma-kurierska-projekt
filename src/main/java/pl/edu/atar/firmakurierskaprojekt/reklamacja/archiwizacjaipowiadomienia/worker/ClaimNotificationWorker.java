package pl.edu.atar.firmakurierskaprojekt.reklamacja.archiwizacjaipowiadomienia.worker;

import io.camunda.client.annotation.JobWorker;
import io.camunda.client.api.response.ActivatedJob;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import pl.edu.atar.firmakurierskaprojekt.reklamacja.archiwizacjaipowiadomienia.service.ClaimNotificationService;

import java.util.Map;

/**
 * Workery Zeebe dla archiwizacji i powiadomień w procesie {@code Process_Claims}.
 */
@Component
@RequiredArgsConstructor
public class ClaimNotificationWorker {

    private final ClaimNotificationService claimNotificationService;

    @JobWorker(type = "claim-archive")
    public Map<String, Object> archive(ActivatedJob job) {
        Long claimId = extractLong(job.getVariablesAsMap().get("claimId"));
        return claimNotificationService.archiveClaim(claimId, job.getElementId(), job.getVariablesAsMap());
    }

    @JobWorker(type = "claim-notify-approval")
    public Map<String, Object> notifyApproval(ActivatedJob job) {
        Long claimId = extractLong(job.getVariablesAsMap().get("claimId"));
        return claimNotificationService.notifyApproval(claimId);
    }

    @JobWorker(type = "claim-notify-rejection")
    public Map<String, Object> notifyRejection(ActivatedJob job) {
        Long claimId = extractLong(job.getVariablesAsMap().get("claimId"));
        return claimNotificationService.notifyRejection(claimId, job.getVariable("uzasadnienie"));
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