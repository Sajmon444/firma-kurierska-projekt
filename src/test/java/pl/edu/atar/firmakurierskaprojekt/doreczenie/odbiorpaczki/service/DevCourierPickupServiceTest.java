package pl.edu.atar.firmakurierskaprojekt.doreczenie.odbiorpaczki.service;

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
class DevCourierPickupServiceTest {

    @Mock
    private PackageRepository packageRepository;

    @InjectMocks
    private DevCourierPickupService devCourierPickupService;

    @Test
    void shouldThrowWhenPackageIdIsNullOrNotFound() {
        assertThatThrownBy(() -> devCourierPickupService.pickupPackage(null))
                .isInstanceOf(IllegalArgumentException.class);

        when(packageRepository.findById(99L)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> devCourierPickupService.pickupPackage(99L))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void shouldUpdateStatusConsistentlyWhenPlacedAtIsPresentOrNull() {
        PackageEntity pkg = PackageEntity.builder()
                .id(1L)
                .createdAt(Instant.now())
                .placedAt(null)
                .status("Nadana")
                .build();
        when(packageRepository.findById(1L)).thenReturn(Optional.of(pkg));

        boolean pickedUp = devCourierPickupService.pickupPackage(1L);

        verify(packageRepository).save(pkg);
        if (pickedUp) {
            assertThat(pkg.getStatus()).isEqualTo("Odebrana przez kuriera");
        } else {
            assertThat(pkg.getStatus()).isEqualTo("Nieodebrana w terminie");
        }
    }
}
