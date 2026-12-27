package pl.edu.atar.firmakurierskaprojekt.exceptionhandling.rozpoczecieobslugi.service;

import io.camunda.client.CamundaClient;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import pl.edu.atar.firmakurierskaprojekt.CamundaTestStubs;
import pl.edu.atar.firmakurierskaprojekt.exceptionhandling.jpa.DeliveryExceptionEntity;
import pl.edu.atar.firmakurierskaprojekt.exceptionhandling.jpa.DeliveryExceptionRepository;
import pl.edu.atar.firmakurierskaprojekt.exceptionhandling.jpa.DeliveryExceptionStatus;
import pl.edu.atar.firmakurierskaprojekt.exceptionhandling.rozpoczecieobslugi.dto.ExceptionHandlingStartRequest;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Testy jednostkowe serwisu {@link ExceptionHandlingStartService}.
 *
 * @author Szymon Pawełczek
 */
@Tag("common")
@ExtendWith(MockitoExtension.class)
class ExceptionHandlingStartServiceTest {

    @Mock
    private CamundaClient camundaClient;

    @Mock
    private DeliveryExceptionRepository deliveryExceptionRepository;

    private final Clock fixedClock = Clock.fixed(Instant.parse("2026-12-27T13:30:00Z"), ZoneId.of("Europe/Warsaw"));

    private ExceptionHandlingStartService service;

    @BeforeEach
    void setUp() {
        service = new ExceptionHandlingStartService(camundaClient, deliveryExceptionRepository, fixedClock);
    }

    @Test
    @SuppressWarnings("unchecked")
    void shouldPersistExceptionAndStartProcessWithReasonCode() {
        var step3 = CamundaTestStubs.stubCreateInstance(camundaClient, () -> 654321L);

        when(deliveryExceptionRepository.save(any(DeliveryExceptionEntity.class))).thenAnswer(inv -> {
            DeliveryExceptionEntity entity = inv.getArgument(0);
            entity.setId(11L);
            return entity;
        });

        ExceptionHandlingStartRequest request = new ExceptionHandlingStartRequest(42L, "  ODBIORCA_NIEOBECNY  ");

        long instanceKey = service.startExceptionHandling(" kurier1 ", request);

        assertThat(instanceKey).isEqualTo(654321L);

        ArgumentCaptor<DeliveryExceptionEntity> savedCaptor = ArgumentCaptor.forClass(DeliveryExceptionEntity.class);
        verify(deliveryExceptionRepository).save(savedCaptor.capture());
        assertThat(savedCaptor.getValue().getPackageId()).isEqualTo(42L);
        assertThat(savedCaptor.getValue().getReportedByLogin()).isEqualTo("kurier1");
        assertThat(savedCaptor.getValue().getReasonCode()).isEqualTo("ODBIORCA_NIEOBECNY");
        assertThat(savedCaptor.getValue().getStatus()).isEqualTo(DeliveryExceptionStatus.REPORTED);

        ArgumentCaptor<Map<String, Object>> varsCaptor = ArgumentCaptor.forClass(Map.class);
        verify(step3).variables(varsCaptor.capture());
        assertThat(varsCaptor.getValue())
                .containsEntry("exceptionId", 11L)
                .containsEntry("id_paczki", 42L)
                .containsEntry("reportedByLogin", "kurier1")
                .containsEntry("kod_przyczyny", "ODBIORCA_NIEOBECNY");

        verify(deliveryExceptionRepository).updateProcessInstanceKey(11L, 654321L);
    }

    @Test
    @SuppressWarnings("unchecked")
    void shouldStartProcessWithoutOptionalReasonCode() {
        var step3 = CamundaTestStubs.stubCreateInstance(camundaClient, () -> 777L);

        when(deliveryExceptionRepository.save(any(DeliveryExceptionEntity.class))).thenAnswer(inv -> {
            DeliveryExceptionEntity entity = inv.getArgument(0);
            entity.setId(12L);
            return entity;
        });

        long instanceKey = service.startExceptionHandling("kurier1", new ExceptionHandlingStartRequest(55L, "   "));

        assertThat(instanceKey).isEqualTo(777L);

        ArgumentCaptor<Map<String, Object>> varsCaptor = ArgumentCaptor.forClass(Map.class);
        verify(step3).variables(varsCaptor.capture());
        assertThat(varsCaptor.getValue())
                .containsEntry("exceptionId", 12L)
                .containsEntry("id_paczki", 55L)
                .containsEntry("reportedByLogin", "kurier1")
                .doesNotContainKey("kod_przyczyny");
    }

    @Test
    void shouldCompensateWhenCamundaStartFails() {
        CamundaTestStubs.stubCreateInstance(camundaClient, () -> {
            throw new RuntimeException("Camunda unavailable");
        });

        when(deliveryExceptionRepository.save(any(DeliveryExceptionEntity.class))).thenAnswer(inv -> {
            DeliveryExceptionEntity entity = inv.getArgument(0);
            entity.setId(9L);
            return entity;
        });

        ExceptionHandlingStartRequest request = new ExceptionHandlingStartRequest(42L, "BRAK_DOSTEPU");

        assertThatThrownBy(() -> service.startExceptionHandling("kurier1", request))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("Nie udało się uruchomić procesu obsługi wyjątku");

        verify(deliveryExceptionRepository).deleteById(9L);
        verify(deliveryExceptionRepository, never()).updateProcessInstanceKey(any(), any());
    }

    @Test
    void shouldRejectInvalidRequestWithoutSaving() {
        assertThatThrownBy(() -> service.startExceptionHandling("kurier1", null))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> service.startExceptionHandling("kurier1", new ExceptionHandlingStartRequest(null, "ERR")))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> service.startExceptionHandling("kurier1", new ExceptionHandlingStartRequest(0L, "ERR")))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> service.startExceptionHandling(" ", new ExceptionHandlingStartRequest(1L, "ERR")))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> service.startExceptionHandling("kurier1", new ExceptionHandlingStartRequest(1L, "A".repeat(101))))
                .isInstanceOf(IllegalArgumentException.class);

        verify(deliveryExceptionRepository, never()).save(any());
    }
}
