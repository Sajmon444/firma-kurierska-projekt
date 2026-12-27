package pl.edu.atar.firmakurierskaprojekt.exceptionhandling.rozpoczecieobslugi.dto;

import pl.edu.atar.firmakurierskaprojekt.exceptionhandling.jpa.DeliveryExceptionEntity;

import java.time.Instant;

/**
 * Dane zgłoszenia wyjątku zwracane przez API.
 *
 * @param id                 ID zgłoszenia wyjątku
 * @param packageId          ID paczki
 * @param reportedByLogin    login osoby zgłaszającej wyjątek
 * @param reasonCode         kod przyczyny niepowodzenia (może być {@code null})
 * @param processInstanceKey klucz instancji procesu w Camundzie 8
 * @param status             status zgłoszenia
 * @param createdAt          czas utworzenia zgłoszenia
 * @author Szymon Pawełczek
 */
public record ExceptionHandlingSummaryDto(
        Long id,
        Long packageId,
        String reportedByLogin,
        String reasonCode,
        Long processInstanceKey,
        String status,
        Instant createdAt
) {

    /**
     * Zamienia {@link DeliveryExceptionEntity} na {@link ExceptionHandlingSummaryDto}.
     *
     * @param entity encja zgłoszenia wyjątku
     * @return gotowe DTO
     */
    public static ExceptionHandlingSummaryDto from(DeliveryExceptionEntity entity) {
        return new ExceptionHandlingSummaryDto(
                entity.getId(),
                entity.getPackageId(),
                entity.getReportedByLogin(),
                entity.getReasonCode(),
                entity.getProcessInstanceKey(),
                entity.getStatus() != null ? entity.getStatus().name() : null,
                entity.getCreatedAt()
        );
    }
}
