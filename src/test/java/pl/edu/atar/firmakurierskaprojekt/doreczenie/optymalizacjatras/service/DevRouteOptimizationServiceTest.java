package pl.edu.atar.firmakurierskaprojekt.doreczenie.optymalizacjatras.service;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.jpa.CourierEntity;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.jpa.CourierRepository;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.jpa.PackageEntity;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.jpa.PackageRepository;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.rozladunekimagazyn.service.WarehouseUnloadingService;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@Tag("dev")
@ExtendWith(MockitoExtension.class)
class DevRouteOptimizationServiceTest {

    @Mock
    private WarehouseUnloadingService warehouseUnloadingService;

    @Mock
    private PackageRepository packageRepository;

    @Mock
    private CourierRepository courierRepository;

    @InjectMocks
    private DevRouteOptimizationService devRouteOptimizationService;

    @Test
    void shouldAssignAvailableCourierAndCalculateDeliveryOrder() {
        PackageEntity pkg1 = PackageEntity.builder()
                .id(10L)
                .region("Małopolska")
                .route("HUB-KRA -> KRA-05")
                .subArea("Rejon-05")
                .build();
        PackageEntity pkg2 = PackageEntity.builder()
                .id(11L)
                .region("Małopolska")
                .route("HUB-KRA -> KRA-02")
                .subArea("Rejon-02")
                .build();

        CourierEntity courier = CourierEntity.builder()
                .id(1L)
                .name("Kurier-MAŁ-02")
                .region("Małopolska")
                .maxCapacity(100)
                .currentLoad(10)
                .build();

        when(packageRepository.findById(10L)).thenReturn(Optional.of(pkg1));
        when(courierRepository.findByRegion("Małopolska")).thenReturn(List.of(courier));
        when(courierRepository.findByRegionAndCurrentLoadLessThan("Małopolska", 100)).thenReturn(List.of(courier));
        when(packageRepository.findByAssignedCourierOrderBySubAreaAscIdAsc("Kurier-MAŁ-02"))
                .thenReturn(List.of(pkg2, pkg1));

        RouteOptimizationResult result = devRouteOptimizationService.optimizeAndAssignCourier(10L);

        verify(warehouseUnloadingService).unloadAndRegisterInWarehouse(10L);
        assertThat(result.courierName()).isEqualTo("Kurier-MAŁ-02");
        assertThat(result.subArea()).isEqualTo("Rejon-05");
        assertThat(result.deliveryOrder()).isEqualTo(2);
        assertThat(courier.getCurrentLoad()).isEqualTo(11);
        assertThat(pkg1.getStatus()).isEqualTo("Przypisana do kuriera");
        assertThat(pkg2.getDeliveryOrder()).isEqualTo(1);
        assertThat(pkg1.getDeliveryOrder()).isEqualTo(2);
        verify(packageRepository).saveAll(anyList());
    }

    @Test
    void shouldThrowWhenNoAvailableCouriersInRegion() {
        PackageEntity pkg = PackageEntity.builder().id(10L).region("Śląsk").route("HUB-KAT -> KAT-01").build();
        CourierEntity fullCourier = CourierEntity.builder()
                .id(1L)
                .name("Kurier-ŚLĄ-01")
                .region("Śląsk")
                .maxCapacity(100)
                .currentLoad(100)
                .build();

        when(packageRepository.findById(10L)).thenReturn(Optional.of(pkg));
        when(courierRepository.findByRegion("Śląsk")).thenReturn(List.of(fullCourier));
        when(courierRepository.findByRegionAndCurrentLoadLessThan("Śląsk", 100)).thenReturn(List.of());

        assertThatThrownBy(() -> devRouteOptimizationService.optimizeAndAssignCourier(10L))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("Brak wolnych kurierów w regionie: Śląsk");
    }
}
