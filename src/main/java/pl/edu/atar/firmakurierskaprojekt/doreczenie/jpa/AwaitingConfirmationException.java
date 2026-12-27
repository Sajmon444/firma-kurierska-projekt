package pl.edu.atar.firmakurierskaprojekt.doreczenie.jpa;

/**
 * Wyjątek sygnalizujący, że krok fizyczny (np. umieszczenie paczki w punkcie lub odbiór przez kuriera)
 * oczekuje jeszcze na potwierdzenie przed upływem terminu.
 *
 * @author Szymon Pawełczyk
 */
public class AwaitingConfirmationException extends RuntimeException {

    /**
     * Tworzy wyjątek z podanym komunikatem.
     *
     * @param message opis oczekiwanego potwierdzenia
     */
    public AwaitingConfirmationException(String message) {
        super(message);
    }
}
