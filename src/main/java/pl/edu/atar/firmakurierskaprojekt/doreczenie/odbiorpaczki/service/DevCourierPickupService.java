package pl.edu.atar.firmakurierskaprojekt.doreczenie.odbiorpaczki.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.jpa.PackageEntity;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.jpa.PackageRepository;

import java.security.SecureRandom;
import java.time.Instant;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;

/**
 * Symuluje odbiór paczki z punktu przez kuriera i transport do sortowni w profilu deweloperskim ({@code dev}),
 * losując czas odbioru i sprawdzając limit do końca następnego dnia od momentu umieszczenia paczki.
 *
 * @author Szymon Pawełczyk
 */
@Slf4j
@Service
@Profile("dev")
@RequiredArgsConstructor
public class DevCourierPickupService implements CourierPickupService {

    private static final int MAX_SIMULATED_HOURS = 60;
    private static final SecureRandom RANDOM = new SecureRandom();

    private final PackageRepository packageRepository;

    /**
     * Losuje symulowany czas odbioru paczki przez kuriera (od 1 do 60 godzin od umieszczenia)
     * i zmienia jej status z {@code Nadana} na {@code Odebrana przez kuriera}, jeśli mieści się
     * w limicie do końca następnego dnia.
     *
     * @param packageId identyfikator paczki w bazie danych
     * @return {@code true}, jeśli kurier odebrał paczkę w terminie, w przeciwnym razie {@code false}
     * @throws IllegalArgumentException gdy paczka nie istnieje lub nie ma ustalonego czasu umieszczenia
     */
    @Override
    public boolean pickupPackage(Long packageId) {
        if (packageId == null) {
            throw new IllegalArgumentException("Brak identyfikatora paczki (packageId).");
        }

        PackageEntity packageEntity = packageRepository.findById(packageId)
                .orElseThrow(() -> new IllegalArgumentException("Nie znaleziono paczki o ID: " + packageId));

        Instant placedAt = packageEntity.getPlacedAt() != null
                ? packageEntity.getPlacedAt()
                : packageEntity.getCreatedAt();

        Instant deadline = ZonedDateTime.ofInstant(placedAt, ZoneId.systemDefault())
                .toLocalDate()
                .plusDays(1)
                .atTime(LocalTime.MAX)
                .atZone(ZoneId.systemDefault())
                .toInstant();

        int simulatedHours = 1 + RANDOM.nextInt(MAX_SIMULATED_HOURS);
        Instant simulatedPickupTime = placedAt.plusSeconds(simulatedHours * 3600L);

        log.info("Symulowany czas odbioru paczki ID {} przez kuriera: {} godz. od umieszczenia (limit: {}).",
                packageId, simulatedHours, deadline);

        if (!simulatedPickupTime.isAfter(deadline)) {
            packageEntity.setStatus("Odebrana przez kuriera");
            packageRepository.save(packageEntity);
            log.info("Paczka ID {} została odebrana przez kuriera w terminie. Status zmieniony na 'Odebrana przez kuriera'.",
                    packageId);
            return true;
        }

        packageEntity.setStatus("Nieodebrana w terminie");
        packageRepository.save(packageEntity);
        log.warn("Kurier nie odebrał paczki ID {} do końca następnego dnia. Status zmieniony na 'Nieodebrana w terminie'.",
                packageId);
        return false;
    }
}
