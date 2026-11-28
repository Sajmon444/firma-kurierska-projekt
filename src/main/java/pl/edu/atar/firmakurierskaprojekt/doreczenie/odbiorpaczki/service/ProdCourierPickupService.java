package pl.edu.atar.firmakurierskaprojekt.doreczenie.odbiorpaczki.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.jpa.PackageEntity;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.jpa.PackageRepository;

import java.time.Instant;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.Scanner;

/**
 * Realizuje ręczną weryfikację odbioru paczki z punktu przez kuriera w profilu produkcyjnym ({@code prod}),
 * odmierzając rzeczywisty czas do końca następnego dnia i pytając w terminalu o potwierdzenie.
 *
 * @author Szymon Pawełczyk
 */
@Slf4j
@Service
@Profile("prod")
@RequiredArgsConstructor
public class ProdCourierPickupService implements CourierPickupService {

    private final PackageRepository packageRepository;

    /**
     * Pyta w terminalu o odbiór paczki przez kuriera (y/n) aż do potwierdzenia
     * lub przekroczenia rzeczywistego limitu do końca następnego dnia od umieszczenia paczki.
     *
     * @param packageId identyfikator paczki w bazie danych
     * @return {@code true}, jeśli potwierdzono odbiór w terminie, w przeciwnym razie {@code false}
     * @throws IllegalArgumentException gdy paczka o podanym identyfikatorze nie istnieje
     */
    @Override
    public boolean pickupPackage(Long packageId) {
        if (packageId == null) {
            throw new IllegalArgumentException("Brak identyfikatora paczki (packageId).");
        }

        PackageEntity packageEntity = packageRepository.findById(packageId)
                .orElseThrow(() -> new IllegalArgumentException("Nie znaleziono paczki o ID: " + packageId));

        Instant placedAt = packageEntity.getPlacedAt() != null
                ? packageEntity.getPlacedAt()
                : packageEntity.getCreatedAt();

        Instant deadline = ZonedDateTime.ofInstant(placedAt, ZoneId.systemDefault())
                .toLocalDate()
                .plusDays(1)
                .atTime(LocalTime.MAX)
                .atZone(ZoneId.systemDefault())
                .toInstant();

        Scanner scanner = new Scanner(System.in);

        while (true) {
            if (Instant.now().isAfter(deadline)) {
                packageEntity.setStatus("Nieodebrana w terminie");
                packageRepository.save(packageEntity);
                log.warn("Przekroczono termin odbioru paczki ID {} (koniec następnego dnia). Status: 'Nieodebrana w terminie'.",
                        packageId);
                return false;
            }

            System.out.printf("Czy paczka ID %d została już odebrana przez kuriera z punktu? (y/n): ", packageId);
            if (!scanner.hasNextLine()) {
                log.warn("Brak wejścia w terminalu dla paczki ID {}. Przerwano oczekiwanie na odbiór.", packageId);
                return false;
            }

            String answer = scanner.nextLine().trim().toLowerCase();
            if ("y".equals(answer)) {
                if (Instant.now().isAfter(deadline)) {
                    packageEntity.setStatus("Nieodebrana w terminie");
                    packageRepository.save(packageEntity);
                    log.warn("Przekroczono termin odbioru paczki ID {} (koniec następnego dnia). Status: 'Nieodebrana w terminie'.",
                            packageId);
                    return false;
                }

                packageEntity.setStatus("Odebrana przez kuriera");
                packageRepository.save(packageEntity);
                log.info("Potwierdzono odbiór paczki ID {} przez kuriera. Status zmieniony na 'Odebrana przez kuriera'.",
                        packageId);
                return true;
            }

            if ("n".equals(answer)) {
                log.info("Paczka ID {} nie została jeszcze odebrana przez kuriera. Oczekiwanie...", packageId);
            } else {
                System.out.println("Wpisz 'y' (tak) lub 'n' (nie).");
            }
        }
    }
}
