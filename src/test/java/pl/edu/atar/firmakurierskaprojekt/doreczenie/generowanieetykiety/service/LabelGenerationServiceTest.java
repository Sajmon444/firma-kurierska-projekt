package pl.edu.atar.firmakurierskaprojekt.doreczenie.generowanieetykiety.service;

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
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@Tag("common")
@ExtendWith(MockitoExtension.class)
class LabelGenerationServiceTest {

    @Mock
    private PackageRepository packageRepository;

    @InjectMocks
    private LabelGenerationService labelGenerationService;

    @Test
    void shouldGenerateUnique12DigitLabelCode() {
        PackageEntity entity = PackageEntity.builder().id(5L).status("Opłacona").build();
        when(packageRepository.findById(5L)).thenReturn(Optional.of(entity));
        when(packageRepository.existsByLabelCode(anyString())).thenReturn(true, false);

        String code = labelGenerationService.generateShippingLabel(5L);

        assertThat(code).matches("\\d{12}");
        assertThat(entity.getLabelCode()).isEqualTo(code);
        verify(packageRepository, times(2)).existsByLabelCode(anyString());
        verify(packageRepository).save(entity);
    }

    @Test
    void shouldThrowWhenPackageIdIsNullOrMissing() {
        assertThatThrownBy(() -> labelGenerationService.generateShippingLabel(null))
                .isInstanceOf(IllegalArgumentException.class);

        when(packageRepository.findById(123L)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> labelGenerationService.generateShippingLabel(123L))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
