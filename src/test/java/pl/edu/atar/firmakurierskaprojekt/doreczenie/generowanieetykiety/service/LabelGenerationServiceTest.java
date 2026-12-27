package pl.edu.atar.firmakurierskaprojekt.doreczenie.generowanieetykiety.service;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.jpa.PackageEntity;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.jpa.PackageRepository;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.jpa.PackageStatus;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * @author Szymon Pawełczyk
 */
@Tag("common")
@ExtendWith(MockitoExtension.class)
class LabelGenerationServiceTest {

    @Mock
    private PackageRepository packageRepository;

    @InjectMocks
    private LabelGenerationService labelGenerationService;

    @Test
    void shouldGenerateUnique12DigitLabelCodeAndRetryOnCollision() {
        PackageEntity entity = PackageEntity.builder().id(5L).status(PackageStatus.PAID).build();
        when(packageRepository.getByIdOrThrow(5L)).thenReturn(entity);
        when(packageRepository.existsByLabelCode(anyString())).thenReturn(true, false, false);
        when(packageRepository.saveAndFlush(any(PackageEntity.class)))
                .thenThrow(new DataIntegrityViolationException("race"))
                .thenAnswer(inv -> inv.getArgument(0));

        String code = labelGenerationService.generateShippingLabel(5L);

        assertThat(code).matches("\\d{12}");
        assertThat(entity.getLabelCode()).isEqualTo(code);
        verify(packageRepository, times(2)).saveAndFlush(entity);
    }

    @Test
    void shouldBeIdempotentWhenLabelAlreadyExists() {
        PackageEntity entity = PackageEntity.builder()
                .id(5L)
                .labelCode("123456789012")
                .status(PackageStatus.PAID)
                .build();
        when(packageRepository.getByIdOrThrow(5L)).thenReturn(entity);

        String code = labelGenerationService.generateShippingLabel(5L);

        assertThat(code).isEqualTo("123456789012");
        verify(packageRepository, never()).saveAndFlush(any());
    }
}
