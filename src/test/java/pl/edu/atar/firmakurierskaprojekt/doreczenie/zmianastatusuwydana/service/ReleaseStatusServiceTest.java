package pl.edu.atar.firmakurierskaprojekt.doreczenie.zmianastatusuwydana.service;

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
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * @author Szymon Pawełczyk
 */
@Tag("common")
@ExtendWith(MockitoExtension.class)
class ReleaseStatusServiceTest {

    @Mock
    private PackageRepository packageRepository;

    @InjectMocks
    private ReleaseStatusService releaseStatusService;

    @Test
    void shouldReturnDomOrSkrytkaAndUpdateStatusIdempotently() {
        PackageEntity homePkg = PackageEntity.builder()
                .id(1L).deliveryType(DeliveryType.HOME).status(PackageStatus.LOADED_IN_VEHICLE).build();
        PackageEntity lockerPkg = PackageEntity.builder()
                .id(2L).deliveryType(DeliveryType.LOCKER).status(PackageStatus.LOADED_IN_VEHICLE).build();
        when(packageRepository.getByIdOrThrow(1L)).thenReturn(homePkg);
        when(packageRepository.getByIdOrThrow(2L)).thenReturn(lockerPkg);

        assertThat(releaseStatusService.markAsOutForDelivery(1L)).isEqualTo("DOM");
        assertThat(releaseStatusService.markAsOutForDelivery(1L)).isEqualTo("DOM");
        assertThat(homePkg.getStatus()).isEqualTo(PackageStatus.OUT_FOR_DELIVERY);
        verify(packageRepository, times(1)).save(homePkg);

        assertThat(releaseStatusService.markAsOutForDelivery(2L)).isEqualTo("SKRYTKA");
        assertThat(lockerPkg.getStatus()).isEqualTo(PackageStatus.OUT_FOR_DELIVERY);
    }

    @Test
    void shouldThrowIllegalArgumentWhenPackageIdIsNull() {
        when(packageRepository.getByIdOrThrow(null)).thenCallRealMethod();

        assertThatThrownBy(() -> releaseStatusService.markAsOutForDelivery(null))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
