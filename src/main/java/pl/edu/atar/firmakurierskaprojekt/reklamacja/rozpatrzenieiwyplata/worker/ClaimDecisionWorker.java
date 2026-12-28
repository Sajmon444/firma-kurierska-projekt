package pl.edu.atar.firmakurierskaprojekt.reklamacja.rozpatrzenieiwyplata.worker;

import io.camunda.client.annotation.JobWorker;
import io.camunda.client.api.response.ActivatedJob;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import pl.edu.atar.firmakurierskaprojekt.reklamacja.rozpatrzenieiwyplata.service.ClaimDecisionService;

import java.util.Map;

/**
 * Workery Zeebe dla automatycznych decyzji oraz zlecenia wypłaty w procesie {@code Process_Claims}.
 */
@Component
@RequiredArgsConstructor
public class ClaimDecisionWorker {

    private final ClaimDecisionService claimDecisionService;

    @JobWorker(type = "claim-auto-approve")
    public Map<String, Object> autoApprove(ActivatedJob job) {
        return claimDecisionService.autoApprove(extractLong(job.getVariablesAsMap().get("claimId")));
    }

    @JobWorker(type = "claim-auto-reject")
    public Map<String, Object> autoReject(ActivatedJob job) {
        return claimDecisionService.autoReject(extractLong(job.getVariablesAsMap().get("claimId")));
    }

    @JobWorker(type = "claim-payout")
    public Map<String, Object> payout(ActivatedJob job) {
        return claimDecisionService.createPayoutOrder(
                extractLong(job.getVariablesAsMap().get("claimId")),
                job.getProcessInstanceKey()
        );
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