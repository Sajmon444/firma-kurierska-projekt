package pl.edu.atar.firmakurierskaprojekt.doreczenie.zmianastatusuwydana.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.jpa.PackageEntity;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.jpa.PackageRepository;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.jpa.PackageStatus;

/**
 * Oznacza paczkę jako wydaną do doręczenia i zwraca wariant dalszego przebiegu procesu BPMN.
 *
 * @author Szymon Pawełczyk
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ReleaseStatusService {

    private final PackageRepository packageRepository;

    /**
     * Ustawia status {@link PackageStatus#OUT_FOR_DELIVERY} i zwraca wariant doręczenia dla procesu BPMN.
     *
     * @param packageId identyfikator paczki
     * @return wariant BPMN ({@code DOM} lub {@code SKRYTKA})
     */
    @Transactional
    public String markAsOutForDelivery(Long packageId) {
        PackageEntity packageEntity = packageRepository.getByIdOrThrow(packageId);

        if (packageEntity.getStatus() != PackageStatus.OUT_FOR_DELIVERY) {
            packageEntity.setStatus(PackageStatus.OUT_FOR_DELIVERY);
            packageRepository.save(packageEntity);
        }

        String wariant = packageEntity.getDeliveryType().getBpmnVariant();
        log.info("Zmieniono status paczki ID {} na 'Wydana do doręczenia' (wariant: '{}').", packageId, wariant);
        return wariant;
    }
}
