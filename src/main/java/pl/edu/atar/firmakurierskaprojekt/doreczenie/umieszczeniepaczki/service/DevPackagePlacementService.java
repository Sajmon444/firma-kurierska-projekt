package pl.edu.atar.firmakurierskaprojekt.doreczenie.umieszczeniepaczki.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.jpa.PackageEntity;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.jpa.PackageRepository;

import java.security.SecureRandom;
import java.time.Instant;

/**
 * Symuluje proces umieszczenia paczki w punkcie nadania w profilu deweloperskim ({@code dev}),
 * losując czas wykonania zadania przez użytkownika i weryfikując limit 3 dni (72 godzin).
 *
 * @author Szymon Pawełczyk
 */
@Slf4j
@Service
@Profile("dev")
@RequiredArgsConstructor
public class DevPackagePlacementService implements PackagePlacementService {

    private static final int MAX_PLACEMENT_HOURS = 72;
    private static final int MAX_SIMULATED_HOURS = 96;
    private static final SecureRandom RANDOM = new SecureRandom();

    private final PackageRepository packageRepository;

    /**
     * Losuje symulowany czas umieszczenia paczki w punkcie (od 1 do 96 godzin) i aktualizuje
     * status paczki na {@code Nadana} lub {@code Anulowana} po przekroczeniu 72 godzin.
     *
     * @param packageId identyfikator paczki w bazie danych
     * @return {@code true}, jeśli paczka została umieszczona w limicie 72 godzin, w przeciwnym razie {@code false}
     * @throws IllegalArgumentException gdy paczka o podanym identyfikatorze nie istnieje
     */
    @Override
    public boolean confirmPackagePlaced(Long packageId) {
        if (packageId == null) {
            throw new IllegalArgumentException("Brak identyfikatora paczki (packageId).");
        }

        PackageEntity packageEntity = packageRepository.findById(packageId)
                .orElseThrow(() -> new IllegalArgumentException("Nie znaleziono paczki o ID: " + packageId));

        int simulatedHours = 1 + RANDOM.nextInt(MAX_SIMULATED_HOURS);
        log.info("Symulowany czas umieszczenia paczki ID {} w punkcie: {} godz. (limit: {} godz.).",
                packageId, simulatedHours, MAX_PLACEMENT_HOURS);

        if (simulatedHours <= MAX_PLACEMENT_HOURS) {
            packageEntity.setStatus("Umieszczona w punkcie");
            packageEntity.setPlacedAt(packageEntity.getCreatedAt().plusSeconds(simulatedHours * 3600L));
            packageRepository.save(packageEntity);
            log.info("Paczka ID {} została umieszczona w punkcie w terminie. Status zmieniony na 'Umieszczona w punkcie'.",
                    packageId);
            return true;
        }

        packageEntity.setStatus("Anulowana");
        packageRepository.save(packageEntity);
        log.warn("Przekroczono limit 3 dni dla paczki ID {}. Przesyłka została anulowana.", packageId);
        return false;
    }
}
