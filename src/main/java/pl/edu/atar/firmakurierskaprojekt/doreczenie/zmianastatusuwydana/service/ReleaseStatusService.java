package pl.edu.atar.firmakurierskaprojekt.doreczenie.zmianastatusuwydana.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.jpa.PackageEntity;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.jpa.PackageRepository;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.zaladunekpaczki.service.PackageLoadingService;

/**
 * Realizuje logikę biznesową zmiany statusu paczki na {@code Wydana do doręczenia}
 * po jej załadunku do samochodu kurierskiego.
 *
 * @author Szymon Pawełczyk
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ReleaseStatusService {

    private final PackageLoadingService packageLoadingService;
    private final PackageRepository packageRepository;

    /**
     * Rejestruje wcześniejszy załadunek paczki do samochodu, zmienia status paczki
     * na {@code Wydana do doręczenia} i zwraca wariant doręczenia dla bramki decyzyjnej.
     *
     * @param packageId identyfikator paczki w bazie danych
     * @return wariant doręczenia ({@code DOM} lub {@code SKRYTKA})
     * @throws IllegalArgumentException gdy paczka o podanym identyfikatorze nie istnieje
     */
    public String markAsOutForDelivery(Long packageId) {
        packageLoadingService.loadPackageIntoVehicle(packageId);

        PackageEntity packageEntity = packageRepository.findById(packageId)
                .orElseThrow(() -> new IllegalArgumentException("Nie znaleziono paczki o ID: " + packageId));

        packageEntity.setStatus("Wydana do doręczenia");
        packageRepository.save(packageEntity);

        String wariant = "HOME".equalsIgnoreCase(packageEntity.getDeliveryType()) ? "DOM" : "SKRYTKA";
        log.info("Zmieniono status paczki ID {} na 'Wydana do doręczenia' (wariant: '{}').", packageId, wariant);
        return wariant;
    }
}
