package pl.edu.atar.firmakurierskaprojekt.doreczenie.odbiorpaczki.service;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.jpa.PackageEntity;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.jpa.PackageRepository;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.jpa.PackageStatus;

import java.security.SecureRandom;
import java.time.Clock;
import java.time.Instant;
import java.util.function.IntUnaryOperator;

/**
 * Implementacja odbioru paczki z punktu nadania dla profilu deweloperskiego ({@code dev}).
 * Symuluje czas przyjazdu kuriera na podstawie losowego opóźnienia w godzinach.
 *
 * @author Szymon Pawełczyk
 */
@Slf4j
@Service
@Profile("dev")
public class DevCourierPickupService implements CourierPickupService {

    private static final int MAX_SIMULATED_HOURS = 60;
    private static final SecureRandom RANDOM = new SecureRandom();

    private final PackageRepository packageRepository;
    private final Clock clock;
    private final IntUnaryOperator randomBound;

    /**
     * Tworzy serwis z domyślnym generatorem liczb losowych.
     *
     * @param packageRepository repozytorium paczek
     * @param clock             zegar systemowy
     */
    @Autowired
    public DevCourierPickupService(PackageRepository packageRepository, Clock clock) {
        this(packageRepository, clock, RANDOM::nextInt);
    }

    DevCourierPickupService(PackageRepository packageRepository, Clock clock, IntUnaryOperator randomBound) {
        this.packageRepository = packageRepository;
        this.clock = clock;
        this.randomBound = randomBound;
    }

    @Override
    @Transactional
    public boolean pickupPackage(Long packageId) {
        PackageEntity packageEntity = packageRepository.getByIdOrThrow(packageId);

        if (packageEntity.getStatus() == PackageStatus.PICKED_UP) {
            return true;
        }
        if (packageEntity.getStatus() == PackageStatus.PICKUP_EXPIRED) {
            return false;
        }

        Instant placedAt = packageEntity.getPlacedAt() != null
                ? packageEntity.getPlacedAt()
                : (packageEntity.getCreatedAt() != null ? packageEntity.getCreatedAt() : Instant.now(clock));

        Instant deadline = CourierPickupService.calculatePickupDeadline(placedAt, clock.getZone());

        int simulatedHours = 1 + randomBound.applyAsInt(MAX_SIMULATED_HOURS);
        Instant simulatedPickupTime = placedAt.plusSeconds(simulatedHours * 3600L);

        if (!simulatedPickupTime.isAfter(deadline)) {
            packageEntity.setStatus(PackageStatus.PICKED_UP);
            packageRepository.save(packageEntity);
            log.info("Paczka ID {} odebrana przez kuriera w terminie ({} godz.).", packageId, simulatedHours);
            return true;
        }

        packageEntity.setStatus(PackageStatus.PICKUP_EXPIRED);
        packageRepository.save(packageEntity);
        log.warn("Kurier nie odebrał paczki ID {} do końca następnego dnia.", packageId);
        return false;
    }
}
