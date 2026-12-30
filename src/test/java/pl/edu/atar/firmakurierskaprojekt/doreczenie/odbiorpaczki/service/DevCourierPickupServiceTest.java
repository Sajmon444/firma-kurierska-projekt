package pl.edu.atar.firmakurierskaprojekt.doreczenie.odbiorpaczki.service;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.jpa.PackageEntity;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.jpa.PackageRepository;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.jpa.PackageStatus;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZonedDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * @author Szymon Pawełczyk
 */
@Tag("dev")
@ExtendWith(MockitoExtension.class)
class DevCourierPickupServiceTest {

    @Mock
    private PackageRepository packageRepository;

    private static final ZoneId WARSAW = ZoneId.of("Europe/Warsaw");
    private final Instant placedAt = ZonedDateTime.of(2026, 5, 10, 12, 0, 0, 0, WARSAW).toInstant();
    private final Clock clock = Clock.fixed(placedAt, WARSAW);

    @Test
    void shouldPickUpBeforeEndOfNextDayAndRemainIdempotent() {
        PackageEntity pkg = PackageEntity.builder()
                .id(1L)
                .createdAt(placedAt)
                .placedAt(placedAt)
                .status(PackageStatus.DISPATCHED)
                .build();
        when(packageRepository.getByIdOrThrow(1L)).thenReturn(pkg);

        // 12:00 + 35h = 23:00 następnego dnia (mieści się w limicie)
        DevCourierPickupService service = new DevCourierPickupService(packageRepository, clock, bound -> 34);
        assertThat(service.pickupPackage(1L)).isTrue();
        assertThat(pkg.getStatus()).isEqualTo(PackageStatus.PICKED_UP);

        // Retry nie nadpisuje statusu
        DevCourierPickupService retryLate = new DevCourierPickupService(packageRepository, clock, bound -> 59);
        assertThat(retryLate.pickupPackage(1L)).isTrue();
        verify(packageRepository).save(pkg);
    }

    @Test
    void shouldExpireWhenSimulatedPickupCrossesMidnightAfterNextDay() {
        PackageEntity pkg = PackageEntity.builder()
                .id(2L)
                .createdAt(placedAt)
                .placedAt(placedAt)
                .status(PackageStatus.DISPATCHED)
                .build();
        when(packageRepository.getByIdOrThrow(2L)).thenReturn(pkg);

        // 12:00 + 37h = 01:00 dwa dni później (przekroczony koniec następnego dnia)
        DevCourierPickupService service = new DevCourierPickupService(packageRepository, clock, bound -> 36);
        assertThat(service.pickupPackage(2L)).isFalse();
        assertThat(pkg.getStatus()).isEqualTo(PackageStatus.PICKUP_EXPIRED);
        verify(packageRepository).save(pkg);
    }
}
