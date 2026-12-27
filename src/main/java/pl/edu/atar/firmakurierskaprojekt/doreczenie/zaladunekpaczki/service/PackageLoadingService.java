package pl.edu.atar.firmakurierskaprojekt.doreczenie.zaladunekpaczki.service;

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
public class PackageLoadingService {

    private final PackageRepository packageRepository;

    @Transactional
    public void loadPackageIntoVehicle(Long packageId) {
        PackageEntity packageEntity = packageRepository.getByIdOrThrow(packageId);

        if (packageEntity.getStatus() == PackageStatus.LOADED_IN_VEHICLE) {
            return;
        }

        packageEntity.setStatus(PackageStatus.LOADED_IN_VEHICLE);
        packageRepository.save(packageEntity);
        log.info("Załadowano paczkę ID {} do samochodu kuriera '{}' (kolejność: {}).",
                packageId, packageEntity.getAssignedCourier(), packageEntity.getDeliveryOrder());
    }
}
