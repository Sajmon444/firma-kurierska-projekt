package pl.edu.atar.firmakurierskaprojekt.doreczenie.rozladunekimagazyn.service;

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
public class WarehouseUnloadingService {

    private final PackageRepository packageRepository;

    @Transactional
    public void unloadAndRegisterInWarehouse(Long packageId) {
        PackageEntity packageEntity = packageRepository.getByIdOrThrow(packageId);

        if (packageEntity.getStatus() == PackageStatus.IN_WAREHOUSE) {
            return;
        }

        String branch = packageEntity.getRegion() != null && !packageEntity.getRegion().isBlank()
                ? packageEntity.getRegion()
                : "Centralny";

        packageEntity.setStatus(PackageStatus.IN_WAREHOUSE);
        packageRepository.save(packageEntity);
        log.info("Przyjęto paczkę ID {} w magazynie oddziału '{}'.", packageId, branch);
    }
}
