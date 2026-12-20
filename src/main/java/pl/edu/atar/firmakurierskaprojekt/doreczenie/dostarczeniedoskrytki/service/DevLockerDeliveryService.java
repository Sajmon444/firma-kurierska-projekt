package pl.edu.atar.firmakurierskaprojekt.doreczenie.dostarczeniedoskrytki.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.jpa.CourierRepository;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.jpa.PackageEntity;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.jpa.PackageRepository;

import java.time.Instant;

/**
 * Symuluje dostarczenie paczki do skrytki automatu paczkowego w profilu deweloperskim ({@code dev}),
 * rejestrując kuriera dostarczającego oraz aktualizując stan obciążenia jego pojazdu.
 *
 * @author Szymon Pawełczyk
 */
@Slf4j
@Service
@Profile("dev")
@RequiredArgsConstructor
public class DevLockerDeliveryService implements LockerDeliveryService {

    private final PackageRepository packageRepository;
    private final CourierRepository courierRepository;

    /**
     * Oznacza paczkę jako dostarczoną do skrytki, zapisuje kuriera realizującego dostawę,
     * ustawia czas doręczenia oraz zmniejsza liczbę paczek w samochodzie kuriera o jeden.
     *
     * @param packageId identyfikator paczki w bazie danych
     * @throws IllegalArgumentException gdy paczka o podanym identyfikatorze nie istnieje
     */
    @Override
    public void deliverToLocker(Long packageId) {
        if (packageId == null) {
            throw new IllegalArgumentException("Brak identyfikatora paczki (packageId).");
        }

        PackageEntity packageEntity = packageRepository.findById(packageId)
                .orElseThrow(() -> new IllegalArgumentException("Nie znaleziono paczki o ID: " + packageId));

        String courierName = packageEntity.getAssignedCourier();
        packageEntity.setDeliveredByCourier(courierName);
        packageEntity.setDeliveredAt(Instant.now());
        packageEntity.setStatus("Dostarczona do skrytki");
        packageRepository.save(packageEntity);

        if (courierName != null && !courierName.isBlank()) {
            courierRepository.findByName(courierName).ifPresent(courier -> {
                courier.setCurrentLoad(Math.max(0, courier.getCurrentLoad() - 1));
                courierRepository.save(courier);
                log.info("Kurier '{}' dostarczył paczkę ID {} do skrytki '{}'. Aktualne obciążenie kuriera: {}/{}.",
                        courierName, packageId, packageEntity.getLockerCode(),
                        courier.getCurrentLoad(), courier.getMaxCapacity());
            });
        } else {
            log.info("Dostarczono paczkę ID {} do skrytki '{}'. Status: 'Dostarczona do skrytki'.",
                    packageId, packageEntity.getLockerCode());
        }
    }
}
