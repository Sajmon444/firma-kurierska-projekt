package pl.edu.atar.firmakurierskaprojekt.reklamacja.zgloszeniereklamacji.dto;

import pl.edu.atar.firmakurierskaprojekt.reklamacja.jpa.ClaimEntity;

import java.time.Instant;

/**
 * Obiekt DTO prezentujący podsumowanie zgłoszenia reklamacyjnego zwracane przez REST API.
 *
 * @param id                 identyfikator reklamacji
 * @param packageId          identyfikator reklamowanej paczki
 * @param claimantLogin      login użytkownika składającego reklamację
 * @param description        opis zgłoszenia reklamacyjnego
 * @param claimCategory      kategoria przypisana podczas klasyfikacji (może być {@code null})
 * @param aiConfidence       współczynnik pewności klasyfikacji AI (może być {@code null})
 * @param processInstanceKey klucz instancji procesu {@code Process_Claims} w Camundzie 8
 * @param status             nazwa bieżącego statusu reklamacji
 * @param createdAt          znacznik czasu utworzenia zgłoszenia
 * @author Szymon Pawełczyk
 */
public record ClaimSummaryDto(
        Long id,
        Long packageId,
        String claimantLogin,
        String description,
        String claimCategory,
        Double aiConfidence,
        Long processInstanceKey,
        String status,
        Instant createdAt
) {

    /**
     * Mapuje encję {@link ClaimEntity} na obiekt podsumowania {@link ClaimSummaryDto}.
     *
     * @param claim encja reklamacji z bazy danych
     * @return obiekt DTO z danymi reklamacji
     */
    public static ClaimSummaryDto from(ClaimEntity claim) {
        return new ClaimSummaryDto(
                claim.getId(),
                claim.getPackageId(),
                claim.getClaimantLogin(),
                claim.getDescription(),
                claim.getClaimCategory(),
                claim.getAiConfidence(),
                claim.getProcessInstanceKey(),
                claim.getStatus() != null ? claim.getStatus().name() : null,
                claim.getCreatedAt()
        );
    }
}
