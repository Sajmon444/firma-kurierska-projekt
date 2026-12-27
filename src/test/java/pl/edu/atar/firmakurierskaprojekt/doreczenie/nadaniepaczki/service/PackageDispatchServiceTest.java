package pl.edu.atar.firmakurierskaprojekt.doreczenie.nadaniepaczki.service;

import io.camunda.client.CamundaClient;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import pl.edu.atar.firmakurierskaprojekt.CamundaTestStubs;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.jpa.DeliveryType;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.jpa.PackageEntity;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.jpa.PackageRepository;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.jpa.PackageSize;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.jpa.PackageStatus;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.nadaniepaczki.dto.PackageDispatchRequest;
import pl.edu.atar.firmakurierskaprojekt.userregistration.jpa.User;
import pl.edu.atar.firmakurierskaprojekt.userregistration.jpa.UserRepository;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * @author Szymon Pawełczyk
 */
@Tag("common")
@ExtendWith(MockitoExtension.class)
class PackageDispatchServiceTest {

    @Mock
    private CamundaClient camundaClient;

    @Mock
    private PackageRepository packageRepository;

    @Mock
    private UserRepository userRepository;

    private final Clock fixedClock = Clock.fixed(Instant.parse("2026-05-10T10:00:00Z"), ZoneId.of("Europe/Warsaw"));

    private PackageDispatchService packageDispatchService;

    @BeforeEach
    void setUp() {
        packageDispatchService = new PackageDispatchService(camundaClient, packageRepository, userRepository, fixedClock);
    }

    @Test
    @SuppressWarnings("unchecked")
    void shouldValidateNormalizeStartDeliveryProcessAndPersistPackageWithInstanceKey() {
        var step3 = CamundaTestStubs.stubCreateInstance(camundaClient, () -> 987654L);

        when(packageRepository.save(any(PackageEntity.class))).thenAnswer(inv -> {
            PackageEntity entity = inv.getArgument(0);
            entity.setId(42L);
            return entity;
        });

        PackageDispatchRequest req = new PackageDispatchRequest(
                "Anna Nowak", "+48 600-700-800", "anna@example.com",
                "HOME", "Floriańska 10", "31-021", "Kraków",
                null, null, "M", 2.5, "Ostrożnie"
        );

        long instanceKey = packageDispatchService.startDeliveryProcess(" nadawca ", req);

        assertThat(instanceKey).isEqualTo(987654L);

        ArgumentCaptor<Map<String, Object>> varsCaptor = ArgumentCaptor.forClass(Map.class);
        verify(step3).variables(varsCaptor.capture());
        assertThat(varsCaptor.getValue())
                .containsEntry("packageId", 42L)
                .containsEntry("senderLogin", "nadawca")
                .containsEntry("deliveryType", "HOME");

        ArgumentCaptor<PackageEntity> pkgCaptor = ArgumentCaptor.forClass(PackageEntity.class);
        verify(packageRepository).save(pkgCaptor.capture());
        assertThat(pkgCaptor.getValue().getRecipientPhone()).isEqualTo("600700800");
        assertThat(pkgCaptor.getValue().getPackageSize()).isEqualTo(PackageSize.MEDIUM);
        assertThat(pkgCaptor.getValue().getStatus()).isEqualTo(PackageStatus.REGISTERED);
        verify(packageRepository).updateProcessInstanceKey(42L, 987654L);
    }

    @Test
    void shouldRejectInvalidDispatchInputsBeforeSavingOrStartingCamunda() {
        assertThatThrownBy(() -> packageDispatchService.startDeliveryProcess("nadawca",
                new PackageDispatchRequest("Jan", "600700800", null, "HOME", "Rynek 1", "31-001", "Kraków", null, null, "M", -1.0, null)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Waga");

        assertThatThrownBy(() -> packageDispatchService.startDeliveryProcess("nadawca",
                new PackageDispatchRequest("Jan", "600700800", null, "HOME", "Rynek 1", "ZLY-KOD", "Kraków", null, null, "M", 2.0, null)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("00-000");

        assertThatThrownBy(() -> packageDispatchService.startDeliveryProcess("nadawca",
                new PackageDispatchRequest("Jan", "600700800", null, "LOCKER", null, null, null, "", "Kraków", "S", 1.0, null)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("paczkomatu");

        assertThatThrownBy(() -> packageDispatchService.startDeliveryProcess("nadawca",
                new PackageDispatchRequest("Jan", "600700800", null, "DRONE", "Rynek 1", "31-001", "Kraków", null, null, "S", 1.0, null)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Nieobsługiwany sposób dostawy");

        verify(packageRepository, never()).save(any());
        verify(camundaClient, never()).newCreateInstanceCommand();
    }

    @Test
    void shouldCompensateAndDeleteSavedPackageWhenCamundaStartFails() {
        when(packageRepository.save(any(PackageEntity.class))).thenAnswer(inv -> {
            PackageEntity entity = inv.getArgument(0);
            entity.setId(77L);
            return entity;
        });
        when(camundaClient.newCreateInstanceCommand()).thenThrow(new RuntimeException("Zeebe down"));

        PackageDispatchRequest req = new PackageDispatchRequest(
                "Anna Nowak", "600700800", null,
                "HOME", "Floriańska 10", "31-021", "Kraków",
                null, null, "SMALL", 1.0, null
        );

        assertThatThrownBy(() -> packageDispatchService.startDeliveryProcess("nadawca", req))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("Camunda 8");

        verify(packageRepository).deleteById(77L);
    }

    @Test
    void shouldIdempotentlyConfirmParametersAndPayment() {
        PackageEntity entity = PackageEntity.builder()
                .id(1L)
                .deliveryType(DeliveryType.HOME)
                .weight(1.5)
                .status(PackageStatus.REGISTERED)
                .build();
        when(packageRepository.getByIdOrThrow(1L)).thenReturn(entity);

        packageDispatchService.confirmParametersAndPayment(1L);
        assertThat(entity.getStatus()).isEqualTo(PackageStatus.PAID);

        // Ponowne wywołanie (retry) nie cofa późniejszego statusu
        entity.setStatus(PackageStatus.DISPATCHED);
        packageDispatchService.confirmParametersAndPayment(1L);
        assertThat(entity.getStatus()).isEqualTo(PackageStatus.DISPATCHED);
    }

    @Test
    void shouldReturnSentAndExpectedPackages() {
        PackageEntity sentPkg = PackageEntity.builder()
                .id(10L).senderLogin("jan").recipientName("Ewa").recipientPhone("999888777")
                .deliveryType(DeliveryType.HOME).packageSize(PackageSize.SMALL).weight(1.0).status(PackageStatus.REGISTERED)
                .build();
        PackageEntity expectedPkg = PackageEntity.builder()
                .id(11L).senderLogin("anna").recipientName("Jan").recipientPhone("111222333")
                .deliveryType(DeliveryType.LOCKER).packageSize(PackageSize.MEDIUM).weight(2.0).status(PackageStatus.OUT_FOR_DELIVERY)
                .build();
        User user = User.builder().login("jan").phone("111222333").build();

        when(packageRepository.findBySenderLoginOrderByIdDesc("jan")).thenReturn(List.of(sentPkg));
        when(userRepository.findByLogin("jan")).thenReturn(Optional.of(user));
        when(packageRepository.findByRecipientPhoneAndSenderLoginNotOrderByIdDesc("111222333", "jan"))
                .thenReturn(List.of(expectedPkg));

        var summary = packageDispatchService.getUserPackagesSummary(" jan ");
        assertThat(summary.login()).isEqualTo("jan");
        assertThat(summary.sent()).hasSize(1);
        assertThat(summary.expected()).hasSize(1);
        assertThat(packageDispatchService.getSentPackages("  ")).isEmpty();
        assertThat(packageDispatchService.getExpectedPackages(null)).isEmpty();
    }
}
