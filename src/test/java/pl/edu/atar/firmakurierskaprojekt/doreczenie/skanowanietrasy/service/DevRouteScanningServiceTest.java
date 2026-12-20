package pl.edu.atar.firmakurierskaprojekt.doreczenie.skanowanietrasy.service;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.jpa.PackageEntity;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.jpa.PackageRepository;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.odbiorpaczki.service.CourierPickupService;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@Tag("dev")
@ExtendWith(MockitoExtension.class)
class DevRouteScanningServiceTest {

    @Mock
    private CourierPickupService courierPickupService;

    @Mock
    private PackageRepository packageRepository;

    @InjectMocks
    private DevRouteScanningService devRouteScanningService;

    @Test
    void shouldReturnEmptyWhenCourierDidNotPickUpPackage() {
        when(courierPickupService.pickupPackage(1L)).thenReturn(false);

        Optional<RouteAssignment> result = devRouteScanningService.scanAndAssignRoute(1L);

        assertThat(result).isEmpty();
    }

    @Test
    void shouldResolveRegionByCityWithPolishDiacritics() {
        PackageEntity pkg = PackageEntity.builder()
                .id(1L)
                .deliveryType("HOME")
                .city("Łódź")
                .postalCode("90-001")
                .build();
        when(courierPickupService.pickupPackage(1L)).thenReturn(true);
        when(packageRepository.findById(1L)).thenReturn(Optional.of(pkg));

        Optional<RouteAssignment> result = devRouteScanningService.scanAndAssignRoute(1L);

        assertThat(result).isPresent();
        assertThat(result.get().region()).isEqualTo("Łódzkie");
        assertThat(result.get().route()).startsWith("HUB-LOD -> LOD-");
        assertThat(pkg.getStatus()).isEqualTo("W sortowni");
        verify(packageRepository).save(pkg);
    }

    @Test
    void shouldUseLockerCityWhenDeliveryTypeIsLocker() {
        PackageEntity pkg = PackageEntity.builder()
                .id(2L)
                .deliveryType("LOCKER")
                .city("Kraków")
                .lockerCity("Gdańsk")
                .build();
        when(courierPickupService.pickupPackage(2L)).thenReturn(true);
        when(packageRepository.findById(2L)).thenReturn(Optional.of(pkg));

        Optional<RouteAssignment> result = devRouteScanningService.scanAndAssignRoute(2L);

        assertThat(result).isPresent();
        assertThat(result.get().region()).isEqualTo("Pomorze");
        assertThat(result.get().route()).startsWith("HUB-GDA -> GDA-");
    }

    @Test
    void shouldResolveRegionByPostalCodePrefixWhenCityUnknown() {
        PackageEntity pkg = PackageEntity.builder()
                .id(3L)
                .deliveryType("HOME")
                .city("NieznanaWieś")
                .postalCode("35-100")
                .build();
        when(courierPickupService.pickupPackage(3L)).thenReturn(true);
        when(packageRepository.findById(3L)).thenReturn(Optional.of(pkg));

        Optional<RouteAssignment> result = devRouteScanningService.scanAndAssignRoute(3L);

        assertThat(result).isPresent();
        assertThat(result.get().region()).isEqualTo("Podkarpacie");
        assertThat(result.get().route()).startsWith("HUB-RZE -> NIE-");
    }

    @Test
    void shouldFallbackToCentralHubWhenCityAndPostalCodeUnknown() {
        PackageEntity pkg = PackageEntity.builder()
                .id(4L)
                .deliveryType("HOME")
                .city("Brak")
                .postalCode("10-001")
                .build();
        when(courierPickupService.pickupPackage(4L)).thenReturn(true);
        when(packageRepository.findById(4L)).thenReturn(Optional.of(pkg));

        Optional<RouteAssignment> result = devRouteScanningService.scanAndAssignRoute(4L);

        assertThat(result).isPresent();
        assertThat(result.get().region()).isEqualTo("Centralny");
        assertThat(result.get().route()).startsWith("HUB-STR -> BRA-");
    }
}
