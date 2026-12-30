package pl.edu.atar.firmakurierskaprojekt.reklamacja.ewaluacjaregul.worker;

import io.camunda.client.annotation.JobWorker;
import io.camunda.client.api.response.ActivatedJob;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import pl.edu.atar.firmakurierskaprojekt.reklamacja.ewaluacjaregul.service.ClaimRulesService;

import java.util.Map;

/**
 * Workery Zeebe dla zadań walidacji reguł Drools w procesie {@code Process_Claims}.
 */
@Component
@RequiredArgsConstructor
public class ClaimRulesWorker {

    private final ClaimRulesService claimRulesService;

    @JobWorker(type = "drools-damage-validation")
    public Map<String, Object> validateDamage(ActivatedJob job) {
        return claimRulesService.validate("DAMAGE", job.getVariablesAsMap());
    }

    @JobWorker(type = "drools-loss-validation")
    public Map<String, Object> validateLoss(ActivatedJob job) {
        return claimRulesService.validate("LOSS", job.getVariablesAsMap());
    }

    @JobWorker(type = "drools-delay-validation")
    public Map<String, Object> validateDelay(ActivatedJob job) {
        return claimRulesService.validate("DELAY", job.getVariablesAsMap());
    }
}