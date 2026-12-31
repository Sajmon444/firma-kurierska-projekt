package pl.edu.atar.firmakurierskaprojekt.exceptionhandling.rozpoczecieobslugi.dto;

import pl.edu.atar.firmakurierskaprojekt.exceptionhandling.jpa.DeliveryExceptionEntity;

import java.time.Instant;

/**
 * Obiekt DTO prezentujący podsumowanie zgłoszenia wyjątku doręczenia zwracane przez REST API.
 *
 * @param id                 identyfikator zgłoszenia wyjątku
 * @param packageId          identyfikator przesyłki
 * @param reportedByLogin    login użytkownika lub konta systemowego zgłaszającego wyjątek
 * @param reasonCode         kod przyczyny niepowodzenia (może być {@code null})
 * @param processInstanceKey klucz instancji procesu {@code Process_ExceptionHandling} w Camundzie 8
 * @param status             nazwa bieżącego statusu obsługi wyjątku
 * @param createdAt          znacznik czasu utworzenia zgłoszenia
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
     * Mapuje encję {@link DeliveryExceptionEntity} na obiekt podsumowania {@link ExceptionHandlingSummaryDto}.
     *
     * @param entity encja zgłoszenia wyjątku z bazy danych
     * @return obiekt DTO z danymi zgłoszenia wyjątku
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
