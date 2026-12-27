package pl.edu.atar.firmakurierskaprojekt.doreczenie.prod;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.jpa.AwaitingConfirmationException;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.jpa.PackageEntity;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.jpa.PackageRepository;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.jpa.PackageStatus;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.odbiorpaczki.service.ProdCourierPickupService;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.umieszczeniepaczki.service.ProdPackagePlacementService;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * @author Szymon Pawełczyk
 */
@Tag("prod")
@ExtendWith(MockitoExtension.class)
class ProdServicesTest {

    @Mock
    private PackageRepository packageRepository;

    private final Instant now = Instant.parse("2026-05-10T12:00:00Z");
    private final Clock clock = Clock.fixed(now, ZoneId.of("Europe/Warsaw"));

    @Test
    void prodPackagePlacementShouldConfirmWhenPlacedWithinDeadlineOrAwaitOrCancel() {
        ProdPackagePlacementService service = new ProdPackagePlacementService(packageRepository, clock);

        PackageEntity awaiting = PackageEntity.builder().id(1L).createdAt(now.minus(Duration.ofHours(2))).status(PackageStatus.PAID).build();
        when(packageRepository.getByIdOrThrow(1L)).thenReturn(awaiting);
        assertThatThrownBy(() -> service.confirmPackagePlaced(1L))
                .isInstanceOf(AwaitingConfirmationException.class);
        assertThat(awaiting.getStatus()).isEqualTo(PackageStatus.PAID);

        PackageEntity placed = PackageEntity.builder()
                .id(2L)
                .createdAt(now.minus(Duration.ofHours(10)))
                .placedAt(now.minus(Duration.ofHours(1)))
                .status(PackageStatus.PLACED_IN_POINT)
                .build();
        when(packageRepository.getByIdOrThrow(2L)).thenReturn(placed);
        assertThat(service.confirmPackagePlaced(2L)).isTrue();

        PackageEntity expired = PackageEntity.builder()
                .id(3L)
                .createdAt(now.minus(Duration.ofDays(4)))
                .status(PackageStatus.PAID)
                .build();
        when(packageRepository.getByIdOrThrow(3L)).thenReturn(expired);
        assertThat(service.confirmPackagePlaced(3L)).isFalse();
        assertThat(expired.getStatus()).isEqualTo(PackageStatus.CANCELLED);
        verify(packageRepository).save(expired);
    }

    @Test
    void prodCourierPickupShouldConfirmWhenPickedUpOrAwaitOrExpire() {
        ProdCourierPickupService service = new ProdCourierPickupService(packageRepository, clock);

        PackageEntity awaiting = PackageEntity.builder()
                .id(4L).createdAt(now).placedAt(now).status(PackageStatus.DISPATCHED).build();
        when(packageRepository.getByIdOrThrow(4L)).thenReturn(awaiting);
        assertThatThrownBy(() -> service.pickupPackage(4L))
                .isInstanceOf(AwaitingConfirmationException.class);

        PackageEntity pickedUp = PackageEntity.builder()
                .id(5L).createdAt(now).placedAt(now).status(PackageStatus.PICKED_UP).build();
        when(packageRepository.getByIdOrThrow(5L)).thenReturn(pickedUp);
        assertThat(service.pickupPackage(5L)).isTrue();

        PackageEntity expired = PackageEntity.builder()
                .id(6L)
                .createdAt(now.minus(Duration.ofDays(3)))
                .placedAt(now.minus(Duration.ofDays(3)))
                .status(PackageStatus.DISPATCHED)
                .build();
        when(packageRepository.getByIdOrThrow(6L)).thenReturn(expired);
        assertThat(service.pickupPackage(6L)).isFalse();
        assertThat(expired.getStatus()).isEqualTo(PackageStatus.PICKUP_EXPIRED);
        verify(packageRepository).save(expired);
    }
}
