package pl.edu.atar.firmakurierskaprojekt.reklamacja.ewaluacjaregul.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.kie.api.runtime.KieContainer;
import org.kie.api.runtime.KieSession;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.jpa.PackageEntity;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.jpa.PackageRepository;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.jpa.PackageStatus;
import pl.edu.atar.firmakurierskaprojekt.reklamacja.jpa.ClaimEntity;
import pl.edu.atar.firmakurierskaprojekt.reklamacja.jpa.ClaimRepository;

import java.time.Duration;
import java.time.Instant;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Ewaluuje reguły biznesowe Drools ({@code rules/reklamacje.drl}) dla zgłoszeń reklamacyjnych
 * w kategoriach {@code DAMAGE}, {@code LOSS} oraz {@code DELAY}. Łączy zmienne procesu z danymi
 * encji {@link ClaimEntity} i {@link PackageEntity}, a w przypadku braku kompletu faktów
 * pozostawia {@code formalRequirementsMet = null}, kierując sprawę do weryfikacji ręcznej.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ClaimRulesService {

    private static final Set<String> VALID_CATEGORIES = Set.of("DAMAGE", "LOSS", "DELAY");
    private static final Set<PackageStatus> NON_LOST_PACKAGE_STATUSES = EnumSet.of(
            PackageStatus.REGISTERED,
            PackageStatus.PAID,
            PackageStatus.CANCELLED,
            PackageStatus.DELIVERED,
            PackageStatus.RETURNED
    );

    private final KieContainer kieContainer;
    private final ClaimRepository claimRepository;
    private final PackageRepository packageRepository;

    /**
     * Przeprowadza walidację formalną oraz kwalifikację do szybkiej ścieżki (fast-track) w silniku Drools
     * dla wskazanej kategorii reklamacji.
     *
     * @param expectedCategory kategoria wynikająca z obsługiwanego zadania BPMN ({@code DAMAGE}, {@code LOSS}, {@code DELAY})
     * @param variables        mapa zmiennych procesu przekazanych do zadania
     * @return mapa wynikowych zmiennych procesu ({@code claimCategory}, {@code poprawna},
     *         {@code formalRequirementsMet}, {@code claimEligibleForFastTrack}, {@code ruleEvaluationSummary})
     * @throws IllegalArgumentException gdy przekazano identyfikator {@code claimId}, który nie istnieje w bazie
     */
    @Transactional(readOnly = true)
    public Map<String, Object> validate(String expectedCategory, Map<String, Object> variables) {
        Map<String, Object> safeVars = variables != null ? variables : Map.of();

        Long claimId = toLong(safeVars.get("claimId"));
        ClaimEntity claim = claimId != null ? claimRepository.getByIdOrThrow(claimId) : null;

        Long packageId = toLong(safeVars.get("packageId"));
        if (packageId == null && claim != null) {
            packageId = claim.getPackageId();
        }
        PackageEntity pkg = packageId != null ? packageRepository.findById(packageId).orElse(null) : null;

        String category = resolveCategory(expectedCategory, safeVars, claim);
        Map<String, Object> facts = buildFacts(category, safeVars, claim, pkg);

        int firedRules;
        KieSession kieSession = kieContainer.newKieSession();
        try {
            kieSession.insert(facts);
            firedRules = kieSession.fireAllRules();
        } finally {
            kieSession.dispose();
        }

        Boolean formalRequirementsMet;
        boolean eligibleForFastTrack;
        String summary;

        if (firedRules > 0 && facts.containsKey("formalRequirementsMet")) {
            formalRequirementsMet = toBoolean(facts.get("formalRequirementsMet"));
            eligibleForFastTrack = Boolean.TRUE.equals(formalRequirementsMet)
                    && Boolean.TRUE.equals(toBoolean(facts.get("claimEligibleForFastTrack")));
            summary = String.format(
                    Locale.ROOT,
                    "Reguły Drools (%s): formalnieOK=%s, fastTrack=%s (odpalonych reguł: %d).",
                    category, formalRequirementsMet, eligibleForFastTrack, firedRules
            );
        } else {
            // Brak kompletu faktów -> null omija warunek F_FormalReject (= false) i trafia do Task_ManualReview
            formalRequirementsMet = toBoolean(safeVars.get("formalRequirementsMet"));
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
        Map<String, Object> facts = new LinkedHashMap<>();
        facts.put("rodzaj", category);

        Double valuation = firstNonNullDouble(vars.get("wycena"), vars.get("valuation"));
        if (valuation != null) {
            facts.put("wycena", valuation);
        }

        switch (category) {
            case "DAMAGE" -> {
                Boolean protocol = firstNonNullBoolean(vars.get("protokol"), vars.get("hasProtocol"));
                // shortcut: PackageEntity has no deliveredAt timestamp; without dniOdDoreczenia variable, route to manual review
                Long daysSinceDelivery = firstNonNullLong(vars.get("dniOdDoreczenia"), vars.get("daysSinceDelivery"));

                if (protocol != null) {
                    facts.put("protokol", protocol);
                }
                if (daysSinceDelivery != null) {
                    facts.put("dniOdDoreczenia", daysSinceDelivery);
                }
            }
            case "LOSS" -> {
                String trackingStatus = stringOrNull(vars.get("statusTrackingu"));
                if (trackingStatus == null && pkg != null && pkg.getStatus() != null) {
                    trackingStatus = NON_LOST_PACKAGE_STATUSES.contains(pkg.getStatus())
                            ? pkg.getStatus().name()
                            : "NIEDORECZONA";
                }
                Instant dispatchInstant = pkg != null
                        ? (pkg.getPlacedAt() != null ? pkg.getPlacedAt() : pkg.getCreatedAt())
                        : null;
                Long daysSinceDispatch = firstNonNullLong(
                        vars.get("dniOdNadania"),
                        daysBetween(dispatchInstant, claim != null ? claim.getCreatedAt() : null)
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
        String fromVars = normalizeValidCategory(stringOrNull(vars.get("claimCategory")));
        if (fromVars != null) {
            return fromVars;
        }
        String fromEntity = claim != null ? normalizeValidCategory(stringOrNull(claim.getClaimCategory())) : null;
        if (fromEntity != null) {
            return fromEntity;
        }
        String fallback = normalizeValidCategory(stringOrNull(expectedCategory));
        return fallback != null ? fallback : "DAMAGE";
    }

    private static String normalizeValidCategory(String rawCategory) {
        if (rawCategory == null) {
            return null;
        }
        String upper = rawCategory.toUpperCase(Locale.ROOT);
        return VALID_CATEGORIES.contains(upper) ? upper : null;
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