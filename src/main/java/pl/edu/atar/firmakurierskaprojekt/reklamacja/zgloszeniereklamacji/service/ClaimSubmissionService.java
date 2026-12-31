package pl.edu.atar.firmakurierskaprojekt.reklamacja.zgloszeniereklamacji.service;

import io.camunda.client.CamundaClient;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.jpa.PackageEntity;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.jpa.PackageRepository;
import pl.edu.atar.firmakurierskaprojekt.reklamacja.jpa.ClaimEntity;
import pl.edu.atar.firmakurierskaprojekt.reklamacja.jpa.ClaimRepository;
import pl.edu.atar.firmakurierskaprojekt.reklamacja.jpa.ClaimStatus;
import pl.edu.atar.firmakurierskaprojekt.reklamacja.zgloszeniereklamacji.dto.ClaimSubmissionRequest;
import pl.edu.atar.firmakurierskaprojekt.reklamacja.zgloszeniereklamacji.dto.ClaimSummaryDto;
import pl.edu.atar.firmakurierskaprojekt.userregistration.jpa.UserRepository;

import java.time.Clock;
import java.time.Instant;
import java.util.Collections;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Waliduje zgłoszenia reklamacyjne (w tym istnienie przesyłki, uprawnienia zgłaszającego oraz brak
 * aktywnego duplikatu), zapisuje reklamację w bazie danych i uruchamia proces {@code Process_Claims}
 * w silniku Camunda 8 z kompensacją zapisu w przypadku awarii startu procesu.
 *
 * @author Szymon Pawełczyk
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ClaimSubmissionService {

    /** Identyfikator definicji procesu BPMN w pliku {@code bpmn/reklamacja.bpmn}. */
    public static final String PROCESS_ID = "Process_Claims";

    private static final int MAX_DESCRIPTION_LENGTH = 2000;
    private static final Set<ClaimStatus> BLOCKING_CLAIM_STATUSES = EnumSet.of(
            ClaimStatus.SUBMITTED,
            ClaimStatus.UNDER_REVIEW,
            ClaimStatus.APPROVED
    );

    private final CamundaClient camundaClient;
    private final ClaimRepository claimRepository;
    private final PackageRepository packageRepository;
    private final UserRepository userRepository;
    private final Clock clock;

    /**
     * Weryfikuje dane wejściowe oraz uprawnienia użytkownika do reklamowanej paczki, zapisuje
     * encję {@link ClaimEntity} i uruchamia instancję procesu {@code Process_Claims}.
     * W przypadku niepowodzenia uruchomienia procesu usuwa utworzony rekord z bazy danych.
     *
     * @param claimantLogin login użytkownika składającego reklamację (nadawcy lub odbiorcy paczki)
     * @param request       dane zgłoszenia reklamacyjnego
     * @return klucz uruchomionej instancji procesu w Camundzie 8
     * @throws IllegalArgumentException gdy dane wejściowe są niepoprawne, paczka nie istnieje
     *                                  lub użytkownik nie jest jej nadawcą ani odbiorcą
     * @throws IllegalStateException    gdy dla paczki istnieje już aktywna lub uznana reklamacja
     *                                  albo uruchomienie procesu w Camundzie zakończy się błędem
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

        PackageEntity pkg = packageRepository.getByIdOrThrow(request.packageId());
        if (!isAuthorizedForPackage(pkg, normalizedClaimant)) {
            throw new IllegalArgumentException("Brak uprawnień do złożenia reklamacji dla tej przesyłki.");
        }
        if (claimRepository.existsByPackageIdAndStatusIn(pkg.getId(), BLOCKING_CLAIM_STATUSES)) {
            throw new IllegalStateException("Dla tej przesyłki istnieje już aktywna lub uznana reklamacja.");
        }

        ClaimEntity claimEntity = ClaimEntity.builder()
                .packageId(pkg.getId())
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
     * Zwraca listę reklamacji złożonych przez wskazanego użytkownika, posortowaną malejąco po ID.
     *
     * @param claimantLogin login użytkownika
     * @return lista podsumowań reklamacji lub pusta lista dla pustego loginu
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

    private boolean isAuthorizedForPackage(PackageEntity pkg, String login) {
        if (login.equals(pkg.getSenderLogin())) {
            return true;
        }
        if (pkg.getRecipientPhone() == null || pkg.getRecipientPhone().isBlank()) {
            return false;
        }
        return userRepository.findByLogin(login)
                .map(user -> pkg.getRecipientPhone().equals(user.getPhone()))
                .orElse(false);
    }

    private static String requireNonBlank(String value, String message) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(message);
        }
        return value.trim();
    }
}
