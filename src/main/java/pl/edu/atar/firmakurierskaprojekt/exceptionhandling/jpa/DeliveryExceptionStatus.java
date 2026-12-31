package pl.edu.atar.firmakurierskaprojekt.exceptionhandling.jpa;

/**
 * Cykl życia zgłoszenia nieudanego doręczenia (wyjątku) w procesie {@code Process_ExceptionHandling}.
 *
 * @author Szymon Pawełczek
 */
public enum DeliveryExceptionStatus {
    /** Zgłoszenie zarejestrowane i przekazane do uruchomienia procesu BPMN. */
    REPORTED,
    /** Ścieżka obsługi wyjątku wyznaczona przez silnik reguł biznesowych Drools. */
    EVALUATED,
    /** Przesyłka przekierowana do punktu PUDO lub automatu i oczekująca na odbiór z kodem PIN. */
    REDIRECTED,
    /** Zaplanowano ponowną próbę doręczenia przesyłki na kolejny dzień roboczy. */
    RETRY_SCHEDULED,
    /** Rozpoczęto procedurę zwrotu przesyłki ze zmianą odbiorcy na pierwotnego nadawcę. */
    RETURN_INITIATED,
    /** Wyjątek zakończony pomyślnie po odebraniu przesyłki z punktu PUDO w oknie czasowym. */
    RESOLVED,
    /** Przesyłka zwrócona do nadawcy i rozliczona dokumentem zwrotu. */
    RETURNED
}
