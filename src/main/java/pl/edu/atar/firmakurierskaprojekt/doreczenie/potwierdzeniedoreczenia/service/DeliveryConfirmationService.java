package pl.edu.atar.firmakurierskaprojekt.doreczenie.potwierdzeniedoreczenia.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.jpa.PackageEntity;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.jpa.PackageRepository;

import java.time.Instant;

/**
 * Realizuje logikę biznesową wysłania potwierdzenia doręczenia paczki do nadawcy
 * oraz finalnego oznaczenia paczki jako {@code Odebrana}.
 *
 * @author Szymon Pawełczyk
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class DeliveryConfirmationService {

    private final PackageRepository packageRepository;

    /**
     * Wysyła potwierdzenie doręczenia do nadawcy, zapisuje ostateczny status paczki
     * jako {@code Odebrana} w bazie danych oraz uzupełnia czas doręczenia, jeśli nie został wcześniej ustawiony.
     *
     * @param packageId identyfikator paczki w bazie danych
     * @throws IllegalArgumentException gdy paczka o podanym identyfikatorze nie istnieje
     */
    public void sendDeliveryConfirmation(Long packageId) {
        if (packageId == null) {
            throw new IllegalArgumentException("Brak identyfikatora paczki (packageId).");
        }

        PackageEntity packageEntity = packageRepository.findById(packageId)
                .orElseThrow(() -> new IllegalArgumentException("Nie znaleziono paczki o ID: " + packageId));

        if (packageEntity.getDeliveredAt() == null) {
            packageEntity.setDeliveredAt(Instant.now());
        }
        packageEntity.setStatus("Odebrana");
        packageRepository.save(packageEntity);

        log.info("Wysłano potwierdzenie doręczenia paczki ID {} do nadawcy '{}' (etykieta: {}). Proces zakończony statusem 'Odebrana'.",
                packageId, packageEntity.getSenderLogin(), packageEntity.getLabelCode());
    }
}
