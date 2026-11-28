package pl.edu.atar.firmakurierskaprojekt.doreczenie.rejestracjanadania.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.jpa.PackageEntity;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.jpa.PackageRepository;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.umieszczeniepaczki.service.PackagePlacementService;

/**
 * Realizuje logikę biznesową rejestracji nadania paczki i zmiany jej statusu na {@code Nadana}.
 *
 * @author Szymon Pawełczyk
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ShipmentRegistrationService {

    private final PackagePlacementService packagePlacementService;
    private final PackageRepository packageRepository;

    /**
     * Weryfikuje umieszczenie paczki w punkcie nadania, a następnie rejestruje nadanie
     * i zmienia status paczki na {@code Nadana}.
     *
     * @param packageId identyfikator paczki w bazie danych
     * @return {@code true}, jeśli nadanie zostało zarejestrowane, lub {@code false}, jeśli przesyłka została anulowana
     * @throws IllegalArgumentException gdy paczka o podanym identyfikatorze nie istnieje
     */
    public boolean registerShipment(Long packageId) {
        if (!packagePlacementService.confirmPackagePlaced(packageId)) {
            return false;
        }

        PackageEntity packageEntity = packageRepository.findById(packageId)
                .orElseThrow(() -> new IllegalArgumentException("Nie znaleziono paczki o ID: " + packageId));

        packageEntity.setStatus("Nadana");
        packageRepository.save(packageEntity);
        log.info("Zarejestrowano nadanie paczki ID: {}. Status zmieniony na 'Nadana'.", packageId);
        return true;
    }
}
