package pl.edu.atar.firmakurierskaprojekt.doreczenie.optymalizacjatras.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.jpa.CourierEntity;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.jpa.CourierRepository;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.jpa.PackageEntity;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.jpa.PackageRepository;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.jpa.PackageStatus;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.skanowanietrasy.service.RouteScanningService;

import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Przypisuje paczkę do wolnego kuriera w regionie z blokadą bazodanową oraz wyznacza kolejność wśród aktywnych paczek.
 *
 * @author Szymon Pawełczyk
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class RouteOptimizationService {

    private static final int DEFAULT_COURIER_CAPACITY = 100;
    private static final int COURIERS_PER_REGION = 3;
    private static final SecureRandom RANDOM = new SecureRandom();

    private final PackageRepository packageRepository;
    private final CourierRepository courierRepository;

    /**
     * Wybiera dostępnego kuriera w regionie docelowym, zwiększa jego obciążenie i przelicza kolejność
     * doręczenia aktywnych paczek przypisanych do tego kuriera.
     *
     * @param packageId identyfikator paczki
     * @return wynik zawierający nazwę kuriera, podobszar oraz numer kolejności doręczenia
     * @throws IllegalStateException gdy w regionie nie ma wolnych kurierów
     */
    @Transactional
    public RouteOptimizationResult optimizeAndAssignCourier(Long packageId) {
        PackageEntity packageEntity = packageRepository.getByIdOrThrow(packageId);

        if (packageEntity.getAssignedCourier() != null && packageEntity.getDeliveryOrder() != null) {
            return new RouteOptimizationResult(
                    packageEntity.getAssignedCourier(),
                    packageEntity.getSubArea(),
                    packageEntity.getDeliveryOrder()
            );
        }

        String region = packageEntity.getRegion() != null && !packageEntity.getRegion().isBlank()
                ? packageEntity.getRegion()
                : "Centralny";

        String subArea = resolveSubArea(packageEntity.getRoute());

        ensureRegionCouriersExist(region);

        List<CourierEntity> availableCouriers = courierRepository.findAvailableByRegionForUpdate(region);
        if (availableCouriers.isEmpty()) {
            throw new IllegalStateException("Brak wolnych kurierów w regionie: " + region);
        }

        CourierEntity selectedCourier = availableCouriers.get(RANDOM.nextInt(availableCouriers.size()));
        selectedCourier.setCurrentLoad(selectedCourier.getCurrentLoad() + 1);
        courierRepository.save(selectedCourier);

        packageEntity.setAssignedCourier(selectedCourier.getName());
        packageEntity.setSubArea(subArea);
        packageEntity.setStatus(PackageStatus.ASSIGNED_TO_COURIER);
        packageRepository.save(packageEntity);

        List<PackageEntity> activeCourierPackages = packageRepository
                .findByAssignedCourierAndStatusOrderBySubAreaAscIdAsc(
                        selectedCourier.getName(),
                        PackageStatus.ASSIGNED_TO_COURIER
                );

        int assignedOrder = 1;
        for (int i = 0; i < activeCourierPackages.size(); i++) {
            PackageEntity pkg = activeCourierPackages.get(i);
            int order = i + 1;
            pkg.setDeliveryOrder(order);
            if (pkg.getId().equals(packageId)) {
                assignedOrder = order;
            }
        }
        packageRepository.saveAll(activeCourierPackages);

        log.info("Przypisano paczkę ID {} do kuriera '{}' (obciążenie: {}/{}) w regionie '{}', podobszar '{}', kolejność: {}.",
                packageId,
                selectedCourier.getName(),
                selectedCourier.getCurrentLoad(),
                selectedCourier.getMaxCapacity(),
                region,
                subArea,
                assignedOrder);

        return new RouteOptimizationResult(selectedCourier.getName(), subArea, assignedOrder);
    }

    private void ensureRegionCouriersExist(String region) {
        if (!courierRepository.findByRegion(region).isEmpty()) {
            return;
        }

        // Pełna znormalizowana nazwa regionu eliminuje kolizję 3-znakowych prefiksów (np. Podkarpacie vs Podlasie)
        String regionSlug = RouteScanningService.normalizeAscii(region)
                .replaceAll("[^a-z0-9]+", "-")
                .toUpperCase(Locale.ROOT);

        List<CourierEntity> generated = new ArrayList<>();
        for (int i = 1; i <= COURIERS_PER_REGION; i++) {
            int initialLoad = i == 1 ? DEFAULT_COURIER_CAPACITY : RANDOM.nextInt(40);
            generated.add(CourierEntity.builder()
                    .name(String.format("Kurier-%s-%02d", regionSlug, i))
                    .region(region)
                    .maxCapacity(DEFAULT_COURIER_CAPACITY)
                    .currentLoad(initialLoad)
                    .build());
        }

        try {
            courierRepository.saveAllAndFlush(generated);
        } catch (DataIntegrityViolationException ignored) {
            // Równoległy wątek zainicjował już kurierów dla tego regionu
        }
    }

    private String resolveSubArea(String route) {
        if (route != null && route.contains("-")) {
            String suffix = route.substring(route.lastIndexOf('-') + 1).trim();
            if (!suffix.isBlank()) {
                return "Rejon-" + suffix;
            }
        }
        return String.format("Rejon-%02d", 1 + RANDOM.nextInt(10));
    }
}
