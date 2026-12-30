package pl.edu.atar.firmakurierskaprojekt.doreczenie.zaladunekpaczki.service;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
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
class PackageLoadingServiceTest {

    @Mock
    private PackageRepository packageRepository;

    @InjectMocks
    private PackageLoadingService packageLoadingService;

    @Test
    void shouldLoadPackageIntoVehicleIdempotently() {
        PackageEntity pkg = PackageEntity.builder()
                .id(1L)
                .assignedCourier("Kurier-MALOPOLSKA-02")
                .deliveryOrder(1)
                .status(PackageStatus.ASSIGNED_TO_COURIER)
                .build();
        when(packageRepository.getByIdOrThrow(1L)).thenReturn(pkg);

        packageLoadingService.loadPackageIntoVehicle(1L);
        packageLoadingService.loadPackageIntoVehicle(1L);

        assertThat(pkg.getStatus()).isEqualTo(PackageStatus.LOADED_IN_VEHICLE);
        verify(packageRepository, times(1)).save(pkg);
    }
}
