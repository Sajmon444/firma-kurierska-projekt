package pl.edu.atar.firmakurierskaprojekt.reklamacja.zgloszeniereklamacji.controller;

import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import pl.edu.atar.firmakurierskaprojekt.reklamacja.zgloszeniereklamacji.dto.ClaimSubmissionRequest;
import pl.edu.atar.firmakurierskaprojekt.reklamacja.zgloszeniereklamacji.dto.ClaimSummaryDto;
import pl.edu.atar.firmakurierskaprojekt.reklamacja.zgloszeniereklamacji.service.ClaimSubmissionService;

import java.security.Principal;
import java.util.List;
import java.util.Map;

/**
 * Kontroler REST do składania reklamacji i podglądu własnych zgłoszeń.
 * Nie jest jeszcze podpięty do reszty aplikacji ani widoków.
 *
 * @author Szymon Pawełczyk
 */
@RestController
@RequestMapping("/api/reklamacja/zgloszenia")
@RequiredArgsConstructor
public class ClaimSubmissionController {

    private final ClaimSubmissionService claimSubmissionService;

    /**
     * Zapisuje reklamację i startuje proces {@code Process_Claims}.
     *
     * @param request   dane reklamacji
     * @param principal zalogowany użytkownik
     * @return mapa z kluczem instancji procesu w Camundzie
     */
    @PostMapping
    public Map<String, Object> submitClaim(
            @RequestBody ClaimSubmissionRequest request,
            Principal principal
    ) {
        long processInstanceKey = claimSubmissionService.startClaimProcess(principal.getName(), request);
        return Map.of("processInstanceKey", processInstanceKey);
    }

    /**
     * Zwraca reklamacje zalogowanego użytkownika.
     *
     * @param principal zalogowany użytkownik
     * @return lista zgłoszeń
     */
    @GetMapping
    public List<ClaimSummaryDto> getMyClaims(Principal principal) {
        return claimSubmissionService.getClaimsForUser(principal.getName());
    }
}
