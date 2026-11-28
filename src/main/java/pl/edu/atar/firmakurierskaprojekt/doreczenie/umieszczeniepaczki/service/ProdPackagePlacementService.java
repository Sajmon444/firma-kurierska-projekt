package pl.edu.atar.firmakurierskaprojekt.doreczenie.umieszczeniepaczki.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.jpa.PackageEntity;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.jpa.PackageRepository;

import java.time.Duration;
import java.time.Instant;
import java.util.Scanner;

/**
 * Realizuje ręczną weryfikację umieszczenia paczki w punkcie nadania w profilu produkcyjnym ({@code prod}),
 * odmierzając rzeczywisty czas i pytając operatora w terminalu o potwierdzenie.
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

    /**
     * Pyta w terminalu o umieszczenie paczki w punkcie (y/n) aż do potwierdzenia
     * lub przekroczenia rzeczywistego limitu 3 dni od momentu nadania zlecenia.
     *
     * @param packageId identyfikator paczki w bazie danych
     * @return {@code true}, jeśli potwierdzono umieszczenie w terminie 3 dni, w przeciwnym razie {@code false}
     * @throws IllegalArgumentException gdy paczka o podanym identyfikatorze nie istnieje
     */
    @Override
    public boolean confirmPackagePlaced(Long packageId) {
        if (packageId == null) {
            throw new IllegalArgumentException("Brak identyfikatora paczki (packageId).");
        }

        PackageEntity packageEntity = packageRepository.findById(packageId)
                .orElseThrow(() -> new IllegalArgumentException("Nie znaleziono paczki o ID: " + packageId));

        Scanner scanner = new Scanner(System.in);

        while (true) {
            Duration elapsed = Duration.between(packageEntity.getCreatedAt(), Instant.now());
            if (elapsed.compareTo(MAX_PLACEMENT_DURATION) > 0) {
                packageEntity.setStatus("Anulowana");
                packageRepository.save(packageEntity);
                log.warn("Przekroczono rzeczywisty limit 3 dni dla paczki ID {}. Przesyłka została anulowana.", packageId);
                return false;
            }

            System.out.printf("Czy paczka ID %d została już umieszczona w punkcie? (y/n): ", packageId);
            if (!scanner.hasNextLine()) {
                log.warn("Brak wejścia w terminalu dla paczki ID {}. Anulowanie oczekiwania.", packageId);
                return false;
            }

            String answer = scanner.nextLine().trim().toLowerCase();
            if ("y".equals(answer)) {
                Duration afterConfirmElapsed = Duration.between(packageEntity.getCreatedAt(), Instant.now());
                if (afterConfirmElapsed.compareTo(MAX_PLACEMENT_DURATION) > 0) {
                    packageEntity.setStatus("Anulowana");
                    packageRepository.save(packageEntity);
                    log.warn("Przekroczono rzeczywisty limit 3 dni dla paczki ID {}. Przesyłka została anulowana.", packageId);
                    return false;
                }

                packageEntity.setStatus("Umieszczona w punkcie");
                packageEntity.setPlacedAt(Instant.now());
                packageRepository.save(packageEntity);
                log.info("Potwierdzono umieszczenie paczki ID {} w punkcie. Status zmieniony na 'Umieszczona w punkcie'.",
                        packageId);
                return true;
            }

            if ("n".equals(answer)) {
                log.info("Paczka ID {} nie została jeszcze umieszczona. Oczekiwanie na ponowne potwierdzenie...", packageId);
            } else {
                System.out.println("Wpisz 'y' (tak) lub 'n' (nie).");
            }
        }
    }
}
