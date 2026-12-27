package pl.edu.atar.firmakurierskaprojekt.doreczenie.jpa;

/**
 * Sygnalizuje, że krok fizyczny (np. umieszczenie paczki w punkcie lub odbiór przez kuriera)
 * oczekuje jeszcze na potwierdzenie zewnętrzne przed upływem terminu SLA.
 *
 * @author Szymon Pawełczyk
 */
public class AwaitingConfirmationException extends RuntimeException {

    public AwaitingConfirmationException(String message) {
        super(message);
    }
}
