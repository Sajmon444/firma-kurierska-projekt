package pl.edu.atar.firmakurierskaprojekt.doreczenie.rejestracjanadania.service;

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
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * @author Szymon Pawełczyk
 */
@Tag("common")
@ExtendWith(MockitoExtension.class)
class ShipmentRegistrationServiceTest {

    @Mock
    private PackageRepository packageRepository;

    @InjectMocks
    private ShipmentRegistrationService shipmentRegistrationService;

    @Test
    void shouldRegisterShipmentIdempotently() {
        PackageEntity entity = PackageEntity.builder().id(1L).status(PackageStatus.PLACED_IN_POINT).build();
        when(packageRepository.getByIdOrThrow(1L)).thenReturn(entity);

        shipmentRegistrationService.registerShipment(1L);
        shipmentRegistrationService.registerShipment(1L);

        assertThat(entity.getStatus()).isEqualTo(PackageStatus.DISPATCHED);
        verify(packageRepository, times(1)).save(entity);
    }

    @Test
    void shouldRejectCancelledPackage() {
        PackageEntity cancelled = PackageEntity.builder().id(2L).status(PackageStatus.CANCELLED).build();
        when(packageRepository.getByIdOrThrow(2L)).thenReturn(cancelled);

        assertThatThrownBy(() -> shipmentRegistrationService.registerShipment(2L))
                .isInstanceOf(IllegalStateException.class);
    }
}
