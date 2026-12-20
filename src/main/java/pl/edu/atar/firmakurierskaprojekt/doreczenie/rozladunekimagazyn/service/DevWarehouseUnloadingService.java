package pl.edu.atar.firmakurierskaprojekt.doreczenie.rozladunekimagazyn.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.jpa.PackageEntity;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.jpa.PackageRepository;

import java.security.SecureRandom;

/**
 * Symuluje rozładunek paczki i rejestrację jej na stanie magazynowym w docelowym oddziale
 * w profilu deweloperskim ({@code dev}).
 *
 * @author Szymon Pawełczyk
 */
@Slf4j
@Service
@Profile("dev")
@RequiredArgsConstructor
public class DevWarehouseUnloadingService implements WarehouseUnloadingService {

    private static final SecureRandom RANDOM = new SecureRandom();

    private final PackageRepository packageRepository;

    /**
     * Symuluje przybycie transportu do oddziału docelowego, rozładowuje paczkę
     * i zmienia jej status na {@code Zarejestrowana w magazynie}.
     *
     * @param packageId identyfikator paczki w bazie danych
     * @throws IllegalArgumentException gdy paczka o podanym identyfikatorze nie istnieje
     */
    @Override
    public void unloadAndRegisterInWarehouse(Long packageId) {
        if (packageId == null) {
            throw new IllegalArgumentException("Brak identyfikatora paczki (packageId).");
        }

        PackageEntity packageEntity = packageRepository.findById(packageId)
                .orElseThrow(() -> new IllegalArgumentException("Nie znaleziono paczki o ID: " + packageId));

        int simulatedMinutes = 10 + RANDOM.nextInt(51);
        String branch = packageEntity.getRegion() != null && !packageEntity.getRegion().isBlank()
                ? packageEntity.getRegion()
                : "Centralny";

        packageEntity.setStatus("Zarejestrowana w magazynie");
        packageRepository.save(packageEntity);

        log.info("Symulacja przyjęcia paczki ID {} w magazynie oddziału '{}' (czas rozładunku: {} min). Status: 'Zarejestrowana w magazynie'.",
                packageId, branch, simulatedMinutes);
    }
}
