package pl.edu.atar.firmakurierskaprojekt.doreczenie.umieszczeniepaczki.service;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.jpa.PackageEntity;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.jpa.PackageRepository;

import java.time.Instant;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@Tag("dev")
@ExtendWith(MockitoExtension.class)
class DevPackagePlacementServiceTest {

    @Mock
    private PackageRepository packageRepository;

    @InjectMocks
    private DevPackagePlacementService devPackagePlacementService;

    @Test
    void shouldThrowWhenPackageIdIsNullOrNotFound() {
        assertThatThrownBy(() -> devPackagePlacementService.confirmPackagePlaced(null))
                .isInstanceOf(IllegalArgumentException.class);

        when(packageRepository.findById(99L)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> devPackagePlacementService.confirmPackagePlaced(99L))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void shouldSetValidStatusAndPlacedAtDependingOnSimulatedTime() {
        Instant createdAt = Instant.now();
        PackageEntity pkg = PackageEntity.builder()
                .id(1L)
                .createdAt(createdAt)
                .status("Opłacona")
                .build();
        when(packageRepository.findById(1L)).thenReturn(Optional.of(pkg));

        boolean placed = devPackagePlacementService.confirmPackagePlaced(1L);

        verify(packageRepository).save(pkg);
        if (placed) {
            assertThat(pkg.getStatus()).isEqualTo("Umieszczona w punkcie");
            assertThat(pkg.getPlacedAt()).isAfter(createdAt);
        } else {
            assertThat(pkg.getStatus()).isEqualTo("Anulowana");
        }
    }
}
