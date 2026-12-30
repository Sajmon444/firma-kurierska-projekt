package pl.edu.atar.firmakurierskaprojekt.doreczenie;

import io.camunda.client.CamundaClient;
import io.camunda.client.api.response.ActivatedJob;
import io.camunda.client.exception.BpmnError;
import io.camunda.client.exception.JobError;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import pl.edu.atar.firmakurierskaprojekt.CamundaTestStubs;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.generowanieetykiety.worker.LabelGenerationWorker;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.jpa.CourierEntity;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.jpa.CourierRepository;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.jpa.PackageEntity;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.jpa.PackageRepository;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.jpa.PackageStatus;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.nadaniepaczki.dto.PackageDispatchRequest;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.nadaniepaczki.service.PackageDispatchService;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.nadaniepaczki.worker.PackageParametersAndPaymentWorker;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.odbiorpaczki.service.DevCourierPickupService;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.odbiorpaczki.worker.CourierPickupWorker;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.optymalizacjatras.worker.RouteOptimizationWorker;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.rejestracjanadania.worker.ShipmentRegistrationWorker;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.rozladunekimagazyn.worker.WarehouseUnloadingWorker;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.skanowanietrasy.worker.RouteScanningWorker;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.umieszczeniepaczki.service.DevPackagePlacementService;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.umieszczeniepaczki.worker.PackagePlacementWorker;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.zakonczeniedoreczenia.service.DeliveryCompletionService;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.zakonczeniedoreczenia.worker.DeliveryCompletionWorkers;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.zaladunekpaczki.worker.PackageLoadingWorker;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.zmianastatusuwydana.worker.ReleaseStatusWorker;

import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicLong;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * @author Szymon Pawełczyk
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
    private PackagePlacementWorker placementWorker;

    @Autowired
    private ShipmentRegistrationWorker registrationWorker;

    @Autowired
    private CourierPickupWorker pickupWorker;

    @Autowired
    private RouteScanningWorker scanningWorker;

    @Autowired
    private WarehouseUnloadingWorker unloadingWorker;

    @Autowired
    private RouteOptimizationWorker optimizationWorker;

    @Autowired
    private PackageLoadingWorker loadingWorker;

    @Autowired
    private ReleaseStatusWorker releaseStatusWorker;

    @Autowired
    private DeliveryCompletionWorkers completionWorkers;

    @MockitoSpyBean
    private DevPackagePlacementService devPackagePlacementService;

    @MockitoSpyBean
    private DevCourierPickupService devCourierPickupService;

    @MockitoSpyBean
    private DeliveryCompletionService deliveryCompletionService;

    @MockitoBean
    private CamundaClient camundaClient;

    private final AtomicLong instanceKeySeq = new AtomicLong(1000L);

    @BeforeEach
    void setUp() {
        packageRepository.deleteAll();
        courierRepository.deleteAll();
        CamundaTestStubs.stubCreateInstance(camundaClient, instanceKeySeq::incrementAndGet);
    }

    @Test
    void shouldExecuteFullHomeDeliveryAndReleaseCourierCapacity() {
        packageDispatchService.startDeliveryProcess("test", new PackageDispatchRequest(
                "Jan Kowalski", "600100200", "jan@example.com",
                "HOME", "Mickiewicza 5", "30-059", "Kraków",
                null, null, "M", 2.0, "Brak"
        ));

        PackageEntity pkg = packageRepository.findBySenderLoginOrderByIdDesc("test").getFirst();
        mockPlacementSuccess(pkg.getId());
        mockPickupSuccess(pkg.getId());
        doReturn(new DeliveryCompletionService.DeliveryAttemptResult(true, false, 1))
                .when(deliveryCompletionService).attemptHomeDelivery(pkg.getId());

        Map<String, Object> vars = runFullProcess(pkg.getId());

        assertThat(vars)
                .containsEntry("paid", true)
                .containsEntry("placed", true)
                .containsEntry("registered", true)
                .containsEntry("pickedUp", true)
                .containsEntry("region", "Małopolska")
                .containsEntry("wariant", "DOM")
                .containsEntry("delivered", true)
                .containsEntry("status", "Doręczona");

        PackageEntity updated = packageRepository.findById(pkg.getId()).orElseThrow();
        assertThat(updated.getStatus()).isEqualTo(PackageStatus.DELIVERED);
        assertThat(updated.getLabelCode()).matches("\\d{12}");
        assertThat(updated.getAssignedCourier()).startsWith("Kurier-MALOPOLSKA-");
    }

    @Test
    void shouldExecuteFullLockerDeliveryAndReturnFlowWhenHomeAttemptsExhausted() {
        packageDispatchService.startDeliveryProcess("test", new PackageDispatchRequest(
                "Anna Nowak", "700800900", "anna@example.com",
                "LOCKER", null, null, null,
                "WAW123M", "Warszawa", "SMALL", 1.2, null
        ));
        PackageEntity lockerPkg = packageRepository.findBySenderLoginOrderByIdDesc("test").getFirst();
        mockPlacementSuccess(lockerPkg.getId());
        mockPickupSuccess(lockerPkg.getId());

        Map<String, Object> lockerVars = runFullProcess(lockerPkg.getId());
        assertThat(lockerVars)
                .containsEntry("region", "Mazowsze")
                .containsEntry("wariant", "SKRYTKA")
                .containsEntry("delivered", true);
        assertThat(lockerVars.get("pickupCode").toString()).matches("\\d{6}");
        assertThat(packageRepository.findById(lockerPkg.getId()).orElseThrow().getStatus())
                .isEqualTo(PackageStatus.DELIVERED);

        // Ścieżka zwrotu po 2 nieudanych próbach doręczenia DOM (Podkarpacie + Podlasie w jednej bazie!)
        packageDispatchService.startDeliveryProcess("test", new PackageDispatchRequest(
                "Odbiorca Rzeszów", "700800901", null,
                "HOME", "Rejtana 1", "35-001", "Rzeszów",
                null, null, "MEDIUM", 2.0, null
        ));
        PackageEntity rzePkg = packageRepository.findBySenderLoginOrderByIdDesc("test").getFirst();
        mockPlacementSuccess(rzePkg.getId());
        mockPickupSuccess(rzePkg.getId());
        doReturn(
                new DeliveryCompletionService.DeliveryAttemptResult(false, true, 1),
                new DeliveryCompletionService.DeliveryAttemptResult(false, false, 2)
        ).when(deliveryCompletionService).attemptHomeDelivery(rzePkg.getId());

        Map<String, Object> returnVars = runFullProcess(rzePkg.getId());
        assertThat(returnVars).containsEntry("returned", true).containsEntry("status", "Zwrócona");
        assertThat(packageRepository.findById(rzePkg.getId()).orElseThrow().getStatus())
                .isEqualTo(PackageStatus.RETURNED);

        // Druga paczka do Białegostoku (Podlasie) - dawniej powodowała DataIntegrityViolationException na Kurier-POD-01
        packageDispatchService.startDeliveryProcess("test", new PackageDispatchRequest(
                "Odbiorca Białystok", "700800902", null,
                "HOME", "Lipowa 10", "15-001", "Białystok",
                null, null, "LARGE", 5.0, null
        ));
        PackageEntity biaPkg = packageRepository.findBySenderLoginOrderByIdDesc("test").getFirst();
        mockPlacementSuccess(biaPkg.getId());
        mockPickupSuccess(biaPkg.getId());
        doReturn(new DeliveryCompletionService.DeliveryAttemptResult(true, false, 1))
                .when(deliveryCompletionService).attemptHomeDelivery(biaPkg.getId());

        Map<String, Object> biaVars = runFullProcess(biaPkg.getId());
        assertThat(biaVars).containsEntry("region", "Podlasie").containsEntry("delivered", true);
        assertThat(biaVars.get("courier").toString()).startsWith("Kurier-PODLASIE-");
    }

    @Test
    void shouldThrowBpmnErrorsOnPlacementOrPickupTimeoutWithoutSelfCancellingInstance() {
        packageDispatchService.startDeliveryProcess("test", new PackageDispatchRequest(
                "Piotr Zieliński", "500111222", null,
                "HOME", "Długa 1", "50-001", "Wrocław",
                null, null, "L", 8.0, null
        ));
        PackageEntity pkg1 = packageRepository.findBySenderLoginOrderByIdDesc("test").getFirst();
        doAnswer(inv -> {
            PackageEntity entity = packageRepository.findById(pkg1.getId()).orElseThrow();
            entity.setStatus(PackageStatus.CANCELLED);
            packageRepository.save(entity);
            return false;
        }).when(devPackagePlacementService).confirmPackagePlaced(pkg1.getId());

        assertThatThrownBy(() -> runFullProcess(pkg1.getId()))
                .isInstanceOf(BpmnError.class)
                .extracting(ex -> ((BpmnError) ex).getErrorCode())
                .isEqualTo("PRZESYLKA_ANULOWANA");
        assertThat(packageRepository.findById(pkg1.getId()).orElseThrow().getStatus())
                .isEqualTo(PackageStatus.CANCELLED);

        packageDispatchService.startDeliveryProcess("test", new PackageDispatchRequest(
                "Katarzyna Wiśniewska", "500333444", null,
                "HOME", "Główna 12", "60-001", "Poznań",
                null, null, "S", 0.5, null
        ));
        PackageEntity pkg2 = packageRepository.findBySenderLoginOrderByIdDesc("test").getFirst();
        mockPlacementSuccess(pkg2.getId());
        doAnswer(inv -> {
            PackageEntity entity = packageRepository.findById(pkg2.getId()).orElseThrow();
            entity.setStatus(PackageStatus.PICKUP_EXPIRED);
            packageRepository.save(entity);
            return false;
        }).when(devCourierPickupService).pickupPackage(pkg2.getId());

        assertThatThrownBy(() -> runFullProcess(pkg2.getId()))
                .isInstanceOf(BpmnError.class)
                .extracting(ex -> ((BpmnError) ex).getErrorCode())
                .isEqualTo("BRAK_ODBIORU_W_TERMINIE");
        assertThat(packageRepository.findById(pkg2.getId()).orElseThrow().getStatus())
                .isEqualTo(PackageStatus.PICKUP_EXPIRED);
    }

    @Test
    void shouldRespectIndividualCourierMaxCapacityAndBackoffWithJobErrorWhenFull() {
        courierRepository.save(CourierEntity.builder()
                .name("Kurier-SLASK-01")
                .region("Śląsk")
                .maxCapacity(50)
                .currentLoad(49)
                .build());

        packageDispatchService.startDeliveryProcess("test", new PackageDispatchRequest(
                "Odbiorca 1", "600000001", null,
                "LOCKER", null, null, null, "KAT01M", "Katowice", "M", 3.0, null
        ));
        packageDispatchService.startDeliveryProcess("test", new PackageDispatchRequest(
                "Odbiorca 2", "600000002", null,
                "LOCKER", null, null, null, "KAT02M", "Katowice", "M", 4.0, null
        ));

        List<PackageEntity> packages = packageRepository.findBySenderLoginOrderByIdDesc("test");
        PackageEntity pkg1 = packages.get(1);
        PackageEntity pkg2 = packages.get(0);

        mockPlacementSuccess(pkg1.getId());
        mockPickupSuccess(pkg1.getId());
        mockPlacementSuccess(pkg2.getId());
        mockPickupSuccess(pkg2.getId());

        // Zatrzymujemy pierwszą paczkę w skrytce (przed odebraniem, więc kurier nadal ma 50/50)
        runUntilReleaseTask(pkg1.getId());
        completionWorkers.handleSendLockerCode(pkg1.getId());
        assertThat(courierRepository.findByRegion("Śląsk").getFirst().getCurrentLoad()).isEqualTo(50);

        // Druga paczka otrzymuje JobError z backoffem, bo maxCapacity=50 osiągnięte (a nie stałe 100!)
        assertThatThrownBy(() -> runUntilReleaseTask(pkg2.getId()))
                .isInstanceOf(JobError.class);

        // Po doręczeniu pierwszej paczki pojemność kuriera zwalnia się do 49/50 i druga paczka przechodzi!
        completionWorkers.handleSendDeliveryConfirmation(pkg1.getId());
        assertThat(courierRepository.findByRegion("Śląsk").getFirst().getCurrentLoad()).isEqualTo(49);

        Map<String, Object> res2 = runFullProcess(pkg2.getId());
        assertThat(res2).containsEntry("delivered", true);
    }

    private void mockPlacementSuccess(Long packageId) {
        doAnswer(inv -> {
            PackageEntity entity = packageRepository.findById(packageId).orElseThrow();
            entity.setStatus(PackageStatus.PLACED_IN_POINT);
            entity.setPlacedAt(Instant.now());
            packageRepository.save(entity);
            return true;
        }).when(devPackagePlacementService).confirmPackagePlaced(packageId);
    }

    private void mockPickupSuccess(Long packageId) {
        doAnswer(inv -> {
            PackageEntity entity = packageRepository.findById(packageId).orElseThrow();
            entity.setStatus(PackageStatus.PICKED_UP);
            packageRepository.save(entity);
            return true;
        }).when(devCourierPickupService).pickupPackage(packageId);
    }

    private Map<String, Object> runUntilReleaseTask(Long packageId) {
        Map<String, Object> vars = new HashMap<>();
        vars.put("packageId", packageId);

        ActivatedJob job = mock(ActivatedJob.class);
        when(job.getRetries()).thenReturn(3);

        vars.putAll(paymentWorker.handleParametersAndPayment(packageId));
        vars.putAll(labelWorker.handleLabelGeneration(packageId));
        vars.putAll(placementWorker.handlePackagePlacement(job, packageId));
        vars.putAll(registrationWorker.handleShipmentRegistration(packageId));
        vars.putAll(pickupWorker.handleCourierPickup(job, packageId));
        vars.putAll(scanningWorker.handleRouteScanning(packageId));
        vars.putAll(unloadingWorker.handleWarehouseUnloading(packageId));
        vars.putAll(optimizationWorker.handleRouteOptimization(job, packageId));
        vars.putAll(loadingWorker.handlePackageLoading(packageId));
        vars.putAll(releaseStatusWorker.handleStatusRelease(packageId));
        return vars;
    }

    private Map<String, Object> runFullProcess(Long packageId) {
        Map<String, Object> vars = runUntilReleaseTask(packageId);

        if ("DOM".equals(vars.get("wariant"))) {
            while (true) {
                vars.putAll(completionWorkers.handleDeliveryAttempt(packageId));
                if (Boolean.TRUE.equals(vars.get("obecny"))) {
                    vars.putAll(completionWorkers.handleSendDeliveryConfirmation(packageId));
                    break;
                }
                if (!Boolean.TRUE.equals(vars.get("ponowic"))) {
                    vars.putAll(completionWorkers.handleReturnProcedure(packageId));
                    break;
                }
            }
        } else {
            vars.putAll(completionWorkers.handleSendLockerCode(packageId));
            vars.putAll(completionWorkers.handleSendDeliveryConfirmation(packageId));
        }
        return vars;
    }
}
