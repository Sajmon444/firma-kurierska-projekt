package pl.edu.atar.firmakurierskaprojekt.doreczenie.odbiorpaczki.service;

import java.time.Instant;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;

/**
 * Kontrakt obsługi odbioru paczki z punktu nadania przez kuriera.
 *
 * @author Szymon Pawełczyk
 */
public interface CourierPickupService {

    /**
     * Weryfikuje odbiór paczki z punktu nadania w wymaganym terminie.
     *
     * @param packageId identyfikator paczki
     * @return {@code true}, jeśli paczka została odebrana w terminie, lub {@code false}, gdy termin wygasł
     */
    boolean pickupPackage(Long packageId);

    /**
     * Wylicza graniczny moment odbioru paczki jako koniec następnego dnia kalendarzowego.
     *
     * @param placedAt moment umieszczenia paczki w punkcie nadania
     * @param zoneId   strefa czasowa używana do wyznaczenia końca dnia
     * @return graniczny znacznik czasu odbioru
     */
    static Instant calculatePickupDeadline(Instant placedAt, ZoneId zoneId) {
        return ZonedDateTime.ofInstant(placedAt, zoneId)
                .toLocalDate()
                .plusDays(1)
                .atTime(LocalTime.MAX)
                .atZone(zoneId)
                .toInstant();
    }
}
