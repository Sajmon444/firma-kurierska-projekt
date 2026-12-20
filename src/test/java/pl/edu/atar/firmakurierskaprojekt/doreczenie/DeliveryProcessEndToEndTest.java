package pl.edu.atar.firmakurierskaprojekt.doreczenie;

import io.camunda.client.CamundaClient;
import io.camunda.client.api.CamundaFuture;
import io.camunda.client.api.command.CancelProcessInstanceCommandStep1;
import io.camunda.client.api.command.CreateProcessInstanceCommandStep1;
import io.camunda.client.api.response.ActivatedJob;
import io.camunda.client.api.response.CancelProcessInstanceResponse;
import io.camunda.client.api.response.ProcessInstanceEvent;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.doreczaniedodomu.service.DevHomeDeliveryService;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.doreczaniedodomu.service.HomeDeliveryAttemptResult;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.generowanieetykiety.worker.LabelGenerationWorker;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.jpa.CourierEntity;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.jpa.CourierRepository;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.jpa.PackageEntity;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.jpa.PackageRepository;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.nadaniepaczki.service.PackageDispatchService;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.nadaniepaczki.worker.PackageParametersAndPaymentWorker;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.odbiorpaczki.service.DevCourierPickupService;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.optymalizacjatras.worker.RouteOptimizationWorker;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.rejestracjanadania.worker.ShipmentRegistrationWorker;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.skanowanietrasy.worker.RouteScanningWorker;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.umieszczeniepaczki.service.DevPackagePlacementService;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.zmianastatusuwydana.worker.ReleaseStatusWorker;

import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicLong;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Testy End-to-End całego zaimplementowanego systemu od nadania paczki aż do
 * {@code ServiceTask_ZmianaStatusuWydana}, które kończy zaimplementowaną część procesu.
 */
@Tag("dev")
@SpringBootTest(properties = "camunda.client.enabled=false")
class DeliveryProcessEndToEndTest {

    @Autowired
    private PackageDispatchService packageDispatchService;

    @Autowired
    private PackageRepository packageRepository;

    @Autowired
    private CourierRepository courierRepository;

    @Autowired
    private PackageParametersAndPaymentWorker paymentWorker;

    @Autowired
    private LabelGenerationWorker labelWorker;

    @Autowired
    private ShipmentRegistrationWorker registrationWorker;

    @Autowired
    private RouteScanningWorker scanningWorker;

    @Autowired
    private RouteOptimizationWorker optimizationWorker;

    @Autowired
    private ReleaseStatusWorker releaseStatusWorker;

    @MockitoSpyBean
    private DevPackagePlacementService devPackagePlacementService;

    @MockitoSpyBean
    private DevCourierPickupService devCourierPickupService;

    @MockitoSpyBean
    private DevHomeDeliveryService devHomeDeliveryService;

    @MockitoBean
    private CamundaClient camundaClient;

    private final AtomicLong instanceKeySeq = new AtomicLong(1000L);

    @BeforeEach
    @SuppressWarnings("unchecked")
    void setUp() {
        packageRepository.deleteAll();
        courierRepository.deleteAll();

        var step1 = mock(CreateProcessInstanceCommandStep1.class);
        var step2 = mock(CreateProcessInstanceCommandStep1.CreateProcessInstanceCommandStep2.class);
        var step3 = mock(CreateProcessInstanceCommandStep1.CreateProcessInstanceCommandStep3.class);
        var createFuture = mock(CamundaFuture.class);
        var event = mock(ProcessInstanceEvent.class);

        when(camundaClient.newCreateInstanceCommand()).thenReturn(step1);
        when(step1.bpmnProcessId(anyString())).thenReturn(step2);
        when(step2.latestVersion()).thenReturn(step3);
        when(step3.variables(anyMap())).thenReturn(step3);
        when(step3.send()).thenReturn(createFuture);
        when(createFuture.join()).thenReturn(event);
        when(event.getProcessInstanceKey()).thenAnswer(inv -> instanceKeySeq.incrementAndGet());

        CancelProcessInstanceCommandStep1 cancelStep = mock(CancelProcessInstanceCommandStep1.class);
        CamundaFuture<CancelProcessInstanceResponse> cancelFuture = mock(CamundaFuture.class);
        when(camundaClient.newCancelInstanceCommand(anyLong())).thenReturn(cancelStep);
        when(cancelStep.send()).thenReturn(cancelFuture);
    }

    @Test
    void shouldCompleteProcessAtZmianaStatusuWydanaForHomeDelivery() {
        long instanceKey = packageDispatchService.startDeliveryProcess(
                "test", "Jan Kowalski", "600100200", "jan@example.com",
                "HOME", "Mickiewicza 5", "30-059", "Kraków",
                null, null, "M", 2.0, "Brak"
        );

        PackageEntity pkg = packageRepository.findBySenderLoginOrderByIdDesc("test").getFirst();
        mockPlacementSuccess(pkg.getId());
        mockPickupSuccess(pkg.getId());
        when(devHomeDeliveryService.attemptDelivery(pkg.getId()))
                .thenReturn(new HomeDeliveryAttemptResult(true, false));

        ProcessExecutionResult result = runProcessUntilReleaseTask(pkg.getId(), instanceKey);

        assertThat(result.completedAtReleaseTask()).isTrue();
        assertThat(result.variables())
                .containsEntry("paid", true)
                .containsEntry("registered", true)
                .containsEntry("pickedUp", true)
                .containsEntry("region", "Małopolska")
                .containsEntry("status", "Wydana do doręczenia")
                .containsEntry("wariant", "DOM");

        PackageEntity updated = packageRepository.findById(pkg.getId()).orElseThrow();
        assertThat(updated.getStatus()).isEqualTo("Wydana do doręczenia");
        assertThat(updated.getLabelCode()).matches("\\d{12}");
        assertThat(updated.getRegion()).isEqualTo("Małopolska");
        assertThat(updated.getRoute()).startsWith("HUB-KRA -> KRA-");
        assertThat(updated.getAssignedCourier()).isNotBlank();
        assertThat(updated.getDeliveryOrder()).isEqualTo(1);
        verify(camundaClient, never()).newCancelInstanceCommand(anyLong());
    }

    @Test
    void shouldCompleteProcessAtZmianaStatusuWydanaForLockerDelivery() {
        long instanceKey = packageDispatchService.startDeliveryProcess(
                "test", "Anna Nowak", "700800900", "anna@example.com",
                "LOCKER", null, null, null,
                "WAW123M", "Warszawa", "S", 1.2, null
        );

        PackageEntity pkg = packageRepository.findBySenderLoginOrderByIdDesc("test").getFirst();
        mockPlacementSuccess(pkg.getId());
        mockPickupSuccess(pkg.getId());
        when(devHomeDeliveryService.attemptDelivery(pkg.getId()))
                .thenReturn(new HomeDeliveryAttemptResult(true, false));

        ProcessExecutionResult result = runProcessUntilReleaseTask(pkg.getId(), instanceKey);

        assertThat(result.completedAtReleaseTask()).isTrue();
        assertThat(result.variables())
                .containsEntry("region", "Mazowsze")
                .containsEntry("status", "Wydana do doręczenia")
                .containsEntry("wariant", "SKRYTKA");

        PackageEntity updated = packageRepository.findById(pkg.getId()).orElseThrow();
        assertThat(updated.getStatus()).isEqualTo("Wydana do doręczenia");
        assertThat(updated.getRegion()).isEqualTo("Mazowsze");
        assertThat(updated.getRoute()).startsWith("HUB-WAW -> WAR-");
    }

    @Test
    void shouldCancelProcessWhenPlacementExceeds72Hours() {
        long instanceKey = packageDispatchService.startDeliveryProcess(
                "test", "Piotr Zieliński", "500111222", null,
                "HOME", "Długa 1", "50-001", "Wrocław",
                null, null, "L", 8.0, null
        );

        PackageEntity pkg = packageRepository.findBySenderLoginOrderByIdDesc("test").getFirst();
        doAnswer(inv -> {
            PackageEntity entity = packageRepository.findById(pkg.getId()).orElseThrow();
            entity.setStatus("Anulowana");
            packageRepository.save(entity);
            return false;
        }).when(devPackagePlacementService).confirmPackagePlaced(pkg.getId());

        ProcessExecutionResult result = runProcessUntilReleaseTask(pkg.getId(), instanceKey);

        assertThat(result.completedAtReleaseTask()).isFalse();
        assertThat(result.stoppedAtTask()).isEqualTo("ServiceTask_RejestracjaNadania");
        assertThat(result.variables()).containsEntry("registered", false);

        PackageEntity updated = packageRepository.findById(pkg.getId()).orElseThrow();
        assertThat(updated.getStatus()).isEqualTo("Anulowana");
        verify(camundaClient).newCancelInstanceCommand(instanceKey);
    }

    @Test
    void shouldCancelProcessWhenCourierPickupExceedsDeadline() {
        long instanceKey = packageDispatchService.startDeliveryProcess(
                "test", "Katarzyna Wiśniewska", "500333444", null,
                "HOME", "Główna 12", "60-001", "Poznań",
                null, null, "S", 0.5, null
        );

        PackageEntity pkg = packageRepository.findBySenderLoginOrderByIdDesc("test").getFirst();
        mockPlacementSuccess(pkg.getId());
        doAnswer(inv -> {
            PackageEntity entity = packageRepository.findById(pkg.getId()).orElseThrow();
            entity.setStatus("Nieodebrana w terminie");
            packageRepository.save(entity);
            return false;
        }).when(devCourierPickupService).pickupPackage(pkg.getId());

        ProcessExecutionResult result = runProcessUntilReleaseTask(pkg.getId(), instanceKey);

        assertThat(result.completedAtReleaseTask()).isFalse();
        assertThat(result.stoppedAtTask()).isEqualTo("ServiceTask_SkanowanieIWyznaczanieTrasy");
        assertThat(result.variables()).containsEntry("pickedUp", false);

        PackageEntity updated = packageRepository.findById(pkg.getId()).orElseThrow();
        assertThat(updated.getStatus()).isEqualTo("Nieodebrana w terminie");
        verify(camundaClient).newCancelInstanceCommand(instanceKey);
    }

    @Test
    void shouldHandleMultiplePackagesAndFailWhenAllRegionCouriersAreFull() {
        courierRepository.save(CourierEntity.builder()
                .name("Kurier-ŚLĄ-01")
                .region("Śląsk")
                .maxCapacity(100)
                .currentLoad(99)
                .build());

        long key1 = packageDispatchService.startDeliveryProcess(
                "test", "Odbiorca 1", "600000001", null,
                "HOME", "Katowicka 1", "40-001", "Katowice",
                null, null, "M", 3.0, null
        );
        long key2 = packageDispatchService.startDeliveryProcess(
                "test", "Odbiorca 2", "600000002", null,
                "HOME", "Katowicka 2", "40-002", "Katowice",
                null, null, "M", 4.0, null
        );

        List<PackageEntity> packages = packageRepository.findBySenderLoginOrderByIdDesc("test");
        PackageEntity pkg1 = packages.get(1);
        PackageEntity pkg2 = packages.get(0);

        mockPlacementSuccess(pkg1.getId());
        mockPickupSuccess(pkg1.getId());
        mockPlacementSuccess(pkg2.getId());
        mockPickupSuccess(pkg2.getId());

        ProcessExecutionResult res1 = runProcessUntilReleaseTask(pkg1.getId(), key1);
        assertThat(res1.completedAtReleaseTask()).isTrue();
        assertThat(res1.variables()).containsEntry("courier", "Kurier-ŚLĄ-01");

        CourierEntity courierAfterFirst = courierRepository.findByRegion("Śląsk").getFirst();
        assertThat(courierAfterFirst.getCurrentLoad()).isEqualTo(100);

        // Druga paczka w tym samym regionie nie ma już wolnego kuriera
        assertThatThrownBy(() -> runProcessUntilReleaseTask(pkg2.getId(), key2))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("Brak wolnych kurierów w regionie: Śląsk");
    }

    @Test
    void shouldMaintainConsistentStateWithRealRandomDevSimulations() {
        long instanceKey = packageDispatchService.startDeliveryProcess(
                "test", "Losowy Odbiorca", "600999888", null,
                "HOME", "Testowa 1", "80-001", "Gdańsk",
                null, null, "M", 1.8, null
        );

        PackageEntity pkg = packageRepository.findBySenderLoginOrderByIdDesc("test").getFirst();
        ProcessExecutionResult result = runProcessUntilReleaseTask(pkg.getId(), instanceKey);
        PackageEntity finalState = packageRepository.findById(pkg.getId()).orElseThrow();

        if (result.completedAtReleaseTask()) {
            assertThat(finalState.getStatus())
                    .isIn("Wydana do doręczenia", "Awizowana (ponowna próba)", "Niedostarczona (zwrot)");
            assertThat(finalState.getRegion()).isEqualTo("Pomorze");
            assertThat(result.variables()).containsEntry("wariant", "DOM");
        } else if ("ServiceTask_RejestracjaNadania".equals(result.stoppedAtTask())) {
            assertThat(finalState.getStatus()).isEqualTo("Anulowana");
            verify(camundaClient).newCancelInstanceCommand(instanceKey);
        } else {
            assertThat(result.stoppedAtTask()).isEqualTo("ServiceTask_SkanowanieIWyznaczanieTrasy");
            assertThat(finalState.getStatus()).isEqualTo("Nieodebrana w terminie");
            verify(camundaClient).newCancelInstanceCommand(instanceKey);
        }
    }

    private void mockPlacementSuccess(Long packageId) {
        doAnswer(inv -> {
            PackageEntity entity = packageRepository.findById(packageId).orElseThrow();
            entity.setStatus("Umieszczona w punkcie");
            entity.setPlacedAt(Instant.now());
            packageRepository.save(entity);
            return true;
        }).when(devPackagePlacementService).confirmPackagePlaced(packageId);
    }

    private void mockPickupSuccess(Long packageId) {
        doAnswer(inv -> {
            PackageEntity entity = packageRepository.findById(packageId).orElseThrow();
            entity.setStatus("Odebrana przez kuriera");
            packageRepository.save(entity);
            return true;
        }).when(devCourierPickupService).pickupPackage(packageId);
    }

    private ProcessExecutionResult runProcessUntilReleaseTask(Long packageId, long instanceKey) {
        Map<String, Object> vars = new HashMap<>();
        vars.put("packageId", packageId);

        ActivatedJob job = mock(ActivatedJob.class);
        when(job.getProcessInstanceKey()).thenReturn(instanceKey);

        vars.putAll(paymentWorker.handleParametersAndPayment(packageId));
        vars.putAll(labelWorker.handleLabelGeneration(packageId));

        Map<String, Object> regVars = registrationWorker.handleShipmentRegistration(job, packageId);
        vars.putAll(regVars);
        if (!Boolean.TRUE.equals(regVars.get("registered"))) {
            return new ProcessExecutionResult(false, "ServiceTask_RejestracjaNadania", vars);
        }

        Map<String, Object> scanVars = scanningWorker.handleRouteScanning(job, packageId);
        vars.putAll(scanVars);
        if (!Boolean.TRUE.equals(scanVars.get("pickedUp"))) {
            return new ProcessExecutionResult(false, "ServiceTask_SkanowanieIWyznaczanieTrasy", vars);
        }

        vars.putAll(optimizationWorker.handleRouteOptimization(packageId));
        vars.putAll(releaseStatusWorker.handleStatusRelease(packageId));

        return new ProcessExecutionResult(true, "ServiceTask_ZmianaStatusuWydana", vars);
    }

    private record ProcessExecutionResult(
            boolean completedAtReleaseTask,
            String stoppedAtTask,
            Map<String, Object> variables
    ) {
    }
}
