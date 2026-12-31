package pl.edu.atar.firmakurierskaprojekt.reklamacja.archiwizacjaipowiadomienia.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pl.edu.atar.firmakurierskaprojekt.reklamacja.jpa.ClaimEntity;
import pl.edu.atar.firmakurierskaprojekt.reklamacja.jpa.ClaimRepository;
import pl.edu.atar.firmakurierskaprojekt.reklamacja.jpa.ClaimStatus;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Odpowiada za utrwalenie końcowej decyzji reklamacyjnej w tabeli {@code claims}
 * oraz przygotowanie komunikatów powiadomień o uznaniu lub odrzuceniu reklamacji
 * w procesie {@code Process_Claims}.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ClaimNotificationService {

    private final ClaimRepository claimRepository;

    /**
     * Zapisuje końcowy status reklamacji ({@link ClaimStatus#APPROVED} albo {@link ClaimStatus#REJECTED})
     * na podstawie wykonywanego elementu BPMN lub zmiennej {@code decyzja} i oznacza sprawę jako zarchiwizowaną.
     *
     * @param claimId   identyfikator reklamacji
     * @param elementId identyfikator zadania BPMN wywołującego archiwizację
     * @param variables zmienne procesu zawierające decyzję i uzasadnienie
     * @return mapa zawierająca {@code decyzja}, {@code uzasadnienie} oraz flagę {@code zarchiwizowano}
     * @throws IllegalArgumentException gdy {@code claimId} jest {@code null} lub reklamacja nie istnieje
     */
    @Transactional
    public Map<String, Object> archiveClaim(Long claimId, String elementId, Map<String, Object> variables) {
        ClaimEntity claim = claimRepository.getByIdOrThrow(claimId);
        Map<String, Object> safeVars = variables != null ? variables : Map.of();

        boolean approved = "Task_SaveArchiveApproved".equals(elementId)
                || "Uznana".equalsIgnoreCase(stringOrDefault(safeVars.get("decyzja"), ""));

        ClaimStatus targetStatus = approved ? ClaimStatus.APPROVED : ClaimStatus.REJECTED;
        if (claim.getStatus() != targetStatus) {
            claim.setStatus(targetStatus);
            claimRepository.save(claim);
        }

        String decision = approved ? "Uznana" : "Odrzucona";
        String reason = stringOrDefault(
                safeVars.get("uzasadnienie"),
                approved ? "Reklamacja uznana." : "Decyzja odmowna po weryfikacji."
        );

        log.info("Zarchiwizowano reklamację claimId={}, elementId={}, decyzja={}", claimId, elementId, decision);

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("decyzja", decision);
        result.put("uzasadnienie", reason);
        result.put("zarchiwizowano", true);
        return result;
    }

    /**
     * Przygotowuje powiadomienie dla klienta o uznaniu reklamacji i zleceniu wypłaty odszkodowania.
     *
     * @param claimId identyfikator reklamacji
     * @return mapa zawierająca treść komunikatu w zmiennej {@code powiadomienie}
     * @throws IllegalArgumentException gdy {@code claimId} jest {@code null} lub reklamacja nie istnieje
     */
    @Transactional(readOnly = true)
    public Map<String, Object> notifyApproval(Long claimId) {
        claimRepository.getByIdOrThrow(claimId);
        String message = "Uznano reklamację i zlecono wypłatę odszkodowania.";
        log.info("Powiadomienie o uznaniu reklamacji claimId={}", claimId);
        return Map.of("powiadomienie", message);
    }

    /**
     * Przygotowuje powiadomienie dla klienta o decyzji odmownej wraz z uzasadnieniem.
     *
     * @param claimId       identyfikator reklamacji
     * @param justification uzasadnienie odmowy przekazane w zmiennych procesu
     * @return mapa zawierająca treść komunikatu w zmiennej {@code powiadomienie}
     * @throws IllegalArgumentException gdy {@code claimId} jest {@code null} lub reklamacja nie istnieje
     */
    @Transactional(readOnly = true)
    public Map<String, Object> notifyRejection(Long claimId, Object justification) {
        claimRepository.getByIdOrThrow(claimId);
        String reason = stringOrDefault(justification, "Brak uzasadnienia.");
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