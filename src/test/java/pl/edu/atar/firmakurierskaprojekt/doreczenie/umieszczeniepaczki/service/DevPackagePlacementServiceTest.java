package pl.edu.atar.firmakurierskaprojekt.doreczenie.umieszczeniepaczki.service;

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

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * @author Szymon Pawełczyk
 */
@Tag("dev")
@ExtendWith(MockitoExtension.class)
class DevPackagePlacementServiceTest {

    @Mock
    private PackageRepository packageRepository;

    private final Clock clock = Clock.fixed(Instant.parse("2026-05-10T08:00:00Z"), ZoneId.of("Europe/Warsaw"));

    @Test
    void shouldAcceptPackageAtExact72HourBoundaryAndRemainIdempotent() {
        Instant createdAt = Instant.now(clock);
        PackageEntity pkg = PackageEntity.builder()
                .id(1L)
                .createdAt(createdAt)
                .status(PackageStatus.PAID)
                .build();
        when(packageRepository.getByIdOrThrow(1L)).thenReturn(pkg);

        // simulatedHours = 1 + 71 = 72 (dokładnie na granicy 72h)
        DevPackagePlacementService service = new DevPackagePlacementService(packageRepository, clock, bound -> 71);
        assertThat(service.confirmPackagePlaced(1L)).isTrue();
        assertThat(pkg.getStatus()).isEqualTo(PackageStatus.PLACED_IN_POINT);
        assertThat(pkg.getPlacedAt()).isEqualTo(createdAt.plusSeconds(72 * 3600L));
        verify(packageRepository).save(pkg);

        // Retry nie losuje od nowa
        DevPackagePlacementService retryWithOverdueRandom = new DevPackagePlacementService(packageRepository, clock, bound -> 95);
        assertThat(retryWithOverdueRandom.confirmPackagePlaced(1L)).isTrue();
        assertThat(pkg.getStatus()).isEqualTo(PackageStatus.PLACED_IN_POINT);
    }

    @Test
    void shouldCancelPackageAt73HoursBoundary() {
        PackageEntity pkg = PackageEntity.builder()
                .id(2L)
                .createdAt(Instant.now(clock))
                .status(PackageStatus.PAID)
                .build();
        when(packageRepository.getByIdOrThrow(2L)).thenReturn(pkg);

        // simulatedHours = 1 + 72 = 73 (powyżej limitu 72h)
        DevPackagePlacementService service = new DevPackagePlacementService(packageRepository, clock, bound -> 72);
        assertThat(service.confirmPackagePlaced(2L)).isFalse();
        assertThat(pkg.getStatus()).isEqualTo(PackageStatus.CANCELLED);
        assertThat(pkg.getPlacedAt()).isNull();

        // Retry zachowuje anulowanie
        DevPackagePlacementService retryWithFastRandom = new DevPackagePlacementService(packageRepository, clock, bound -> 0);
        assertThat(retryWithFastRandom.confirmPackagePlaced(2L)).isFalse();
        verify(packageRepository).save(pkg);
    }
}
