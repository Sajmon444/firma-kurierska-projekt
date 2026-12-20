package pl.edu.atar.firmakurierskaprojekt.doreczenie.zmianastatusuwydana.service;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.jpa.PackageEntity;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.jpa.PackageRepository;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.zaladunekpaczki.service.PackageLoadingService;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@Tag("common")
@ExtendWith(MockitoExtension.class)
class ReleaseStatusServiceTest {

    @Mock
    private PackageLoadingService packageLoadingService;

    @Mock
    private PackageRepository packageRepository;

    @InjectMocks
    private ReleaseStatusService releaseStatusService;

    @Test
    void shouldReturnDomVariantForHomeDelivery() {
        PackageEntity pkg = PackageEntity.builder().id(1L).deliveryType("home").status("Załadowana do samochodu").build();
        when(packageRepository.findById(1L)).thenReturn(Optional.of(pkg));

        String wariant = releaseStatusService.markAsOutForDelivery(1L);

        verify(packageLoadingService).loadPackageIntoVehicle(1L);
        assertThat(wariant).isEqualTo("DOM");
        assertThat(pkg.getStatus()).isEqualTo("Wydana do doręczenia");
        verify(packageRepository).save(pkg);
    }

    @Test
    void shouldReturnSkrytkaVariantForLockerDelivery() {
        PackageEntity pkg = PackageEntity.builder().id(2L).deliveryType("LOCKER").status("Załadowana do samochodu").build();
        when(packageRepository.findById(2L)).thenReturn(Optional.of(pkg));

        String wariant = releaseStatusService.markAsOutForDelivery(2L);

        verify(packageLoadingService).loadPackageIntoVehicle(2L);
        assertThat(wariant).isEqualTo("SKRYTKA");
        assertThat(pkg.getStatus()).isEqualTo("Wydana do doręczenia");
    }

    @Test
    void shouldThrowWhenPackageDoesNotExist() {
        when(packageRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> releaseStatusService.markAsOutForDelivery(99L))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
