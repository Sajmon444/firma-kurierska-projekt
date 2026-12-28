package pl.edu.atar.firmakurierskaprojekt.reklamacja.ewaluacjaregul.service;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

/**
 * Wstępna ewaluacja reguł reklamacyjnych (stub pod Drools) dla kategorii
 * {@code DAMAGE}, {@code LOSS} oraz {@code DELAY}.
 */
@Slf4j
@Service
public class ClaimRulesService {

    public Map<String, Object> validate(String expectedCategory, Map<String, Object> variables) {
        String category = stringOrDefault(variables.get("claimCategory"), expectedCategory)
                .toUpperCase(Locale.ROOT);

        boolean formalRequirementsMet = boolOrDefault(variables.get("formalRequirementsMet"), true);
        boolean eligibleForFastTrack = boolOrDefault(variables.get("claimEligibleForFastTrack"), false);

        if (!variables.containsKey("claimEligibleForFastTrack")) {
            eligibleForFastTrack = formalRequirementsMet
                    && switch (category) {
                case "DELAY" -> boolOrDefault(variables.get("slaBreached"), true);
                case "DAMAGE" -> boolOrDefault(variables.get("protocolAttached"), false);
                case "LOSS" -> boolOrDefault(variables.get("lostConfirmed"), false);
                default -> false;
            };
        }

        if (!formalRequirementsMet) {
            eligibleForFastTrack = false;
        }

        String ruleReason = switch (category) {
            case "DAMAGE" -> formalRequirementsMet
                    ? "Reguły uszkodzenia (stub Drools): weryfikacja protokołu i terminu 7 dni."
                    : "Reguły uszkodzenia (stub Drools): brak wymogów formalnych.";
            case "LOSS" -> formalRequirementsMet
                    ? "Reguły zagubienia (stub Drools): weryfikacja statusu trackingu i 30 dni."
                    : "Reguły zagubienia (stub Drools): brak wymogów formalnych.";
            default -> formalRequirementsMet
                    ? "Reguły opóźnienia (stub Drools): weryfikacja SLA / gwarantowanej godziny."
                    : "Reguły opóźnienia (stub Drools): brak wymogów formalnych.";
        };

        log.info("Ewaluacja reguł category={}, formalRequirementsMet={}, fastTrack={}",
                category, formalRequirementsMet, eligibleForFastTrack);

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("claimCategory", category);
        result.put("formalRequirementsMet", formalRequirementsMet);
        result.put("claimEligibleForFastTrack", eligibleForFastTrack);
        result.put("ruleEvaluationSummary", ruleReason);
        return result;
    }

    private static String stringOrDefault(Object value, String fallback) {
        if (value == null) {
            return fallback;
        }
        String s = value.toString().trim();
        return s.isEmpty() ? fallback : s;
    }

    private static boolean boolOrDefault(Object value, boolean fallback) {
        if (value == null) {
            return fallback;
        }
        if (value instanceof Boolean b) {
            return b;
        }
        return Boolean.parseBoolean(value.toString().trim());
    }
}