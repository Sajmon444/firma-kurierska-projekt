package pl.edu.atar.firmakurierskaprojekt.doreczenie.zaladunekpaczki.service;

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
class DevPackageLoadingServiceTest {

    @Mock
    private PackageRepository packageRepository;

    @InjectMocks
    private DevPackageLoadingService devPackageLoadingService;

    @Test
    void shouldLoadPackageIntoVehicleAndUpdateStatus() {
        PackageEntity pkg = PackageEntity.builder()
                .id(1L)
                .assignedCourier("Kurier-MAŁ-02")
                .deliveryOrder(1)
                .status("Przypisana do kuriera")
                .build();
        when(packageRepository.findById(1L)).thenReturn(Optional.of(pkg));

        devPackageLoadingService.loadPackageIntoVehicle(1L);

        assertThat(pkg.getStatus()).isEqualTo("Załadowana do samochodu");
        verify(packageRepository).save(pkg);
    }

    @Test
    void shouldThrowWhenPackageIdIsNullOrNotFound() {
        assertThatThrownBy(() -> devPackageLoadingService.loadPackageIntoVehicle(null))
                .isInstanceOf(IllegalArgumentException.class);

        when(packageRepository.findById(99L)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> devPackageLoadingService.loadPackageIntoVehicle(99L))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
