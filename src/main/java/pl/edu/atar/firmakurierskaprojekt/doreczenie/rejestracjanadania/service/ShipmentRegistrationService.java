package pl.edu.atar.firmakurierskaprojekt.doreczenie.rejestracjanadania.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.jpa.PackageEntity;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.jpa.PackageRepository;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.jpa.PackageStatus;

/**
 * @author Szymon Pawełczyk
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ShipmentRegistrationService {

    private final PackageRepository packageRepository;

    @Transactional
    public void registerShipment(Long packageId) {
        PackageEntity packageEntity = packageRepository.getByIdOrThrow(packageId);

        if (packageEntity.getStatus() == PackageStatus.CANCELLED) {
            throw new IllegalStateException("Nie można zarejestrować nadania anulowanej paczki ID: " + packageId);
        }
        if (packageEntity.getStatus() == PackageStatus.DISPATCHED) {
            return;
        }

        packageEntity.setStatus(PackageStatus.DISPATCHED);
        packageRepository.save(packageEntity);
        log.info("Zarejestrowano nadanie paczki ID: {}. Status zmieniony na 'Nadana'.", packageId);
    }
}
