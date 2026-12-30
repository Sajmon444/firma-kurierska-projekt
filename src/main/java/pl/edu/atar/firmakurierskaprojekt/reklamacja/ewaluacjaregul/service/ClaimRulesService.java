package pl.edu.atar.firmakurierskaprojekt.reklamacja.ewaluacjaregul.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.kie.api.runtime.KieContainer;
import org.kie.api.runtime.KieSession;
import org.springframework.stereotype.Service;

import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

/**
 * Ewaluacja reguł reklamacyjnych z wykorzystaniem Drools
 * dla kategorii {@code DAMAGE}, {@code LOSS} oraz {@code DELAY}.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ClaimRulesService {

    private final KieContainer kieContainer;

    public Map<String, Object> validate(String expectedCategory, Map<String, Object> variables) {
        String category = stringOrDefault(variables.get("claimCategory"), expectedCategory)
                .toUpperCase(Locale.ROOT);

        Map<String, Object> facts = new LinkedHashMap<>(variables);
        facts.put("rodzaj", category);

        int firedRules = 0;
        KieSession kieSession = kieContainer.newKieSession();
        try {
            kieSession.insert(facts);
            firedRules = kieSession.fireAllRules();
        } finally {
            kieSession.dispose();
        }

        boolean formalRequirementsMet;
        boolean eligibleForFastTrack;
        String summary;

        if (firedRules > 0 && facts.containsKey("poprawna")) {
            boolean ok = Boolean.TRUE.equals(facts.get("poprawna"));
            formalRequirementsMet = ok;
            eligibleForFastTrack = ok;
            summary = "Reguły Drools (" + category + "): wynik=" + ok + " (odpalonych reguł: " + firedRules + ").";
        } else {
            // Brak kompletu danych pod regułę -> kierujemy do weryfikacji ręcznej pracownika
            formalRequirementsMet = boolOrDefault(variables.get("formalRequirementsMet"), true);
            eligibleForFastTrack = boolOrDefault(variables.get("claimEligibleForFastTrack"), false);
            summary = "Reguły Drools (" + category + "): brak pełnych danych, skierowano do weryfikacji ręcznej.";
        }

        log.info("Ewaluacja Drools category={}, firedRules={}, formalRequirementsMet={}, fastTrack={}",
                category, firedRules, formalRequirementsMet, eligibleForFastTrack);

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("claimCategory", category);
        result.put("poprawna", eligibleForFastTrack);
        result.put("formalRequirementsMet", formalRequirementsMet);
        result.put("claimEligibleForFastTrack", eligibleForFastTrack);
        result.put("ruleEvaluationSummary", summary);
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