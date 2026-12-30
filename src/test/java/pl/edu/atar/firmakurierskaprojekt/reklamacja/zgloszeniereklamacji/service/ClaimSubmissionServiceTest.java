package pl.edu.atar.firmakurierskaprojekt.reklamacja.zgloszeniereklamacji.service;

import io.camunda.client.CamundaClient;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import pl.edu.atar.firmakurierskaprojekt.CamundaTestStubs;
import pl.edu.atar.firmakurierskaprojekt.reklamacja.jpa.ClaimEntity;
import pl.edu.atar.firmakurierskaprojekt.reklamacja.jpa.ClaimRepository;
import pl.edu.atar.firmakurierskaprojekt.reklamacja.jpa.ClaimStatus;
import pl.edu.atar.firmakurierskaprojekt.reklamacja.zgloszeniereklamacji.dto.ClaimSubmissionRequest;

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
 * @author Szymon Pawełczyk
 */
@Tag("common")
@ExtendWith(MockitoExtension.class)
class ClaimSubmissionServiceTest {

    @Mock
    private CamundaClient camundaClient;

    @Mock
    private ClaimRepository claimRepository;

    private final Clock fixedClock = Clock.fixed(Instant.parse("2026-12-27T13:30:00Z"), ZoneId.of("Europe/Warsaw"));

    private ClaimSubmissionService claimSubmissionService;

    @BeforeEach
    void setUp() {
        claimSubmissionService = new ClaimSubmissionService(camundaClient, claimRepository, fixedClock);
    }

    @Test
    @SuppressWarnings("unchecked")
    void shouldPersistClaimAndStartProcessClaims() {
        var step3 = CamundaTestStubs.stubCreateInstance(camundaClient, () -> 123456L);

        when(claimRepository.save(any(ClaimEntity.class))).thenAnswer(inv -> {
            ClaimEntity entity = inv.getArgument(0);
            entity.setId(7L);
            return entity;
        });

        ClaimSubmissionRequest request = new ClaimSubmissionRequest(42L, "Uszkodzone opakowanie przesyłki");

        long instanceKey = claimSubmissionService.startClaimProcess(" klient ", request);

        assertThat(instanceKey).isEqualTo(123456L);

        ArgumentCaptor<ClaimEntity> savedCaptor = ArgumentCaptor.forClass(ClaimEntity.class);
        verify(claimRepository).save(savedCaptor.capture());
        assertThat(savedCaptor.getValue().getPackageId()).isEqualTo(42L);
        assertThat(savedCaptor.getValue().getClaimantLogin()).isEqualTo("klient");
        assertThat(savedCaptor.getValue().getDescription()).isEqualTo("Uszkodzone opakowanie przesyłki");
        assertThat(savedCaptor.getValue().getStatus()).isEqualTo(ClaimStatus.SUBMITTED);

        ArgumentCaptor<Map<String, Object>> varsCaptor = ArgumentCaptor.forClass(Map.class);
        verify(step3).variables(varsCaptor.capture());
        assertThat(varsCaptor.getValue())
                .containsEntry("claimId", 7L)
                .containsEntry("packageId", 42L)
                .containsEntry("claimantLogin", "klient")
                .containsEntry("description", "Uszkodzone opakowanie przesyłki");

        verify(claimRepository).updateProcessInstanceKey(7L, 123456L);
    }

    @Test
    void shouldCompensateWhenCamundaStartFails() {
        CamundaTestStubs.stubCreateInstance(camundaClient, () -> {
            throw new RuntimeException("Camunda unavailable");
        });

        when(claimRepository.save(any(ClaimEntity.class))).thenAnswer(inv -> {
            ClaimEntity entity = inv.getArgument(0);
            entity.setId(9L);
            return entity;
        });

        ClaimSubmissionRequest request = new ClaimSubmissionRequest(42L, "Brak zawartości");

        assertThatThrownBy(() -> claimSubmissionService.startClaimProcess("klient", request))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("Nie udało się uruchomić procesu reklamacji");

        verify(claimRepository).deleteById(9L);
        verify(claimRepository, never()).updateProcessInstanceKey(any(), any());
    }

    @Test
    void shouldRejectInvalidRequestWithoutSaving() {
        assertThatThrownBy(() -> claimSubmissionService.startClaimProcess("klient", new ClaimSubmissionRequest(null, "Opis")))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> claimSubmissionService.startClaimProcess("klient", new ClaimSubmissionRequest(1L, "  ")))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> claimSubmissionService.startClaimProcess(" ", new ClaimSubmissionRequest(1L, "Opis")))
                .isInstanceOf(IllegalArgumentException.class);

        verify(claimRepository, never()).save(any());
    }
}
