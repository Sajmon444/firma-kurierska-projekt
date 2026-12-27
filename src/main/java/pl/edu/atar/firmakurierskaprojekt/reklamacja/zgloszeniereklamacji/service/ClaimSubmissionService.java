package pl.edu.atar.firmakurierskaprojekt.reklamacja.zgloszeniereklamacji.service;

import io.camunda.client.CamundaClient;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pl.edu.atar.firmakurierskaprojekt.reklamacja.jpa.ClaimEntity;
import pl.edu.atar.firmakurierskaprojekt.reklamacja.jpa.ClaimRepository;
import pl.edu.atar.firmakurierskaprojekt.reklamacja.jpa.ClaimStatus;
import pl.edu.atar.firmakurierskaprojekt.reklamacja.zgloszeniereklamacji.dto.ClaimSubmissionRequest;
import pl.edu.atar.firmakurierskaprojekt.reklamacja.zgloszeniereklamacji.dto.ClaimSummaryDto;

import java.time.Clock;
import java.time.Instant;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Sprawdza zgłoszenie reklamacyjne, zapisuje je w bazie i uruchamia proces {@code Process_Claims}
 * w Camundzie 8. Gdy start procesu padnie, usuwa zapisany wcześniej rekord.
 *
 * @author Szymon Pawełczyk
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ClaimSubmissionService {

    /** ID procesu z pliku {@code bpmn/reklamacja.bpmn}. */
    public static final String PROCESS_ID = "Process_Claims";

    private static final int MAX_DESCRIPTION_LENGTH = 2000;

    private final CamundaClient camundaClient;
    private final ClaimRepository claimRepository;
    private final Clock clock;

    /**
     * Waliduje zgłoszenie, zapisuje reklamację w bazie i startuje instancję {@code Process_Claims}.
     * Przy błędzie po stronie Camundy cofa zapis.
     *
     * @param claimantLogin login zgłaszającego
     * @param request       dane reklamacji
     * @return klucz instancji procesu w Camundzie 8
     * @throws IllegalArgumentException gdy login lub dane reklamacji są błędne
     * @throws IllegalStateException    gdy nie uda się wystartować procesu w Camundzie
     */
    public long startClaimProcess(String claimantLogin, ClaimSubmissionRequest request) {
        if (claimantLogin == null || claimantLogin.isBlank()) {
            throw new IllegalArgumentException("Login zgłaszającego jest wymagany.");
        }
        if (request == null) {
            throw new IllegalArgumentException("Dane reklamacji są wymagane.");
        }
        if (request.packageId() == null || request.packageId() <= 0) {
            throw new IllegalArgumentException("Identyfikator paczki musi być liczbą dodatnią.");
        }

        String normalizedClaimant = claimantLogin.trim();
        String description = requireNonBlank(request.description(), "Opis reklamacji jest wymagany.");
        if (description.length() > MAX_DESCRIPTION_LENGTH) {
            throw new IllegalArgumentException("Opis reklamacji nie może przekraczać 2000 znaków.");
        }

        ClaimEntity claimEntity = ClaimEntity.builder()
                .packageId(request.packageId())
                .claimantLogin(normalizedClaimant)
                .description(description)
                .status(ClaimStatus.SUBMITTED)
                .createdAt(Instant.now(clock))
                .build();

        claimEntity = claimRepository.save(claimEntity);

        Map<String, Object> variables = new HashMap<>();
        variables.put("claimId", claimEntity.getId());
        variables.put("packageId", claimEntity.getPackageId());
        variables.put("claimantLogin", normalizedClaimant);
        variables.put("description", description);

        final long instanceKey;
        try {
            var processInstance = camundaClient.newCreateInstanceCommand()
                    .bpmnProcessId(PROCESS_ID)
                    .latestVersion()
                    .variables(variables)
                    .send()
                    .join();
            instanceKey = processInstance.getProcessInstanceKey();
        } catch (RuntimeException ex) {
            // Kompensacja dual-write: nie zostawiamy osieroconej reklamacji bez procesu BPMN
            claimRepository.deleteById(claimEntity.getId());
            throw new IllegalStateException("Nie udało się uruchomić procesu reklamacji w silniku Camunda 8.", ex);
        }

        claimRepository.updateProcessInstanceKey(claimEntity.getId(), instanceKey);
        log.info("Rozpoczęto proces reklamacji (ID reklamacji: {}, ID paczki: {}, ID instancji Camunda: {}).",
                claimEntity.getId(), claimEntity.getPackageId(), instanceKey);
        return instanceKey;
    }

    /**
     * Zwraca reklamacje podanego użytkownika.
     *
     * @param claimantLogin login użytkownika
     * @return lista reklamacji albo pusta lista dla pustego loginu
     */
    @Transactional(readOnly = true)
    public List<ClaimSummaryDto> getClaimsForUser(String claimantLogin) {
        if (claimantLogin == null || claimantLogin.isBlank()) {
            return Collections.emptyList();
        }
        return claimRepository.findByClaimantLoginOrderByIdDesc(claimantLogin.trim()).stream()
                .map(ClaimSummaryDto::from)
                .toList();
    }

    private static String requireNonBlank(String value, String message) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(message);
        }
        return value.trim();
    }
}
