package pl.edu.atar.firmakurierskaprojekt.doreczenie.doreczaniedodomu.service;

/**
 * Przechowuje wynik próby doręczenia paczki pod adres domowy przez kuriera.
 *
 * @param obecny  {@code true}, jeśli odbiorca był obecny podczas próby doręczenia
 * @param ponowic {@code true}, jeśli należy ponowić próbę doręczenia po odczekaniu 24 godzin
 * @author Szymon Pawełczyk
 */
public record HomeDeliveryAttemptResult(boolean obecny, boolean ponowic) {
}
