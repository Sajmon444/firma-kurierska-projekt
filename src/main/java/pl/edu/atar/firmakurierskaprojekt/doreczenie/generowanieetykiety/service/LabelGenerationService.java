package pl.edu.atar.firmakurierskaprojekt.doreczenie.generowanieetykiety.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.jpa.PackageEntity;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.jpa.PackageRepository;

import java.security.SecureRandom;

/**
 * Generuje i zapisuje unikalny 12-cyfrowy kod etykiety przewozowej dla paczki.
 *
 * @author Szymon Pawełczyk
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class LabelGenerationService {

    private static final int MAX_COLLISION_RETRIES = 5;
    private static final SecureRandom RANDOM = new SecureRandom();

    private final PackageRepository packageRepository;

    /**
     * Przypisuje paczce unikalny kod etykiety lub zwraca istniejący, jeśli został już wygenerowany.
     *
     * @param packageId identyfikator paczki
     * @return kod etykiety przewozowej
     * @throws IllegalStateException gdy po maksymalnej liczbie prób nie uda się wylosować unikalnego kodu
     */
    @Transactional
    public String generateShippingLabel(Long packageId) {
        PackageEntity packageEntity = packageRepository.getByIdOrThrow(packageId);

        if (packageEntity.getLabelCode() != null && !packageEntity.getLabelCode().isBlank()) {
            return packageEntity.getLabelCode();
        }

        for (int attempt = 1; attempt <= MAX_COLLISION_RETRIES; attempt++) {
            String labelCode = generateCandidateLabelCode();
            if (packageRepository.existsByLabelCode(labelCode)) {
                continue;
            }
            try {
                packageEntity.setLabelCode(labelCode);
                packageRepository.saveAndFlush(packageEntity);
                log.info("Wygenerowano etykietę przewozową {} dla paczki ID: {}.", labelCode, packageId);
                return labelCode;
            } catch (DataIntegrityViolationException ex) {
                if (attempt == MAX_COLLISION_RETRIES) {
                    throw new IllegalStateException("Nie udało się wygenerować unikalnej etykiety dla paczki ID: " + packageId, ex);
                }
            }
        }
        throw new IllegalStateException("Nie udało się wygenerować unikalnej etykiety dla paczki ID: " + packageId);
    }

    private String generateCandidateLabelCode() {
        long number = 100_000_000_000L + RANDOM.nextLong(900_000_000_000L);
        return String.valueOf(number);
    }
}
