package pl.edu.atar.firmakurierskaprojekt.doreczenie.rejestracjanadania.service;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.jpa.PackageEntity;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.jpa.PackageRepository;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.umieszczeniepaczki.service.PackagePlacementService;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@Tag("common")
@ExtendWith(MockitoExtension.class)
class ShipmentRegistrationServiceTest {

    @Mock
    private PackagePlacementService packagePlacementService;

    @Mock
    private PackageRepository packageRepository;

    @InjectMocks
    private ShipmentRegistrationService shipmentRegistrationService;

    @Test
    void shouldRegisterShipmentWhenPackagePlacedInTime() {
        PackageEntity entity = PackageEntity.builder().id(1L).status("Umieszczona w punkcie").build();
        when(packagePlacementService.confirmPackagePlaced(1L)).thenReturn(true);
        when(packageRepository.findById(1L)).thenReturn(Optional.of(entity));

        boolean result = shipmentRegistrationService.registerShipment(1L);

        assertThat(result).isTrue();
        assertThat(entity.getStatus()).isEqualTo("Nadana");
        verify(packageRepository).save(entity);
    }

    @Test
    void shouldReturnFalseWhenPackageNotPlacedInTime() {
        when(packagePlacementService.confirmPackagePlaced(1L)).thenReturn(false);

        boolean result = shipmentRegistrationService.registerShipment(1L);

        assertThat(result).isFalse();
        verify(packageRepository, never()).save(any());
    }
}
