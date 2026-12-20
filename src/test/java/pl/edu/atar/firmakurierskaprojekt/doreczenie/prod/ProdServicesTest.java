package pl.edu.atar.firmakurierskaprojekt.doreczenie.prod;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.jpa.PackageEntity;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.jpa.PackageRepository;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.odbiorpaczki.service.ProdCourierPickupService;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.optymalizacjatras.service.ProdRouteOptimizationService;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.optymalizacjatras.service.RouteOptimizationResult;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.rozladunekimagazyn.service.ProdWarehouseUnloadingService;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.skanowanietrasy.service.ProdRouteScanningService;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.skanowanietrasy.service.RouteAssignment;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.umieszczeniepaczki.service.ProdPackagePlacementService;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.zaladunekpaczki.service.ProdPackageLoadingService;

import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@Tag("prod")
@ExtendWith(MockitoExtension.class)
class ProdServicesTest {

    private final InputStream originalIn = System.in;

    @Mock
    private PackageRepository packageRepository;

    @AfterEach
    void restoreSystemIn() {
        System.setIn(originalIn);
    }

    @Test
    void prodPackagePlacementShouldConfirmWhenOperatorEntersYWithinDeadline() {
        PackageEntity pkg = PackageEntity.builder()
                .id(1L)
                .createdAt(Instant.now())
                .status("Opłacona")
                .build();
        when(packageRepository.findById(1L)).thenReturn(Optional.of(pkg));
        System.setIn(new ByteArrayInputStream("n\ny\n".getBytes(StandardCharsets.UTF_8)));

        ProdPackagePlacementService service = new ProdPackagePlacementService(packageRepository);
        boolean result = service.confirmPackagePlaced(1L);

        assertThat(result).isTrue();
        assertThat(pkg.getStatus()).isEqualTo("Umieszczona w punkcie");
        assertThat(pkg.getPlacedAt()).isNotNull();
        verify(packageRepository).save(pkg);
    }

    @Test
    void prodPackagePlacementShouldCancelWhen3DaysExpired() {
        PackageEntity pkg = PackageEntity.builder()
                .id(2L)
                .createdAt(Instant.now().minus(Duration.ofDays(4)))
                .status("Opłacona")
                .build();
        when(packageRepository.findById(2L)).thenReturn(Optional.of(pkg));

        ProdPackagePlacementService service = new ProdPackagePlacementService(packageRepository);
        boolean result = service.confirmPackagePlaced(2L);

        assertThat(result).isFalse();
        assertThat(pkg.getStatus()).isEqualTo("Anulowana");
        verify(packageRepository).save(pkg);
    }

    @Test
    void prodPackagePlacementShouldReturnFalseWhenNoInputAvailable() {
        PackageEntity pkg = PackageEntity.builder()
                .id(3L)
                .createdAt(Instant.now())
                .status("Opłacona")
                .build();
        when(packageRepository.findById(3L)).thenReturn(Optional.of(pkg));
        System.setIn(new ByteArrayInputStream(new byte[0]));

        ProdPackagePlacementService service = new ProdPackagePlacementService(packageRepository);
        boolean result = service.confirmPackagePlaced(3L);

        assertThat(result).isFalse();
    }

    @Test
    void prodCourierPickupShouldConfirmWhenOperatorEntersYWithinDeadline() {
        PackageEntity pkg = PackageEntity.builder()
                .id(4L)
                .createdAt(Instant.now())
                .placedAt(Instant.now())
                .status("Nadana")
                .build();
        when(packageRepository.findById(4L)).thenReturn(Optional.of(pkg));
        System.setIn(new ByteArrayInputStream("n\ny\n".getBytes(StandardCharsets.UTF_8)));

        ProdCourierPickupService service = new ProdCourierPickupService(packageRepository);
        boolean result = service.pickupPackage(4L);

        assertThat(result).isTrue();
        assertThat(pkg.getStatus()).isEqualTo("Odebrana przez kuriera");
        verify(packageRepository).save(pkg);
    }

    @Test
    void prodCourierPickupShouldFailWhenDeadlineExpired() {
        PackageEntity pkg = PackageEntity.builder()
                .id(5L)
                .createdAt(Instant.now().minus(Duration.ofDays(3)))
                .placedAt(Instant.now().minus(Duration.ofDays(3)))
                .status("Nadana")
                .build();
        when(packageRepository.findById(5L)).thenReturn(Optional.of(pkg));

        ProdCourierPickupService service = new ProdCourierPickupService(packageRepository);
        boolean result = service.pickupPackage(5L);

        assertThat(result).isFalse();
        assertThat(pkg.getStatus()).isEqualTo("Nieodebrana w terminie");
        verify(packageRepository).save(pkg);
    }

    @Test
    void prodStubServicesShouldReturnDefaultProdValuesWithoutErrors() {
        ProdRouteScanningService scanningService = new ProdRouteScanningService();
        Optional<RouteAssignment> assignment = scanningService.scanAndAssignRoute(1L);
        assertThat(assignment).contains(new RouteAssignment("", ""));

        ProdRouteOptimizationService optimizationService = new ProdRouteOptimizationService();
        RouteOptimizationResult optResult = optimizationService.optimizeAndAssignCourier(1L);
        assertThat(optResult).isEqualTo(new RouteOptimizationResult("", "", 0));

        ProdWarehouseUnloadingService unloadingService = new ProdWarehouseUnloadingService();
        unloadingService.unloadAndRegisterInWarehouse(1L);

        ProdPackageLoadingService loadingService = new ProdPackageLoadingService();
        loadingService.loadPackageIntoVehicle(1L);
    }

    @Test
    void prodServicesShouldValidateNullPackageId() {
        ProdPackagePlacementService placementService = new ProdPackagePlacementService(packageRepository);
        ProdCourierPickupService pickupService = new ProdCourierPickupService(packageRepository);

        assertThatThrownBy(() -> placementService.confirmPackagePlaced(null))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> pickupService.pickupPackage(null))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
