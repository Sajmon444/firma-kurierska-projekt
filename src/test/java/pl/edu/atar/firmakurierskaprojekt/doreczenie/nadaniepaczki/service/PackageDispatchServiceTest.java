package pl.edu.atar.firmakurierskaprojekt.doreczenie.nadaniepaczki.service;

import io.camunda.client.CamundaClient;
import io.camunda.client.api.CamundaFuture;
import io.camunda.client.api.command.CreateProcessInstanceCommandStep1;
import io.camunda.client.api.response.ProcessInstanceEvent;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.jpa.PackageEntity;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.jpa.PackageRepository;
import pl.edu.atar.firmakurierskaprojekt.userregistration.jpa.User;
import pl.edu.atar.firmakurierskaprojekt.userregistration.jpa.UserRepository;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@Tag("common")
@ExtendWith(MockitoExtension.class)
class PackageDispatchServiceTest {

    @Mock
    private CamundaClient camundaClient;

    @Mock
    private PackageRepository packageRepository;

    @Mock
    private UserRepository userRepository;

    @InjectMocks
    private PackageDispatchService packageDispatchService;

    @Test
    @SuppressWarnings("unchecked")
    void shouldStartDeliveryProcessAndPersistPackageWithInstanceKey() {
        var step1 = mock(CreateProcessInstanceCommandStep1.class);
        var step2 = mock(CreateProcessInstanceCommandStep1.CreateProcessInstanceCommandStep2.class);
        var step3 = mock(CreateProcessInstanceCommandStep1.CreateProcessInstanceCommandStep3.class);
        var future = mock(CamundaFuture.class);
        var event = mock(ProcessInstanceEvent.class);

        when(camundaClient.newCreateInstanceCommand()).thenReturn(step1);
        when(step1.bpmnProcessId("doreczenie_przesylki")).thenReturn(step2);
        when(step2.latestVersion()).thenReturn(step3);
        when(step3.variables(anyMap())).thenReturn(step3);
        when(step3.send()).thenReturn(future);
        when(future.join()).thenReturn(event);
        when(event.getProcessInstanceKey()).thenReturn(987654L);

        when(packageRepository.save(any(PackageEntity.class))).thenAnswer(inv -> {
            PackageEntity entity = inv.getArgument(0);
            if (entity.getId() == null) {
                entity.setId(42L);
            }
            return entity;
        });

        long instanceKey = packageDispatchService.startDeliveryProcess(
                " nadawca ",
                "Anna Nowak",
                "600700800",
                "anna@example.com",
                "HOME",
                "Floriańska 10",
                "31-021",
                "Kraków",
                null,
                null,
                "M",
                2.5,
                "Ostrożnie"
        );

        assertThat(instanceKey).isEqualTo(987654L);

        ArgumentCaptor<Map<String, Object>> varsCaptor = ArgumentCaptor.forClass(Map.class);
        verify(step3).variables(varsCaptor.capture());
        assertThat(varsCaptor.getValue())
                .containsEntry("packageId", 42L)
                .containsEntry("senderLogin", "nadawca")
                .containsEntry("deliveryType", "HOME")
                .containsEntry("city", "Kraków")
                .containsEntry("weight", 2.5);

        ArgumentCaptor<PackageEntity> pkgCaptor = ArgumentCaptor.forClass(PackageEntity.class);
        verify(packageRepository, times(2)).save(pkgCaptor.capture());
        assertThat(pkgCaptor.getValue().getProcessInstanceKey()).isEqualTo(987654L);
        assertThat(pkgCaptor.getValue().getStatus()).isEqualTo("Zarejestrowana");
    }

    @Test
    void shouldConfirmParametersAndPayment() {
        PackageEntity entity = PackageEntity.builder()
                .id(1L)
                .deliveryType("HOME")
                .weight(1.5)
                .status("Zarejestrowana")
                .build();
        when(packageRepository.findById(1L)).thenReturn(Optional.of(entity));

        packageDispatchService.confirmParametersAndPayment(1L);

        assertThat(entity.getStatus()).isEqualTo("Opłacona");
        verify(packageRepository).save(entity);
    }

    @Test
    void shouldRejectInvalidPackageOnPaymentConfirmation() {
        assertThatThrownBy(() -> packageDispatchService.confirmParametersAndPayment(null))
                .isInstanceOf(IllegalArgumentException.class);

        when(packageRepository.findById(99L)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> packageDispatchService.confirmParametersAndPayment(99L))
                .isInstanceOf(IllegalArgumentException.class);

        PackageEntity invalidWeight = PackageEntity.builder()
                .id(2L)
                .deliveryType("HOME")
                .weight(0)
                .build();
        when(packageRepository.findById(2L)).thenReturn(Optional.of(invalidWeight));
        assertThatThrownBy(() -> packageDispatchService.confirmParametersAndPayment(2L))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void shouldReturnSentAndExpectedPackages() {
        PackageEntity sentPkg = PackageEntity.builder().id(10L).senderLogin("jan").build();
        PackageEntity expectedPkg = PackageEntity.builder().id(11L).senderLogin("anna").recipientPhone("111222333").build();
        User user = User.builder().login("jan").phone("111222333").build();

        when(packageRepository.findBySenderLoginOrderByIdDesc("jan")).thenReturn(List.of(sentPkg));
        when(userRepository.findByLogin("jan")).thenReturn(Optional.of(user));
        when(packageRepository.findByRecipientPhoneAndSenderLoginNotOrderByIdDesc("111222333", "jan"))
                .thenReturn(List.of(expectedPkg));

        assertThat(packageDispatchService.getSentPackages(" jan ")).containsExactly(sentPkg);
        assertThat(packageDispatchService.getExpectedPackages(" jan ")).containsExactly(expectedPkg);
        assertThat(packageDispatchService.getSentPackages("  ")).isEmpty();
        assertThat(packageDispatchService.getExpectedPackages(null)).isEmpty();
    }
}
