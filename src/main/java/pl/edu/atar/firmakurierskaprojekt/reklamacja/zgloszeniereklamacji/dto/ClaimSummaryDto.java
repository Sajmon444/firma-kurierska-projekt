package pl.edu.atar.firmakurierskaprojekt.reklamacja.zgloszeniereklamacji.dto;

import pl.edu.atar.firmakurierskaprojekt.reklamacja.jpa.ClaimEntity;

import java.time.Instant;

/**
 * Dane reklamacji zwracane przez API.
 *
 * @param id                 ID reklamacji
 * @param packageId          ID paczki
 * @param claimantLogin      login zgłaszającego
 * @param description        opis zgłoszenia
 * @param claimCategory      kategoria przypisana przez AI (może być {@code null})
 * @param aiConfidence       pewność klasyfikacji AI (może być {@code null})
 * @param processInstanceKey klucz instancji procesu w Camundzie 8
 * @param status             status reklamacji
 * @param createdAt          czas utworzenia zgłoszenia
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
     * Zamienia {@link ClaimEntity} na {@link ClaimSummaryDto}.
     *
     * @param claim encja reklamacji
     * @return gotowe DTO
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
