package pl.edu.atar.firmakurierskaprojekt.reklamacja.klasyfikacjaai.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pl.edu.atar.firmakurierskaprojekt.reklamacja.jpa.ClaimEntity;
import pl.edu.atar.firmakurierskaprojekt.reklamacja.jpa.ClaimRepository;
import pl.edu.atar.firmakurierskaprojekt.reklamacja.jpa.ClaimStatus;

import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Klasyfikuje zgłoszenie reklamacyjne do jednej z kategorii ({@code DAMAGE}, {@code LOSS},
 * {@code DELAY} lub {@code UNKNOWN}) na podstawie słów kluczowych opisu oraz zapisuje wyznaczoną
 * kategorię, pewność klasyfikacji i status {@link ClaimStatus#UNDER_REVIEW} w encji {@link ClaimEntity}.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ClaimClassificationService {

    private static final Set<String> VALID_CATEGORIES = Set.of("DAMAGE", "LOSS", "DELAY");

    private final ClaimRepository claimRepository;

    /**
     * Wyznacza kategorię reklamacji i współczynnik pewności klasyfikacji oraz aktualizuje rekord
     * reklamacji w bazie danych.
     *
     * @param claimId   identyfikator reklamacji w bazie danych
     * @param variables zmienne procesu zawierające opis zgłoszenia lub wstępnie przekazaną kategorię
     * @return mapa zawierająca zmienne {@code claimCategory} oraz {@code aiConfidence}
     * @throws IllegalArgumentException gdy {@code claimId} jest {@code null} lub reklamacja nie istnieje
     */
    @Transactional
    public Map<String, Object> classify(Long claimId, Map<String, Object> variables) {
        ClaimEntity claim = claimRepository.getByIdOrThrow(claimId);
        Map<String, Object> safeVars = variables != null ? variables : Map.of();

        String existingCategory = stringOrNull(safeVars.get("claimCategory"));
        Double existingConfidence = doubleOrNull(safeVars.get("aiConfidence"));

        String category;
        double confidence;

        if (existingCategory != null && VALID_CATEGORIES.contains(existingCategory.toUpperCase(Locale.ROOT))) {
            category = existingCategory.toUpperCase(Locale.ROOT);
            confidence = existingConfidence != null ? existingConfidence : 0.9;
        } else {
            String description = firstNonBlank(
                    stringOrNull(safeVars.get("description")),
                    firstNonBlank(stringOrNull(safeVars.get("opis")), claim.getDescription())
            ).toLowerCase(Locale.ROOT);

            boolean damage = containsAny(description, "uszkod", "zniszcz", "rozbit", "pogniecion");
            boolean loss = containsAny(description, "zagin", "zagub", "brak paczki", "nie dotar");
            boolean delay = containsAny(description, "opóźn", "opozn", "spóźn", "spozn", "sla");

            int matches = (damage ? 1 : 0) + (loss ? 1 : 0) + (delay ? 1 : 0);
            if (matches != 1) {
                category = "UNKNOWN";
                confidence = 0.0;
            } else if (damage) {
                category = "DAMAGE";
                confidence = 0.85;
            } else if (loss) {
                category = "LOSS";
                confidence = 0.85;
            } else {
                category = "DELAY";
                confidence = 0.85;
            }
        }

        claim.setClaimCategory(category);
        claim.setAiConfidence(confidence);
        if (claim.getStatus() == ClaimStatus.SUBMITTED) {
            claim.setStatus(ClaimStatus.UNDER_REVIEW);
        }
        claimRepository.save(claim);

        log.info("Sklasyfikowano reklamację claimId={}, category={}, confidence={}", claimId, category, confidence);

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("claimCategory", category);
        result.put("aiConfidence", confidence);
        return result;
    }

    private static boolean containsAny(String text, String... tokens) {
        for (String token : tokens) {
            if (text.contains(token)) {
                return true;
            }
        }
        return false;
    }

    private static String stringOrNull(Object value) {
        if (value == null) {
            return null;
        }
        String s = value.toString().trim();
        return s.isEmpty() ? null : s;
    }

    private static Double doubleOrNull(Object value) {
        if (value == null) {
            return null;
        }
        if (value instanceof Number n) {
            return n.doubleValue();
        }
        try {
            return Double.parseDouble(value.toString().trim());
        } catch (NumberFormatException ex) {
            return null;
        }
    }

    private static String firstNonBlank(String a, String b) {
        if (a != null && !a.isBlank()) {
            return a;
        }
        return b != null ? b : "";
    }
}