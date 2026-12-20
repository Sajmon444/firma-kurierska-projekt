package pl.edu.atar.firmakurierskaprojekt.doreczenie.zaladunekpaczki.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.jpa.PackageEntity;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.jpa.PackageRepository;

/**
 * Symuluje załadunek paczki do samochodu kurierskiego w profilu deweloperskim ({@code dev}).
 *
 * @author Szymon Pawełczyk
 */
@Slf4j
@Service
@Profile("dev")
@RequiredArgsConstructor
public class DevPackageLoadingService implements PackageLoadingService {

    private final PackageRepository packageRepository;

    /**
     * Symuluje załadunek paczki do samochodu przypisanego kuriera i zmienia jej status
     * na {@code Załadowana do samochodu}.
     *
     * @param packageId identyfikator paczki w bazie danych
     * @throws IllegalArgumentException gdy paczka o podanym identyfikatorze nie istnieje
     */
    @Override
    public void loadPackageIntoVehicle(Long packageId) {
        if (packageId == null) {
            throw new IllegalArgumentException("Brak identyfikatora paczki (packageId).");
        }

        PackageEntity packageEntity = packageRepository.findById(packageId)
                .orElseThrow(() -> new IllegalArgumentException("Nie znaleziono paczki o ID: " + packageId));

        packageEntity.setStatus("Załadowana do samochodu");
        packageRepository.save(packageEntity);

        log.info("Załadowano paczkę ID {} do samochodu kuriera '{}' (kolejność: {}). Status: 'Załadowana do samochodu'.",
                packageId,
                packageEntity.getAssignedCourier(),
                packageEntity.getDeliveryOrder());
    }
}
