package pl.edu.atar.firmakurierskaprojekt.doreczenie.skanowanietrasy.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.jpa.PackageEntity;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.jpa.PackageRepository;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.odbiorpaczki.service.CourierPickupService;

import java.security.SecureRandom;
import java.util.Optional;

/**
 * Symuluje skanowanie paczki i wyznaczanie optymalnej trasy w profilu deweloperskim ({@code dev}).
 *
 * @author Szymon Pawełczyk
 */
@Slf4j
@Service
@Profile("dev")
@RequiredArgsConstructor
public class DevRouteScanningService implements RouteScanningService {

    private static final SecureRandom RANDOM = new SecureRandom();

    private final CourierPickupService courierPickupService;
    private final PackageRepository packageRepository;

    /**
     * Weryfikuje odbiór paczki przez kuriera, a następnie symuluje wyznaczenie optymalnej trasy
     * na podstawie miejscowości docelowej i zapisuje ją przy paczce.
     *
     * @param packageId identyfikator paczki w bazie danych
     * @return obiekt {@link Optional} z wyznaczoną trasą lub pusty, jeśli paczka nie została odebrana w terminie
     * @throws IllegalArgumentException gdy paczka o podanym identyfikatorze nie istnieje
     */
    @Override
    public Optional<String> scanAndAssignRoute(Long packageId) {
        if (!courierPickupService.pickupPackage(packageId)) {
            return Optional.empty();
        }

        PackageEntity packageEntity = packageRepository.findById(packageId)
                .orElseThrow(() -> new IllegalArgumentException("Nie znaleziono paczki o ID: " + packageId));

        String destinationCity = "LOCKER".equalsIgnoreCase(packageEntity.getDeliveryType())
                ? packageEntity.getLockerCity()
                : packageEntity.getCity();

        String cityPrefix = buildCityPrefix(destinationCity);
        String assignedRoute = String.format("TRASA-%s-%02d", cityPrefix, 1 + RANDOM.nextInt(20));

        packageEntity.setRoute(assignedRoute);
        packageEntity.setStatus("W sortowni");
        packageRepository.save(packageEntity);

        log.info("Symulacja wyznaczenia optymalnej trasy dla paczki ID {}: {}. Status: 'W sortowni'.",
                packageId, assignedRoute);
        return Optional.of(assignedRoute);
    }

    private String buildCityPrefix(String city) {
        if (city == null || city.isBlank()) {
            return "GEN";
        }
        String cleaned = city.trim().replaceAll("[^A-Za-z]", "").toUpperCase();
        if (cleaned.length() >= 3) {
            return cleaned.substring(0, 3);
        }
        return cleaned.isEmpty() ? "GEN" : cleaned;
    }
}
