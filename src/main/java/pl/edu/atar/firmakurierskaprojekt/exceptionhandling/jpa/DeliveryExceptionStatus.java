package pl.edu.atar.firmakurierskaprojekt.exceptionhandling.jpa;

/**
 * Statusy zgłoszenia wyjątku w procesie {@code Process_ExceptionHandling}.
 *
 * @author Szymon Pawełczek
 */
public enum DeliveryExceptionStatus {
    REPORTED,
    EVALUATED,
    REDIRECTED,
    RETRY_SCHEDULED,
    RETURN_INITIATED,
    RESOLVED,
    RETURNED
}
