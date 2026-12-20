package pl.edu.atar.firmakurierskaprojekt.doreczenie.optymalizacjatras.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.jpa.CourierEntity;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.jpa.CourierRepository;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.jpa.PackageEntity;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.jpa.PackageRepository;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.rozladunekimagazyn.service.WarehouseUnloadingService;

import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Symuluje optymalizację tras oraz przypisanie paczki do wolnego kuriera w regionie
 * w profilu deweloperskim ({@code dev}).
 *
 * @author Szymon Pawełczyk
 */
@Slf4j
@Service
@Profile("dev")
@RequiredArgsConstructor
public class DevRouteOptimizationService implements RouteOptimizationService {

    private static final int COURIER_CAPACITY = 100;
    private static final int COURIERS_PER_REGION = 3;
    private static final SecureRandom RANDOM = new SecureRandom();

    private final WarehouseUnloadingService warehouseUnloadingService;
    private final PackageRepository packageRepository;
    private final CourierRepository courierRepository;

    /**
     * Rejestruje paczkę w magazynie, losuje wolnego kuriera z danego regionu (o obciążeniu poniżej 100 paczek),
     * przypisuje mu paczkę i porządkuje jego listę paczek według podobszarów doręczenia.
     *
     * @param packageId identyfikator paczki w bazie danych
     * @return wynik optymalizacji zawierający nazwę kuriera, podobszar oraz kolejność doręczenia
     * @throws IllegalArgumentException gdy paczka nie istnieje
     * @throws IllegalStateException    gdy wszyscy kurierzy w regionie osiągnęli limit pojemności
     */
    @Override
    public synchronized RouteOptimizationResult optimizeAndAssignCourier(Long packageId) {
        warehouseUnloadingService.unloadAndRegisterInWarehouse(packageId);

        PackageEntity packageEntity = packageRepository.findById(packageId)
                .orElseThrow(() -> new IllegalArgumentException("Nie znaleziono paczki o ID: " + packageId));

        String region = packageEntity.getRegion() != null && !packageEntity.getRegion().isBlank()
                ? packageEntity.getRegion()
                : "Centralny";

        String subArea = resolveSubArea(packageEntity.getRoute());

        ensureRegionCouriersExist(region);

        List<CourierEntity> availableCouriers = courierRepository
                .findByRegionAndCurrentLoadLessThan(region, COURIER_CAPACITY);

        if (availableCouriers.isEmpty()) {
            throw new IllegalStateException("Brak wolnych kurierów w regionie: " + region);
        }

        CourierEntity selectedCourier = availableCouriers.get(RANDOM.nextInt(availableCouriers.size()));
        selectedCourier.setCurrentLoad(selectedCourier.getCurrentLoad() + 1);
        courierRepository.save(selectedCourier);

        packageEntity.setAssignedCourier(selectedCourier.getName());
        packageEntity.setSubArea(subArea);
        packageEntity.setStatus("Przypisana do kuriera");
        packageRepository.save(packageEntity);

        List<PackageEntity> courierPackages = packageRepository
                .findByAssignedCourierOrderBySubAreaAscIdAsc(selectedCourier.getName());

        int assignedOrder = 1;
        for (int i = 0; i < courierPackages.size(); i++) {
            PackageEntity pkg = courierPackages.get(i);
            int order = i + 1;
            pkg.setDeliveryOrder(order);
            if (pkg.getId().equals(packageId)) {
                assignedOrder = order;
            }
        }
        packageRepository.saveAll(courierPackages);

        String routeSequence = courierPackages.stream()
                .map(PackageEntity::getSubArea)
                .collect(Collectors.joining(" -> "));

        log.info("Przypisano paczkę ID {} do kuriera '{}' (obciążenie: {}/{}) w regionie '{}', podobszar '{}', kolejność: {}. Trasa kuriera: [{}].",
                packageId,
                selectedCourier.getName(),
                selectedCourier.getCurrentLoad(),
                selectedCourier.getMaxCapacity(),
                region,
                subArea,
                assignedOrder,
                routeSequence);

        return new RouteOptimizationResult(selectedCourier.getName(), subArea, assignedOrder);
    }

    private void ensureRegionCouriersExist(String region) {
        if (!courierRepository.findByRegion(region).isEmpty()) {
            return;
        }

        String prefix = region.length() >= 3 ? region.substring(0, 3).toUpperCase() : region.toUpperCase();
        List<CourierEntity> generated = new ArrayList<>();

        for (int i = 1; i <= COURIERS_PER_REGION; i++) {
            int initialLoad = i == 1 ? COURIER_CAPACITY : RANDOM.nextInt(40);
            generated.add(CourierEntity.builder()
                    .name(String.format("Kurier-%s-%02d", prefix, i))
                    .region(region)
                    .maxCapacity(COURIER_CAPACITY)
                    .currentLoad(initialLoad)
                    .build());
        }

        courierRepository.saveAll(generated);
        log.info("Utworzono symulowaną pulę {} kurierów dla regionu '{}'.", COURIERS_PER_REGION, region);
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
