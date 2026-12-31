package pl.edu.atar.firmakurierskaprojekt.exceptionhandling.rozpoczecieobslugi.service;

import io.camunda.client.CamundaClient;
import io.camunda.client.api.CamundaFuture;
import io.camunda.client.api.command.PublishMessageCommandStep1;
import io.camunda.client.api.response.PublishMessageResponse;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import pl.edu.atar.firmakurierskaprojekt.CamundaTestStubs;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.jpa.PackageEntity;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.jpa.PackageRepository;
import pl.edu.atar.firmakurierskaprojekt.exceptionhandling.jpa.DeliveryExceptionEntity;
import pl.edu.atar.firmakurierskaprojekt.exceptionhandling.jpa.DeliveryExceptionRepository;
import pl.edu.atar.firmakurierskaprojekt.exceptionhandling.jpa.DeliveryExceptionStatus;
import pl.edu.atar.firmakurierskaprojekt.exceptionhandling.rozpoczecieobslugi.dto.ExceptionHandlingStartRequest;
import pl.edu.atar.firmakurierskaprojekt.userregistration.jpa.User;
import pl.edu.atar.firmakurierskaprojekt.userregistration.jpa.UserRepository;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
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

    @Mock
    private PackageRepository packageRepository;

    @Mock
    private UserRepository userRepository;

    private final Clock fixedClock = Clock.fixed(Instant.parse("2026-12-27T13:30:00Z"), ZoneId.of("Europe/Warsaw"));

    private ExceptionHandlingStartService service;

    @BeforeEach
    void setUp() {
        service = new ExceptionHandlingStartService(
                camundaClient,
                deliveryExceptionRepository,
                packageRepository,
                userRepository,
                fixedClock
        );
    }

    @Test
    @SuppressWarnings("unchecked")
    void shouldPersistExceptionAndStartProcessWithReasonCode() {
        var step3 = CamundaTestStubs.stubCreateInstance(camundaClient, () -> 654321L);

        when(packageRepository.getByIdOrThrow(42L)).thenReturn(PackageEntity.builder()
                .id(42L)
                .senderLogin("nadawca1")
                .assignedCourier("kurier1")
                .build());
        when(deliveryExceptionRepository.existsByPackageIdAndStatusIn(eq(42L), any())).thenReturn(false);
        when(deliveryExceptionRepository.save(any(DeliveryExceptionEntity.class))).thenAnswer(inv -> {
            DeliveryExceptionEntity entity = inv.getArgument(0);
            entity.setId(11L);
            return entity;
        });

        ExceptionHandlingStartRequest request = new ExceptionHandlingStartRequest(42L, "  odbiOrca_nieobecny  ");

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
                .containsEntry("nadawca", "nadawca1")
                .containsEntry("kod_przyczyny", "ODBIORCA_NIEOBECNY");

        verify(deliveryExceptionRepository).updateProcessInstanceKey(11L, 654321L);
    }

    @Test
    @SuppressWarnings("unchecked")
    void shouldStartProcessWithoutOptionalReasonCodeForCourierAndDefaultReasonForSystem() {
        var step3 = CamundaTestStubs.stubCreateInstance(camundaClient, () -> 777L);

        when(packageRepository.getByIdOrThrow(55L)).thenReturn(PackageEntity.builder()
                .id(55L)
                .senderLogin("nadawca2")
                .assignedCourier("kurier1")
                .build());
        when(deliveryExceptionRepository.existsByPackageIdAndStatusIn(eq(55L), any())).thenReturn(false);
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
                .containsEntry("nadawca", "nadawca2")
                .doesNotContainKey("kod_przyczyny");

        service.startExceptionHandling("SYSTEM_DORECZENIE", new ExceptionHandlingStartRequest(55L, null));
        verify(step3, org.mockito.Mockito.times(2)).variables(varsCaptor.capture());
        assertThat(varsCaptor.getAllValues().getLast()).containsEntry("kod_przyczyny", "NIEOBECNY");
    }

    @Test
    void shouldPreventIdorDuplicateActiveExceptionAndPublishPudoPickupMessage() {
        PackageEntity pkg = PackageEntity.builder()
                .id(42L)
                .senderLogin("nadawca1")
                .recipientPhone("600700800")
                .assignedCourier("kurier1")
                .pickupCode("123456")
                .build();
        when(packageRepository.getByIdOrThrow(42L)).thenReturn(pkg);
        when(userRepository.findByLogin("intruz")).thenReturn(Optional.of(
                User.builder().login("intruz").phone("000000000").password("h").build()
        ));
        when(userRepository.findByLogin("odbiorca1")).thenReturn(Optional.of(
                User.builder().login("odbiorca1").phone("600700800").password("h").build()
        ));

        assertThatThrownBy(() -> service.startExceptionHandling("intruz", new ExceptionHandlingStartRequest(42L, "PRZEKIEROWANIE")))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Brak uprawnień");

        assertThatThrownBy(() -> service.getExceptionsForPackage(42L, "intruz"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Brak uprawnień");

        when(deliveryExceptionRepository.existsByPackageIdAndStatusIn(eq(42L), any())).thenReturn(true);
        assertThatThrownBy(() -> service.startExceptionHandling("kurier1", new ExceptionHandlingStartRequest(42L, "NIEOBECNY")))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("trwa już aktywna obsługa wyjątku");

        DeliveryExceptionEntity redirected = DeliveryExceptionEntity.builder()
                .id(33L)
                .packageId(42L)
                .status(DeliveryExceptionStatus.REDIRECTED)
                .build();
        when(deliveryExceptionRepository.resolveOrThrow(null, 42L)).thenReturn(redirected);

        assertThatThrownBy(() -> service.confirmPudoPickup(42L, "999999", "odbiorca1"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Nieprawidłowy kod PIN");

        PublishMessageCommandStep1 step1 = mock(PublishMessageCommandStep1.class);
        PublishMessageCommandStep1.PublishMessageCommandStep2 step2 = mock(PublishMessageCommandStep1.PublishMessageCommandStep2.class);
        PublishMessageCommandStep1.PublishMessageCommandStep3 pubStep3 = mock(PublishMessageCommandStep1.PublishMessageCommandStep3.class);
        @SuppressWarnings("unchecked")
        CamundaFuture<PublishMessageResponse> future = mock(CamundaFuture.class);
        when(camundaClient.newPublishMessageCommand()).thenReturn(step1);
        when(step1.messageName("Message_Odebrano")).thenReturn(step2);
        when(step2.correlationKey("42")).thenReturn(pubStep3);
        when(pubStep3.variables(anyMap())).thenReturn(pubStep3);
        when(pubStep3.send()).thenReturn(future);
        when(future.join()).thenReturn(mock(PublishMessageResponse.class));

        service.confirmPudoPickup(42L, "123456", "odbiorca1");
        verify(step2).correlationKey("42");
    }

    @Test
    void shouldCompensateWhenCamundaStartFails() {
        CamundaTestStubs.stubCreateInstance(camundaClient, () -> {
            throw new RuntimeException("Camunda unavailable");
        });

        when(packageRepository.getByIdOrThrow(42L)).thenReturn(PackageEntity.builder()
                .id(42L)
                .senderLogin("nadawca1")
                .assignedCourier("kurier1")
                .build());
        when(deliveryExceptionRepository.existsByPackageIdAndStatusIn(eq(42L), any())).thenReturn(false);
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
        assertThatThrownBy(() -> service.startExceptionHandling("kurier1", new ExceptionHandlingStartRequest(null, "NIEOBECNY")))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> service.startExceptionHandling("kurier1", new ExceptionHandlingStartRequest(0L, "NIEOBECNY")))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> service.startExceptionHandling(" ", new ExceptionHandlingStartRequest(1L, "NIEOBECNY")))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> service.startExceptionHandling("kurier1", new ExceptionHandlingStartRequest(1L, "NIEZNANY_KOD")))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> service.startExceptionHandling("kurier1", new ExceptionHandlingStartRequest(1L, "A".repeat(101))))
                .isInstanceOf(IllegalArgumentException.class);

        verify(deliveryExceptionRepository, never()).save(any());
    }
}
