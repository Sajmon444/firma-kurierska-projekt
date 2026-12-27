package pl.edu.atar.firmakurierskaprojekt.doreczenie.prod;

import io.camunda.client.CamundaClient;
import io.camunda.client.api.response.ActivatedJob;
import io.camunda.client.exception.JobError;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationContext;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import pl.edu.atar.firmakurierskaprojekt.CamundaTestStubs;
import pl.edu.atar.firmakurierskaprojekt.config.DevDataInitializer;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.generowanieetykiety.worker.LabelGenerationWorker;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.jpa.CourierRepository;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.jpa.PackageEntity;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.jpa.PackageRepository;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.jpa.PackageStatus;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.nadaniepaczki.dto.PackageDispatchRequest;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.nadaniepaczki.service.PackageDispatchService;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.nadaniepaczki.worker.PackageParametersAndPaymentWorker;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.odbiorpaczki.service.CourierPickupService;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.odbiorpaczki.service.ProdCourierPickupService;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.odbiorpaczki.worker.CourierPickupWorker;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.optymalizacjatras.worker.RouteOptimizationWorker;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.rejestracjanadania.worker.ShipmentRegistrationWorker;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.rozladunekimagazyn.worker.WarehouseUnloadingWorker;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.skanowanietrasy.worker.RouteScanningWorker;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.umieszczeniepaczki.service.PackagePlacementService;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.umieszczeniepaczki.service.ProdPackagePlacementService;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.umieszczeniepaczki.worker.PackagePlacementWorker;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.zakonczeniedoreczenia.worker.DeliveryCompletionWorkers;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.zaladunekpaczki.worker.PackageLoadingWorker;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.zmianastatusuwydana.worker.ReleaseStatusWorker;
import pl.edu.atar.firmakurierskaprojekt.userregistration.jpa.UserRepository;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * @author Szymon Pawełczyk
 */
@Tag("prod")
@ActiveProfiles("prod")
@SpringBootTest(properties = {
        "camunda.client.enabled=false",
        "spring.datasource.url=jdbc:h2:mem:courier_prod_test;DB_CLOSE_DELAY=-1;MODE=PostgreSQL",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.jpa.hibernate.ddl-auto=create-drop"
})
class ProdProfileEndToEndTest {

    @Autowired
    private ApplicationContext applicationContext;

    @Autowired
    private PackagePlacementService packagePlacementService;

    @Autowired
    private CourierPickupService courierPickupService;

    @Autowired
    private PackageDispatchService packageDispatchService;

    @Autowired
    private PackageRepository packageRepository;

    @Autowired
    private CourierRepository courierRepository;

    @Autowired
    private UserRepository userRepository;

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

    @MockitoBean
    private CamundaClient camundaClient;

    @BeforeEach
    void setUp() {
        packageRepository.deleteAll();
        courierRepository.deleteAll();
        CamundaTestStubs.stubCreateInstance(camundaClient, () -> 2001L);
    }

    @Test
    void shouldLoadProdBeansAndExcludeDevDataInitializer() {
        assertThat(packagePlacementService).isInstanceOf(ProdPackagePlacementService.class);
        assertThat(courierPickupService).isInstanceOf(ProdCourierPickupService.class);
        assertThat(applicationContext.getBeansOfType(DevDataInitializer.class)).isEmpty();
        assertThat(userRepository.existsByLogin("test")).isFalse();
    }

    @Test
    void shouldExecuteNonBlockingProdFlowWithRealSortingCourierAssignmentAndDelivery() {
        packageDispatchService.startDeliveryProcess("prod_sender", new PackageDispatchRequest(
                "Marek Kowal", "600200300", null,
                "LOCKER", null, null, null, "WAW01M", "Warszawa", "M", 2.5, null
        ));
        PackageEntity pkg = packageRepository.findBySenderLoginOrderByIdDesc("prod_sender").getFirst();
        ActivatedJob job = mock(ActivatedJob.class);
        when(job.getRetries()).thenReturn(3);

        paymentWorker.handleParametersAndPayment(pkg.getId());
        labelWorker.handleLabelGeneration(pkg.getId());

        // Przed potwierdzeniem przez nadawcę worker nie blokuje wątku na System.in, lecz zgłasza JobError z backoffem
        assertThatThrownBy(() -> placementWorker.handlePackagePlacement(job, pkg.getId()))
                .isInstanceOf(JobError.class);

        packageDispatchService.recordPackagePlacedInPoint(pkg.getId(), "prod_sender");
        assertThat(placementWorker.handlePackagePlacement(job, pkg.getId())).containsEntry("placed", true);
        assertThat(registrationWorker.handleShipmentRegistration(pkg.getId())).containsEntry("registered", true);

        // Przed potwierdzeniem odbioru przez kuriera worker ponownie zgłasza nieblokujący backoff
        assertThatThrownBy(() -> pickupWorker.handleCourierPickup(job, pkg.getId()))
                .isInstanceOf(JobError.class);

        packageDispatchService.recordCourierPickup(pkg.getId());
        assertThat(pickupWorker.handleCourierPickup(job, pkg.getId())).containsEntry("pickedUp", true);

        Map<String, Object> scanVars = scanningWorker.handleRouteScanning(pkg.getId());
        assertThat(scanVars).containsEntry("region", "Mazowsze");

        unloadingWorker.handleWarehouseUnloading(pkg.getId());
        Map<String, Object> optVars = optimizationWorker.handleRouteOptimization(job, pkg.getId());
        assertThat(optVars.get("courier").toString()).startsWith("Kurier-MAZOWSZE-");

        loadingWorker.handlePackageLoading(pkg.getId());
        Map<String, Object> releaseResult = releaseStatusWorker.handleStatusRelease(pkg.getId());
        assertThat(releaseResult)
                .containsEntry("status", "Wydana do doręczenia")
                .containsEntry("wariant", "SKRYTKA");

        completionWorkers.handleSendLockerCode(pkg.getId());
        completionWorkers.handleSendDeliveryConfirmation(pkg.getId());

        PackageEntity updated = packageRepository.findById(pkg.getId()).orElseThrow();
        assertThat(updated.getStatus()).isEqualTo(PackageStatus.DELIVERED);
        assertThat(updated.getRegion()).isEqualTo("Mazowsze");
        assertThat(updated.getAssignedCourier()).startsWith("Kurier-MAZOWSZE-");
        assertThat(updated.getPickupCode()).matches("\\d{6}");
    }
}
