package pl.edu.atar.firmakurierskaprojekt.doreczenie.rozladunekimagazyn.service;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.jpa.PackageEntity;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.jpa.PackageRepository;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@Tag("dev")
@ExtendWith(MockitoExtension.class)
class DevWarehouseUnloadingServiceTest {

    @Mock
    private PackageRepository packageRepository;

    @InjectMocks
    private DevWarehouseUnloadingService devWarehouseUnloadingService;

    @Test
    void shouldUnloadAndRegisterInWarehouseWithExplicitAndFallbackRegion() {
        PackageEntity pkgWithRegion = PackageEntity.builder().id(1L).region("Małopolska").status("W sortowni").build();
        PackageEntity pkgWithoutRegion = PackageEntity.builder().id(2L).region(" ").status("W sortowni").build();

        when(packageRepository.findById(1L)).thenReturn(Optional.of(pkgWithRegion));
        when(packageRepository.findById(2L)).thenReturn(Optional.of(pkgWithoutRegion));

        devWarehouseUnloadingService.unloadAndRegisterInWarehouse(1L);
        devWarehouseUnloadingService.unloadAndRegisterInWarehouse(2L);

        assertThat(pkgWithRegion.getStatus()).isEqualTo("Zarejestrowana w magazynie");
        assertThat(pkgWithoutRegion.getStatus()).isEqualTo("Zarejestrowana w magazynie");
        verify(packageRepository).save(pkgWithRegion);
        verify(packageRepository).save(pkgWithoutRegion);
    }

    @Test
    void shouldThrowWhenPackageIdIsNullOrNotFound() {
        assertThatThrownBy(() -> devWarehouseUnloadingService.unloadAndRegisterInWarehouse(null))
                .isInstanceOf(IllegalArgumentException.class);

        when(packageRepository.findById(99L)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> devWarehouseUnloadingService.unloadAndRegisterInWarehouse(99L))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
