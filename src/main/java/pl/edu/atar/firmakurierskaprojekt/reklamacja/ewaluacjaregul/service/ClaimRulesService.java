package pl.edu.atar.firmakurierskaprojekt.reklamacja.ewaluacjaregul.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.kie.api.runtime.KieContainer;
import org.kie.api.runtime.KieSession;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.jpa.PackageEntity;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.jpa.PackageRepository;
import pl.edu.atar.firmakurierskaprojekt.reklamacja.jpa.ClaimEntity;
import pl.edu.atar.firmakurierskaprojekt.reklamacja.jpa.ClaimRepository;

import java.time.Duration;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

/**
 * Ewaluacja reguł reklamacyjnych z wykorzystaniem Drools
 * dla kategorii {@code DAMAGE}, {@code LOSS} oraz {@code DELAY}.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ClaimRulesService {

    private static final double FAST_TRACK_MAX_VALUATION = 500.0;

    private final KieContainer kieContainer;
    private final ClaimRepository claimRepository;
    private final PackageRepository packageRepository;

    @Transactional(readOnly = true)
    public Map<String, Object> validate(String expectedCategory, Map<String, Object> variables) {
        Map<String, Object> safeVars = variables != null ? variables : Map.of();

        Long claimId = toLong(safeVars.get("claimId"));
        Optional<ClaimEntity> claimOpt = claimId != null ? claimRepository.findById(claimId) : Optional.empty();

        Long packageId = toLong(safeVars.get("packageId"));
        if (packageId == null && claimOpt.isPresent()) {
            packageId = claimOpt.get().getPackageId();
        }
        Optional<PackageEntity> packageOpt = packageId != null ? packageRepository.findById(packageId) : Optional.empty();

        String category = resolveCategory(expectedCategory, safeVars, claimOpt.orElse(null));

        Map<String, Object> facts = buildFacts(category, safeVars, claimOpt.orElse(null), packageOpt.orElse(null));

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

        if (firedRules > 0 && facts.containsKey("formalRequirementsMet")) {
            formalRequirementsMet = boolOrDefault(facts.get("formalRequirementsMet"), false);

            if (facts.containsKey("claimEligibleForFastTrack")) {
                eligibleForFastTrack = formalRequirementsMet
                        && boolOrDefault(facts.get("claimEligibleForFastTrack"), false);
            } else {
                Double valuation = toDouble(facts.get("wycena"));
                eligibleForFastTrack = formalRequirementsMet
                        && valuation != null
                        && valuation > 0.0
                        && valuation <= FAST_TRACK_MAX_VALUATION;
            }

            summary = String.format(
                    Locale.ROOT,
                    "Reguły Drools (%s): formalnieOK=%s, fastTrack=%s (odpalonych reguł: %d).",
                    category, formalRequirementsMet, eligibleForFastTrack, firedRules
            );
        } else {
            formalRequirementsMet = boolOrDefault(safeVars.get("formalRequirementsMet"), false);
            eligibleForFastTrack = false;
            summary = "Reguły Drools (" + category + "): brak kompletu faktów pod regułę, skierowano do weryfikacji ręcznej.";
        }

        log.info("Ewaluacja Drools claimId={}, packageId={}, category={}, firedRules={}, formalRequirementsMet={}, fastTrack={}",
                claimId, packageId, category, firedRules, formalRequirementsMet, eligibleForFastTrack);

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("claimCategory", category);
        result.put("poprawna", formalRequirementsMet);
        result.put("formalRequirementsMet", formalRequirementsMet);
        result.put("claimEligibleForFastTrack", eligibleForFastTrack);
        result.put("ruleEvaluationSummary", summary);
        return result;
    }

    private Map<String, Object> buildFacts(
            String category,
            Map<String, Object> vars,
            ClaimEntity claim,
            PackageEntity pkg
    ) {
        Map<String, Object> facts = new LinkedHashMap<>(vars);
        facts.put("rodzaj", category);

        switch (category) {
            case "DAMAGE" -> {
                Boolean protocol = firstNonNullBoolean(vars.get("protokol"), vars.get("hasProtocol"));
                Long daysSinceDelivery = firstNonNullLong(
                        vars.get("dniOdDoreczenia"),
                        daysBetween(pkg != null ? pkg.getCreatedAt() : null, claim != null ? claim.getCreatedAt() : null)
                );
                Double valuation = firstNonNullDouble(vars.get("wycena"), vars.get("valuation"));

                if (protocol != null) {
                    facts.put("protokol", protocol);
                }
                if (daysSinceDelivery != null) {
                    facts.put("dniOdDoreczenia", daysSinceDelivery);
                }
                if (valuation != null) {
                    facts.put("wycena", valuation);
                }
            }
            case "LOSS" -> {
                String trackingStatus = stringOrNull(vars.get("statusTrackingu"));
                if (trackingStatus == null && pkg != null && pkg.getStatus() != null) {
                    trackingStatus = pkg.getStatus().name();
                }
                Long daysSinceDispatch = firstNonNullLong(
                        vars.get("dniOdNadania"),
                        daysBetween(pkg != null ? pkg.getCreatedAt() : null, claim != null ? claim.getCreatedAt() : null)
                );

                if (trackingStatus != null) {
                    facts.put("statusTrackingu", trackingStatus);
                }
                if (daysSinceDispatch != null) {
                    facts.put("dniOdNadania", daysSinceDispatch);
                }
            }
            case "DELAY" -> {
                Boolean guaranteedHour = firstNonNullBoolean(vars.get("gwarantowanaGodzina"), vars.get("guaranteedHour"));
                Long minutesAfterSla = firstNonNullLong(vars.get("minutyPoSLA"), vars.get("minutesAfterSla"));

                if (guaranteedHour != null) {
                    facts.put("gwarantowanaGodzina", guaranteedHour);
                }
                if (minutesAfterSla != null) {
                    facts.put("minutyPoSLA", minutesAfterSla);
                }
            }
            default -> log.warn("Nieznana kategoria reklamacji w Drools: {}", category);
        }

        return facts;
    }

    private static String resolveCategory(String expectedCategory, Map<String, Object> vars, ClaimEntity claim) {
        String fromVars = stringOrNull(vars.get("claimCategory"));
        if (fromVars != null && !"UNKNOWN".equalsIgnoreCase(fromVars)) {
            return fromVars.toUpperCase(Locale.ROOT);
        }
        if (claim != null && claim.getClaimCategory() != null && !claim.getClaimCategory().isBlank()) {
            return claim.getClaimCategory().trim().toUpperCase(Locale.ROOT);
        }
        String fallback = stringOrNull(expectedCategory);
        return fallback != null ? fallback.toUpperCase(Locale.ROOT) : "DAMAGE";
    }

    private static Long daysBetween(Instant start, Instant end) {
        if (start == null || end == null) {
            return null;
        }
        return Math.max(0L, Duration.between(start, end).toDays());
    }


    private static Boolean firstNonNullBoolean(Object first, Object second) {
        Boolean b1 = toBoolean(first);
        return b1 != null ? b1 : toBoolean(second);
    }

    private static Long firstNonNullLong(Object first, Object second) {
        Long l1 = toLong(first);
        return l1 != null ? l1 : toLong(second);
    }

    private static Double firstNonNullDouble(Object first, Object second) {
        Double d1 = toDouble(first);
        return d1 != null ? d1 : toDouble(second);
    }

    private static String stringOrNull(Object value) {
        if (value == null) {
            return null;
        }
        String s = value.toString().trim();
        return s.isEmpty() ? null : s;
    }

    private static Boolean toBoolean(Object value) {
        if (value == null) {
            return null;
        }
        if (value instanceof Boolean b) {
            return b;
        }
        String s = value.toString().trim();
        if ("true".equalsIgnoreCase(s)) {
            return Boolean.TRUE;
        }
        if ("false".equalsIgnoreCase(s)) {
            return Boolean.FALSE;
        }
        return null;
    }

    private static boolean boolOrDefault(Object value, boolean fallback) {
        Boolean b = toBoolean(value);
        return b != null ? b : fallback;
    }

    private static Long toLong(Object value) {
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

    private static Double toDouble(Object value) {
        if (value == null) {
            return null;
        }
        if (value instanceof Number n) {
            return n.doubleValue();
        }
        try {
            return Double.parseDouble(value.toString().trim().replace(',', '.'));
        } catch (NumberFormatException ex) {
            return null;
        }
    }
}