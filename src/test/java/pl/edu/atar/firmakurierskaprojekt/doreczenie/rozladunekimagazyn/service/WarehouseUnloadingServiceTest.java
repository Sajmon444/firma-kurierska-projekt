package pl.edu.atar.firmakurierskaprojekt.doreczenie.rozladunekimagazyn.service;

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
class WarehouseUnloadingServiceTest {

    @Mock
    private PackageRepository packageRepository;

    @InjectMocks
    private WarehouseUnloadingService warehouseUnloadingService;

    @Test
    void shouldUnloadAndRegisterInWarehouseIdempotently() {
        PackageEntity pkg = PackageEntity.builder().id(1L).region("Małopolska").status(PackageStatus.IN_SORTING_CENTER).build();
        when(packageRepository.getByIdOrThrow(1L)).thenReturn(pkg);

        warehouseUnloadingService.unloadAndRegisterInWarehouse(1L);
        warehouseUnloadingService.unloadAndRegisterInWarehouse(1L);

        assertThat(pkg.getStatus()).isEqualTo(PackageStatus.IN_WAREHOUSE);
        verify(packageRepository, times(1)).save(pkg);
    }
}
