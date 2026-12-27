package pl.edu.atar.firmakurierskaprojekt.doreczenie.odbiorpaczki.service;

import java.time.Instant;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;

/**
 * @author Szymon Pawełczyk
 */
public interface CourierPickupService {

    boolean pickupPackage(Long packageId);

    static Instant calculatePickupDeadline(Instant placedAt, ZoneId zoneId) {
        return ZonedDateTime.ofInstant(placedAt, zoneId)
                .toLocalDate()
                .plusDays(1)
                .atTime(LocalTime.MAX)
                .atZone(zoneId)
                .toInstant();
    }
}
