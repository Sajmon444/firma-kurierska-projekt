package pl.edu.atar.firmakurierskaprojekt.doreczenie.umieszczeniepaczki.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.jpa.AwaitingConfirmationException;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.jpa.PackageEntity;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.jpa.PackageRepository;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.jpa.PackageStatus;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;

/**
 * Nieblokująca weryfikacja umieszczenia paczki w punkcie nadania w profilu produkcyjnym (prod).
 *
 * @author Szymon Pawełczyk
 */
@Slf4j
@Service
@Profile("prod")
@RequiredArgsConstructor
public class ProdPackagePlacementService implements PackagePlacementService {

    private static final Duration MAX_PLACEMENT_DURATION = Duration.ofDays(3);

    private final PackageRepository packageRepository;
    private final Clock clock;

    @Override
    @Transactional
    public boolean confirmPackagePlaced(Long packageId) {
        PackageEntity packageEntity = packageRepository.getByIdOrThrow(packageId);

        if (packageEntity.getStatus() == PackageStatus.CANCELLED) {
            return false;
        }

        Instant now = Instant.now(clock);
        Instant createdAt = packageEntity.getCreatedAt() != null ? packageEntity.getCreatedAt() : now;

        if (packageEntity.getPlacedAt() != null) {
            if (Duration.between(createdAt, packageEntity.getPlacedAt()).compareTo(MAX_PLACEMENT_DURATION) <= 0) {
                if (packageEntity.getStatus() == PackageStatus.PAID || packageEntity.getStatus() == PackageStatus.REGISTERED) {
                    packageEntity.setStatus(PackageStatus.PLACED_IN_POINT);
                    packageRepository.save(packageEntity);
                }
                return true;
            }
            packageEntity.setStatus(PackageStatus.CANCELLED);
            packageRepository.save(packageEntity);
            return false;
        }

        if (Duration.between(createdAt, now).compareTo(MAX_PLACEMENT_DURATION) > 0) {
            packageEntity.setStatus(PackageStatus.CANCELLED);
            packageRepository.save(packageEntity);
            log.warn("Przekroczono rzeczywisty limit 3 dni dla paczki ID {}. Przesyłka została anulowana.", packageId);
            return false;
        }

        throw new AwaitingConfirmationException(
                "Paczka ID " + packageId + " oczekuje na potwierdzenie umieszczenia w punkcie."
        );
    }
}
