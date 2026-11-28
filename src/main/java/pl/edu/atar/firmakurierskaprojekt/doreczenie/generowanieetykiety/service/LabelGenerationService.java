package pl.edu.atar.firmakurierskaprojekt.doreczenie.generowanieetykiety.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.jpa.PackageEntity;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.jpa.PackageRepository;

import java.security.SecureRandom;

/**
 * Realizuje logikę biznesową generowania unikalnej etykiety przewozowej dla paczki.
 *
 * @author Szymon Pawełczyk
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class LabelGenerationService {

    private static final SecureRandom RANDOM = new SecureRandom();

    private final PackageRepository packageRepository;

    /**
     * Generuje unikalny losowy kod cyfrowy etykiety przewozowej i zapisuje go przy paczce.
     *
     * @param packageId identyfikator paczki w bazie danych
     * @return wygenerowany 12-cyfrowy kod etykiety przewozowej
     * @throws IllegalArgumentException gdy paczka o podanym identyfikatorze nie istnieje
     */
    public String generateShippingLabel(Long packageId) {
        if (packageId == null) {
            throw new IllegalArgumentException("Brak identyfikatora paczki (packageId).");
        }

        PackageEntity packageEntity = packageRepository.findById(packageId)
                .orElseThrow(() -> new IllegalArgumentException("Nie znaleziono paczki o ID: " + packageId));

        String labelCode = generateUniqueLabelCode();
        packageEntity.setLabelCode(labelCode);
        packageRepository.save(packageEntity);

        log.info("Wygenerowano etykietę przewozową {} dla paczki ID: {}.", labelCode, packageId);
        return labelCode;
    }

    private String generateUniqueLabelCode() {
        String code;
        do {
            long number = 100_000_000_000L + RANDOM.nextLong(900_000_000_000L);
            code = String.valueOf(number);
        } while (packageRepository.existsByLabelCode(code));
        return code;
    }
}
