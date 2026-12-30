package pl.edu.atar.firmakurierskaprojekt.doreczenie.odbiorpaczki.service;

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
import java.time.Instant;

/**
 * Nieblokująca weryfikacja odbioru paczki z punktu przez kuriera w profilu produkcyjnym (prod).
 *
 * @author Szymon Pawełczyk
 */
@Slf4j
@Service
@Profile("prod")
@RequiredArgsConstructor
public class ProdCourierPickupService implements CourierPickupService {

    private final PackageRepository packageRepository;
    private final Clock clock;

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

        Instant now = Instant.now(clock);
        Instant placedAt = packageEntity.getPlacedAt() != null
                ? packageEntity.getPlacedAt()
                : (packageEntity.getCreatedAt() != null ? packageEntity.getCreatedAt() : now);

        Instant deadline = CourierPickupService.calculatePickupDeadline(placedAt, clock.getZone());

        if (now.isAfter(deadline)) {
            packageEntity.setStatus(PackageStatus.PICKUP_EXPIRED);
            packageRepository.save(packageEntity);
            log.warn("Przekroczono termin odbioru paczki ID {} (koniec następnego dnia).", packageId);
            return false;
        }

        throw new AwaitingConfirmationException(
                "Paczka ID " + packageId + " oczekuje na potwierdzenie odbioru z punktu przez kuriera."
        );
    }
}
