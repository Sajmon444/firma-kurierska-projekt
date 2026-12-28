package pl.edu.atar.firmakurierskaprojekt.reklamacja.rozpatrzenieiwyplata.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pl.edu.atar.firmakurierskaprojekt.reklamacja.jpa.ClaimRepository;
import pl.edu.atar.firmakurierskaprojekt.reklamacja.jpa.ClaimStatus;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Obsługa automatycznej decyzji (uznanie / odrzucenie) oraz zlecenia wypłaty odszkodowania.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ClaimDecisionService {

    private final ClaimRepository claimRepository;

    @Transactional
    public Map<String, Object> autoApprove(Long claimId) {
        String justification = "Spełniono warunki szybkiej ścieżki (fast-track).";
        updateStatusIfPresent(claimId, ClaimStatus.APPROVED);
        log.info("Automatyczne uznanie reklamacji claimId={}", claimId);

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("decyzja", "Uznana");
        result.put("manualClaimApproved", true);
        result.put("uzasadnienie", justification);
        return result;
    }

    @Transactional
    public Map<String, Object> autoReject(Long claimId) {
        String justification = "Niespełnione wymogi formalne reklamacji.";
        updateStatusIfPresent(claimId, ClaimStatus.REJECTED);
        log.info("Automatyczne odrzucenie reklamacji claimId={}", claimId);

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("decyzja", "Odrzucona");
        result.put("manualClaimApproved", false);
        result.put("uzasadnienie", justification);
        return result;
    }

    public Map<String, Object> createPayoutOrder(Long claimId, long processInstanceKey) {
        String payoutReference = "WYPL-" + processInstanceKey;
        log.info("Zlecono wypłatę odszkodowania claimId={}, ref={}", claimId, payoutReference);

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("zlecenieWyplaty", payoutReference);
        return result;
    }

    private void updateStatusIfPresent(Long claimId, ClaimStatus status) {
        if (claimId == null) {
            return;
        }
        claimRepository.findById(claimId).ifPresent(claim -> {
            claim.setStatus(status);
            claimRepository.save(claim);
        });
    }
}