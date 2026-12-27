package pl.edu.atar.firmakurierskaprojekt.doreczenie.umieszczeniepaczki.service;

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
 * Implementacja umieszczenia paczki w punkcie nadania dla profilu deweloperskiego ({@code dev}).
 * Symuluje czas dostarczenia paczki przez nadawcę względem limitu 72 godzin.
 *
 * @author Szymon Pawełczyk
 */
@Slf4j
@Service
@Profile("dev")
public class DevPackagePlacementService implements PackagePlacementService {

    private static final int MAX_PLACEMENT_HOURS = 72;
    private static final int MAX_SIMULATED_HOURS = 96;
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
    public DevPackagePlacementService(PackageRepository packageRepository, Clock clock) {
        this(packageRepository, clock, RANDOM::nextInt);
    }

    DevPackagePlacementService(PackageRepository packageRepository, Clock clock, IntUnaryOperator randomBound) {
        this.packageRepository = packageRepository;
        this.clock = clock;
        this.randomBound = randomBound;
    }

    @Override
    @Transactional
    public boolean confirmPackagePlaced(Long packageId) {
        PackageEntity packageEntity = packageRepository.getByIdOrThrow(packageId);

        if (packageEntity.getPlacedAt() != null) {
            return true;
        }
        if (packageEntity.getStatus() == PackageStatus.CANCELLED) {
            return false;
        }

        Instant createdAt = packageEntity.getCreatedAt() != null
                ? packageEntity.getCreatedAt()
                : Instant.now(clock);

        int simulatedHours = 1 + randomBound.applyAsInt(MAX_SIMULATED_HOURS);
        log.info("Symulowany czas umieszczenia paczki ID {} w punkcie: {} godz. (limit: {} godz.).",
                packageId, simulatedHours, MAX_PLACEMENT_HOURS);

        if (simulatedHours <= MAX_PLACEMENT_HOURS) {
            packageEntity.setStatus(PackageStatus.PLACED_IN_POINT);
            packageEntity.setPlacedAt(createdAt.plusSeconds(simulatedHours * 3600L));
            packageRepository.save(packageEntity);
            return true;
        }

        packageEntity.setStatus(PackageStatus.CANCELLED);
        packageRepository.save(packageEntity);
        log.warn("Przekroczono limit 3 dni dla paczki ID {}. Przesyłka została anulowana.", packageId);
        return false;
    }
}
