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
 * Kontroler REST obsługujący składanie zgłoszeń reklamacyjnych oraz odczyt reklamacji
 * należących do zalogowanego użytkownika pod ścieżką {@code /api/reklamacja/zgloszenia}.
 *
 * @author Szymon Pawełczyk
 */
@RestController
@RequestMapping("/api/reklamacja/zgloszenia")
@RequiredArgsConstructor
public class ClaimSubmissionController {

    private final ClaimSubmissionService claimSubmissionService;

    /**
     * Rejestruje nowe zgłoszenie reklamacyjne i uruchamia instancję procesu {@code Process_Claims}.
     *
     * @param request   dane zgłoszenia reklamacyjnego
     * @param principal aktualnie uwierzytelniony użytkownik
     * @return mapa zawierająca klucz uruchomionej instancji procesu ({@code processInstanceKey})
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
     * Zwraca listę reklamacji złożonych przez aktualnie zalogowanego użytkownika.
     *
     * @param principal aktualnie uwierzytelniony użytkownik
     * @return lista obiektów {@link ClaimSummaryDto} posortowana od najnowszych zgłoszeń
     */
    @GetMapping
    public List<ClaimSummaryDto> getMyClaims(Principal principal) {
        return claimSubmissionService.getClaimsForUser(principal.getName());
    }
}
