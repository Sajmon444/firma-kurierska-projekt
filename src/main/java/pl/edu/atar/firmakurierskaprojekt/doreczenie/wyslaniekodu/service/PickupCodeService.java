package pl.edu.atar.firmakurierskaprojekt.doreczenie.wyslaniekodu.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.dostarczeniedoskrytki.service.LockerDeliveryService;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.jpa.PackageEntity;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.jpa.PackageRepository;

import java.security.SecureRandom;

/**
 * Realizuje logikę biznesową generowania i wysyłania kodu odbioru paczki do odbiorcy.
 *
 * @author Szymon Pawełczyk
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class PickupCodeService {

    private static final SecureRandom RANDOM = new SecureRandom();

    private final LockerDeliveryService lockerDeliveryService;
    private final PackageRepository packageRepository;

    /**
     * Rejestruje wcześniejsze dostarczenie paczki do skrytki, generuje unikalny 6-cyfrowy
     * kod odbioru, zapisuje go przy paczce oraz zmienia jej status na {@code Gotowa do odbioru}.
     *
     * @param packageId identyfikator paczki w bazie danych
     * @return wygenerowany 6-cyfrowy kod odbioru paczki
     * @throws IllegalArgumentException gdy paczka o podanym identyfikatorze nie istnieje
     */
    public String sendPickupCode(Long packageId) {
        lockerDeliveryService.deliverToLocker(packageId);

        PackageEntity packageEntity = packageRepository.findById(packageId)
                .orElseThrow(() -> new IllegalArgumentException("Nie znaleziono paczki o ID: " + packageId));

        String pickupCode = generateUniquePickupCode();
        packageEntity.setPickupCode(pickupCode);
        packageEntity.setStatus("Gotowa do odbioru");
        packageRepository.save(packageEntity);

        log.info("Wysłano kod odbioru {} dla paczki ID {} (odbiorca: {}, tel.: {}). Status: 'Gotowa do odbioru'.",
                pickupCode, packageId, packageEntity.getRecipientName(), packageEntity.getRecipientPhone());

        return pickupCode;
    }

    private String generateUniquePickupCode() {
        String code;
        do {
            int number = 100_000 + RANDOM.nextInt(900_000);
            code = String.valueOf(number);
        } while (packageRepository.existsByPickupCode(code));
        return code;
    }
}
