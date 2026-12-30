package pl.edu.atar.firmakurierskaprojekt.doreczenie.optymalizacjatras.service;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.jpa.CourierEntity;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.jpa.CourierRepository;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.jpa.PackageEntity;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.jpa.PackageRepository;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.jpa.PackageStatus;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * @author Szymon Pawełczyk
 */
@Tag("common")
@ExtendWith(MockitoExtension.class)
class RouteOptimizationServiceTest {

    @Mock
    private PackageRepository packageRepository;

    @Mock
    private CourierRepository courierRepository;

    @InjectMocks
    private RouteOptimizationService routeOptimizationService;

    @Test
    void shouldAssignAvailableCourierCalculateActiveDeliveryOrderAndRemainIdempotentOnRetry() {
        PackageEntity pkg1 = PackageEntity.builder()
                .id(10L)
                .region("Małopolska")
                .route("HUB-KRA -> KRA-05")
                .status(PackageStatus.IN_WAREHOUSE)
                .build();
        PackageEntity pkg2 = PackageEntity.builder()
                .id(11L)
                .region("Małopolska")
                .route("HUB-KRA -> KRA-02")
                .subArea("Rejon-02")
                .status(PackageStatus.ASSIGNED_TO_COURIER)
                .build();

        CourierEntity courier = CourierEntity.builder()
                .id(1L)
                .name("Kurier-MALOPOLSKA-02")
                .region("Małopolska")
                .maxCapacity(50)
                .currentLoad(10)
                .build();

        when(packageRepository.getByIdOrThrow(10L)).thenReturn(pkg1);
        when(courierRepository.findByRegion("Małopolska")).thenReturn(List.of(courier));
        when(courierRepository.findAvailableByRegionForUpdate("Małopolska")).thenReturn(List.of(courier));
        when(packageRepository.findByAssignedCourierAndStatusOrderBySubAreaAscIdAsc(
                "Kurier-MALOPOLSKA-02", PackageStatus.ASSIGNED_TO_COURIER))
                .thenReturn(List.of(pkg2, pkg1));

        RouteOptimizationResult first = routeOptimizationService.optimizeAndAssignCourier(10L);
        // Drugie wywołanie (retry w Camundzie) nie może ponownie zwiększyć currentLoad
        RouteOptimizationResult retry = routeOptimizationService.optimizeAndAssignCourier(10L);

        assertThat(first.courierName()).isEqualTo("Kurier-MALOPOLSKA-02");
        assertThat(first.subArea()).isEqualTo("Rejon-05");
        assertThat(first.deliveryOrder()).isEqualTo(2);
        assertThat(retry).isEqualTo(first);
        assertThat(courier.getCurrentLoad()).isEqualTo(11);
        assertThat(pkg1.getStatus()).isEqualTo(PackageStatus.ASSIGNED_TO_COURIER);
        verify(courierRepository, times(1)).save(courier);
        verify(packageRepository, times(1)).saveAll(anyList());
    }

    @Test
    @SuppressWarnings("unchecked")
    void shouldGenerateDistinctCourierNamesForPodkarpacieAndPodlasie() {
        PackageEntity pkgRze = PackageEntity.builder().id(1L).region("Podkarpacie").route("HUB-RZE -> RZE-01").status(PackageStatus.IN_WAREHOUSE).build();
        PackageEntity pkgBia = PackageEntity.builder().id(2L).region("Podlasie").route("HUB-BIA -> BIA-01").status(PackageStatus.IN_WAREHOUSE).build();

        CourierEntity cRze = CourierEntity.builder().id(10L).name("Kurier-PODKARPACIE-02").region("Podkarpacie").maxCapacity(100).currentLoad(0).build();
        CourierEntity cBia = CourierEntity.builder().id(20L).name("Kurier-PODLASIE-02").region("Podlasie").maxCapacity(100).currentLoad(0).build();

        when(packageRepository.getByIdOrThrow(1L)).thenReturn(pkgRze);
        when(packageRepository.getByIdOrThrow(2L)).thenReturn(pkgBia);
        when(courierRepository.findByRegion("Podkarpacie")).thenReturn(List.of());
        when(courierRepository.findByRegion("Podlasie")).thenReturn(List.of());
        when(courierRepository.findAvailableByRegionForUpdate("Podkarpacie")).thenReturn(List.of(cRze));
        when(courierRepository.findAvailableByRegionForUpdate("Podlasie")).thenReturn(List.of(cBia));
        when(packageRepository.findByAssignedCourierAndStatusOrderBySubAreaAscIdAsc("Kurier-PODKARPACIE-02", PackageStatus.ASSIGNED_TO_COURIER))
                .thenReturn(List.of(pkgRze));
        when(packageRepository.findByAssignedCourierAndStatusOrderBySubAreaAscIdAsc("Kurier-PODLASIE-02", PackageStatus.ASSIGNED_TO_COURIER))
                .thenReturn(List.of(pkgBia));

        routeOptimizationService.optimizeAndAssignCourier(1L);
        routeOptimizationService.optimizeAndAssignCourier(2L);

        ArgumentCaptor<List<CourierEntity>> captor = ArgumentCaptor.forClass(List.class);
        verify(courierRepository, times(2)).saveAllAndFlush(captor.capture());

        List<String> podkarpacieNames = captor.getAllValues().get(0).stream().map(CourierEntity::getName).toList();
        List<String> podlasieNames = captor.getAllValues().get(1).stream().map(CourierEntity::getName).toList();

        assertThat(podkarpacieNames).containsExactly("Kurier-PODKARPACIE-01", "Kurier-PODKARPACIE-02", "Kurier-PODKARPACIE-03");
        assertThat(podlasieNames).containsExactly("Kurier-PODLASIE-01", "Kurier-PODLASIE-02", "Kurier-PODLASIE-03");
        assertThat(podkarpacieNames).doesNotContainAnyElementsOf(podlasieNames);
    }

    @Test
    void shouldThrowWhenNoAvailableCouriersInRegion() {
        PackageEntity pkg = PackageEntity.builder().id(10L).region("Śląsk").route("HUB-KAT -> KAT-01").status(PackageStatus.IN_WAREHOUSE).build();
        CourierEntity fullCourier = CourierEntity.builder().id(1L).name("Kurier-SLASK-01").region("Śląsk").maxCapacity(50).currentLoad(50).build();

        when(packageRepository.getByIdOrThrow(10L)).thenReturn(pkg);
        when(courierRepository.findByRegion("Śląsk")).thenReturn(List.of(fullCourier));
        when(courierRepository.findAvailableByRegionForUpdate("Śląsk")).thenReturn(List.of());

        assertThatThrownBy(() -> routeOptimizationService.optimizeAndAssignCourier(10L))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("Brak wolnych kurierów w regionie: Śląsk");
    }
}
