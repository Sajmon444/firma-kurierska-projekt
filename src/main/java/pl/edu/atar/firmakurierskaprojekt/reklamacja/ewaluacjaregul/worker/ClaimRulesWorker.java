package pl.edu.atar.firmakurierskaprojekt.reklamacja.ewaluacjaregul.worker;

import io.camunda.client.annotation.JobWorker;
import io.camunda.client.api.response.ActivatedJob;
import io.camunda.client.exception.CamundaError;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import pl.edu.atar.firmakurierskaprojekt.reklamacja.ewaluacjaregul.service.ClaimRulesService;

import java.time.Duration;
import java.util.Map;

/**
 * Grupuje workery Camundy obsługujące zadania ewaluacji reguł Drools w procesie {@code Process_Claims}:
 * weryfikację uszkodzenia ({@code drools-damage-validation}), zagubienia ({@code drools-loss-validation})
 * oraz opóźnienia ({@code drools-delay-validation}).
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ClaimRulesWorker {

    private final ClaimRulesService claimRulesService;

    /**
     * Uruchamia weryfikację reguł Drools dla reklamacji dotyczącej uszkodzenia przesyłki.
     *
     * @param job aktywowane zadanie z silnika Camunda 8
     * @return mapa wynikowych zmiennych kwalifikacyjnych procesu
     */
    @JobWorker(
            type = "drools-damage-validation",
            fetchVariables = {
                    "claimId", "packageId", "claimCategory",
                    "protokol", "hasProtocol", "dniOdDoreczenia", "daysSinceDelivery",
                    "wycena", "valuation", "formalRequirementsMet"
            },
            timeout = 30_000L,
            retryBackoff = 5_000L
    )
    public Map<String, Object> validateDamage(ActivatedJob job) {
        return evaluate("DAMAGE", job);
    }

    /**
     * Uruchamia weryfikację reguł Drools dla reklamacji dotyczącej zagubienia przesyłki.
     *
     * @param job aktywowane zadanie z silnika Camunda 8
     * @return mapa wynikowych zmiennych kwalifikacyjnych procesu
     */
    @JobWorker(
            type = "drools-loss-validation",
            fetchVariables = {
                    "claimId", "packageId", "claimCategory",
                    "statusTrackingu", "dniOdNadania",
                    "wycena", "valuation", "formalRequirementsMet"
            },
            timeout = 30_000L,
            retryBackoff = 5_000L
    )
    public Map<String, Object> validateLoss(ActivatedJob job) {
        return evaluate("LOSS", job);
    }

    /**
     * Uruchamia weryfikację reguł Drools dla reklamacji dotyczącej opóźnienia doręczenia.
     *
     * @param job aktywowane zadanie z silnika Camunda 8
     * @return mapa wynikowych zmiennych kwalifikacyjnych procesu
     */
    @JobWorker(
            type = "drools-delay-validation",
            fetchVariables = {
                    "claimId", "packageId", "claimCategory",
                    "gwarantowanaGodzina", "guaranteedHour", "minutyPoSLA", "minutesAfterSla",
                    "wycena", "valuation", "formalRequirementsMet"
            },
            timeout = 30_000L,
            retryBackoff = 5_000L
    )
    public Map<String, Object> validateDelay(ActivatedJob job) {
        return evaluate("DELAY", job);
    }

    private Map<String, Object> evaluate(String category, ActivatedJob job) {
        log.info("Uruchomiono worker walidacji reguł Drools ({}) dla zadania {}.", category, job.getType());
        try {
            return claimRulesService.validate(category, job.getVariablesAsMap());
        } catch (IllegalArgumentException ex) {
            throw CamundaError.jobError(ex.getMessage(), Map.of(), 0, Duration.ZERO, ex);
        }
    }
}