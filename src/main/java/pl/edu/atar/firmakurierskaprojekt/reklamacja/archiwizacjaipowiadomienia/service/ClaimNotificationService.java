package pl.edu.atar.firmakurierskaprojekt.reklamacja.archiwizacjaipowiadomienia.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pl.edu.atar.firmakurierskaprojekt.reklamacja.jpa.ClaimRepository;
import pl.edu.atar.firmakurierskaprojekt.reklamacja.jpa.ClaimStatus;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Archiwizacja decyzji reklamacyjnej w {@code claims} oraz przygotowanie powiadomień dla klienta.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ClaimNotificationService {

    private final ClaimRepository claimRepository;

    @Transactional
    public Map<String, Object> archiveClaim(Long claimId, String elementId, Map<String, Object> variables) {
        boolean approved = "Task_SaveArchiveApproved".equals(elementId)
                || "Uznana".equalsIgnoreCase(stringOrDefault(variables.get("decyzja"), ""));

        String decision = approved ? "Uznana" : "Odrzucona";
        String reason = stringOrDefault(
                variables.get("uzasadnienie"),
                approved ? "Reklamacja uznana." : "Decyzja odmowna po weryfikacji."
        );

        if (claimId != null) {
            claimRepository.findById(claimId).ifPresent(claim -> {
                claim.setStatus(approved ? ClaimStatus.APPROVED : ClaimStatus.REJECTED);
                claimRepository.save(claim);
            });
        }

        log.info("Zarchiwizowano reklamację claimId={}, elementId={}, decyzja={}", claimId, elementId, decision);

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("decyzja", decision);
        result.put("uzasadnienie", reason);
        result.put("zarchiwizowano", true);
        return result;
    }

    public Map<String, Object> notifyApproval(Long claimId) {
        String message = "Uznano reklamację i zlecono wypłatę odszkodowania.";
        log.info("Powiadomienie o uznaniu reklamacji claimId={}", claimId);
        return Map.of("powiadomienie", message);
    }

    public Map<String, Object> notifyRejection(Long claimId, Object justification) {
        String reason = justification != null ? justification.toString() : "Brak uzasadnienia.";
        String message = "Odrzucono reklamację. " + reason;
        log.info("Powiadomienie o odmowie reklamacji claimId={}", claimId);
        return Map.of("powiadomienie", message);
    }

    private static String stringOrDefault(Object value, String fallback) {
        if (value == null) {
            return fallback;
        }
        String s = value.toString().trim();
        return s.isEmpty() ? fallback : s;
    }
}