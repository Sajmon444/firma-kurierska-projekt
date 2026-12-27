package pl.edu.atar.firmakurierskaprojekt.doreczenie.skanowanietrasy.service;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.jpa.DeliveryType;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.jpa.PackageEntity;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.jpa.PackageRepository;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.jpa.PackageStatus;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * @author Szymon Pawełczyk
 */
@Tag("common")
@ExtendWith(MockitoExtension.class)
class RouteScanningServiceTest {

    @Mock
    private PackageRepository packageRepository;

    @InjectMocks
    private RouteScanningService routeScanningService;

    @Test
    void shouldResolveRegionByCityWithPolishDiacriticsAndRemainIdempotent() {
        PackageEntity pkg = PackageEntity.builder()
                .id(1L)
                .deliveryType(DeliveryType.HOME)
                .city("Łódź")
                .postalCode("90-001")
                .status(PackageStatus.PICKED_UP)
                .build();
        when(packageRepository.getByIdOrThrow(1L)).thenReturn(pkg);

        RouteAssignment first = routeScanningService.scanAndAssignRoute(1L);
        RouteAssignment second = routeScanningService.scanAndAssignRoute(1L);

        assertThat(first.region()).isEqualTo("Łódzkie");
        assertThat(first.route()).startsWith("HUB-LOD -> LOD-");
        assertThat(second).isEqualTo(first);
        assertThat(pkg.getStatus()).isEqualTo(PackageStatus.IN_SORTING_CENTER);
        verify(packageRepository, times(1)).save(pkg);
    }

    @Test
    void shouldUseLockerCityWhenDeliveryTypeIsLocker() {
        PackageEntity pkg = PackageEntity.builder()
                .id(2L)
                .deliveryType(DeliveryType.LOCKER)
                .city("Kraków")
                .lockerCity("Gdańsk")
                .status(PackageStatus.PICKED_UP)
                .build();
        when(packageRepository.getByIdOrThrow(2L)).thenReturn(pkg);

        RouteAssignment result = routeScanningService.scanAndAssignRoute(2L);

        assertThat(result.region()).isEqualTo("Pomorze");
        assertThat(result.route()).startsWith("HUB-GDA -> GDA-");
    }

    @Test
    void shouldResolveByValidPostalCodeAndRejectMalformedNonPostalDigits() {
        PackageEntity validPostal = PackageEntity.builder()
                .id(3L)
                .deliveryType(DeliveryType.HOME)
                .city("NieznanaWieś")
                .postalCode("35-100")
                .status(PackageStatus.PICKED_UP)
                .build();
        when(packageRepository.getByIdOrThrow(3L)).thenReturn(validPostal);

        assertThat(routeScanningService.scanAndAssignRoute(3L).region()).isEqualTo("Podkarpacie");

        PackageEntity malformedPostal = PackageEntity.builder()
                .id(4L)
                .deliveryType(DeliveryType.HOME)
                .city("NieznanaWieś")
                .postalCode("ul. 3, m. 0")
                .status(PackageStatus.PICKED_UP)
                .build();
        when(packageRepository.getByIdOrThrow(4L)).thenReturn(malformedPostal);

        assertThat(routeScanningService.scanAndAssignRoute(4L).region()).isEqualTo("Centralny");
    }
}
