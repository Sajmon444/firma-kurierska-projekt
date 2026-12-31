package pl.edu.atar.firmakurierskaprojekt.reklamacja.rozpatrzenieiwyplata.service;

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
 * Realizuje automatyczne decyzje rozstrzygające reklamację (uznanie w trybie fast-track
 * oraz odrzucenie formalne) i generuje zlecenie wypłaty odszkodowania w procesie {@code Process_Claims}.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ClaimDecisionService {

    private final ClaimRepository claimRepository;

    /**
     * Automatycznie uznaje reklamację zakwalifikowaną do szybkiej ścieżki (fast-track)
     * i zapisuje status {@link ClaimStatus#APPROVED}.
     *
     * @param claimId identyfikator reklamacji
     * @return mapa zmiennych procesu zawierająca {@code decyzja} oraz {@code uzasadnienie}
     * @throws IllegalArgumentException gdy {@code claimId} jest {@code null} lub reklamacja nie istnieje
     */
    @Transactional
    public Map<String, Object> autoApprove(Long claimId) {
        ClaimEntity claim = claimRepository.getByIdOrThrow(claimId);
        claim.setStatus(ClaimStatus.APPROVED);
        claimRepository.save(claim);

        String justification = "Spełniono warunki szybkiej ścieżki (fast-track).";
        log.info("Automatyczne uznanie reklamacji claimId={}", claimId);

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("decyzja", "Uznana");
        result.put("uzasadnienie", justification);
        return result;
    }

    /**
     * Automatycznie odrzuca reklamację niespełniającą wymogów formalnych
     * i zapisuje status {@link ClaimStatus#REJECTED}.
     *
     * @param claimId identyfikator reklamacji
     * @return mapa zmiennych procesu zawierająca {@code decyzja} oraz {@code uzasadnienie}
     * @throws IllegalArgumentException gdy {@code claimId} jest {@code null} lub reklamacja nie istnieje
     */
    @Transactional
    public Map<String, Object> autoReject(Long claimId) {
        ClaimEntity claim = claimRepository.getByIdOrThrow(claimId);
        claim.setStatus(ClaimStatus.REJECTED);
        claimRepository.save(claim);

        String justification = "Niespełnione wymogi formalne reklamacji.";
        log.info("Automatyczne odrzucenie reklamacji claimId={}", claimId);

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("decyzja", "Odrzucona");
        result.put("uzasadnienie", justification);
        return result;
    }

    /**
     * Tworzy referencję zlecenia wypłaty odszkodowania dla istniejącej reklamacji.
     *
     * @param claimId            identyfikator reklamacji
     * @param processInstanceKey klucz instancji procesu w Camundzie 8
     * @return mapa zawierająca zmienną {@code zlecenieWyplaty}
     * @throws IllegalArgumentException gdy {@code claimId} jest {@code null} lub reklamacja nie istnieje
     */
    @Transactional(readOnly = true)
    public Map<String, Object> createPayoutOrder(Long claimId, long processInstanceKey) {
        claimRepository.getByIdOrThrow(claimId);
        String payoutReference = "WYPL-" + processInstanceKey;
        log.info("Zlecono wypłatę odszkodowania claimId={}, ref={}", claimId, payoutReference);

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("zlecenieWyplaty", payoutReference);
        return result;
    }
}