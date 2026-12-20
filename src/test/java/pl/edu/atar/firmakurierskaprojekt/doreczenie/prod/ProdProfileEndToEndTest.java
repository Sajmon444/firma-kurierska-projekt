package pl.edu.atar.firmakurierskaprojekt.doreczenie.prod;

import io.camunda.client.CamundaClient;
import io.camunda.client.api.CamundaFuture;
import io.camunda.client.api.command.CreateProcessInstanceCommandStep1;
import io.camunda.client.api.response.ActivatedJob;
import io.camunda.client.api.response.ProcessInstanceEvent;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationContext;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import pl.edu.atar.firmakurierskaprojekt.config.DevDataInitializer;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.generowanieetykiety.worker.LabelGenerationWorker;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.jpa.PackageEntity;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.jpa.PackageRepository;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.nadaniepaczki.service.PackageDispatchService;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.nadaniepaczki.worker.PackageParametersAndPaymentWorker;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.odbiorpaczki.service.CourierPickupService;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.odbiorpaczki.service.ProdCourierPickupService;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.optymalizacjatras.service.ProdRouteOptimizationService;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.optymalizacjatras.service.RouteOptimizationService;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.optymalizacjatras.worker.RouteOptimizationWorker;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.rejestracjanadania.worker.ShipmentRegistrationWorker;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.rozladunekimagazyn.service.ProdWarehouseUnloadingService;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.rozladunekimagazyn.service.WarehouseUnloadingService;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.skanowanietrasy.service.ProdRouteScanningService;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.skanowanietrasy.service.RouteScanningService;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.skanowanietrasy.worker.RouteScanningWorker;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.umieszczeniepaczki.service.PackagePlacementService;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.umieszczeniepaczki.service.ProdPackagePlacementService;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.zaladunekpaczki.service.PackageLoadingService;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.zaladunekpaczki.service.ProdPackageLoadingService;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.zmianastatusuwydana.worker.ReleaseStatusWorker;
import pl.edu.atar.firmakurierskaprojekt.userregistration.jpa.UserRepository;

import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * Testy profilu produkcyjnego ({@code prod}) z podmienioną bazą testową H2 (tryb PostgreSQL),
 * weryfikujące aktywację beanów {@code Prod*} oraz przejście procesu aż do {@code ServiceTask_ZmianaStatusuWydana}.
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

    private final InputStream originalIn = System.in;

    @Autowired
    private ApplicationContext applicationContext;

    @Autowired
    private PackagePlacementService packagePlacementService;

    @Autowired
    private CourierPickupService courierPickupService;

    @Autowired
    private RouteScanningService routeScanningService;

    @Autowired
    private WarehouseUnloadingService warehouseUnloadingService;

    @Autowired
    private RouteOptimizationService routeOptimizationService;

    @Autowired
    private PackageLoadingService packageLoadingService;

    @Autowired
    private PackageDispatchService packageDispatchService;

    @Autowired
    private PackageRepository packageRepository;

    @Autowired
    private UserRepository userRepository;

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

    @MockitoBean
    private CamundaClient camundaClient;

    @BeforeEach
    @SuppressWarnings("unchecked")
    void setUp() {
        packageRepository.deleteAll();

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
        when(event.getProcessInstanceKey()).thenReturn(2001L);
    }

    @AfterEach
    void restoreSystemIn() {
        System.setIn(originalIn);
    }

    @Test
    void shouldLoadProdBeansAndExcludeDevDataInitializer() {
        assertThat(packagePlacementService).isInstanceOf(ProdPackagePlacementService.class);
        assertThat(courierPickupService).isInstanceOf(ProdCourierPickupService.class);
        assertThat(routeScanningService).isInstanceOf(ProdRouteScanningService.class);
        assertThat(warehouseUnloadingService).isInstanceOf(ProdWarehouseUnloadingService.class);
        assertThat(routeOptimizationService).isInstanceOf(ProdRouteOptimizationService.class);
        assertThat(packageLoadingService).isInstanceOf(ProdPackageLoadingService.class);
        assertThat(applicationContext.getBeansOfType(DevDataInitializer.class)).isEmpty();
        assertThat(userRepository.existsByLogin("test")).isFalse();
    }

    @Test
    void shouldExecuteProdFlowUpToZmianaStatusuWydana() {
        long instanceKey = packageDispatchService.startDeliveryProcess(
                "prod_sender", "Marek Kowal", "600200300", null,
                "HOME", "Marszałkowska 1", "00-001", "Warszawa",
                null, null, "M", 2.5, null
        );
        PackageEntity pkg = packageRepository.findBySenderLoginOrderByIdDesc("prod_sender").getFirst();
        ActivatedJob job = mock(ActivatedJob.class);
        when(job.getProcessInstanceKey()).thenReturn(instanceKey);

        paymentWorker.handleParametersAndPayment(pkg.getId());
        labelWorker.handleLabelGeneration(pkg.getId());

        System.setIn(new ByteArrayInputStream("y\n".getBytes(StandardCharsets.UTF_8)));
        Map<String, Object> regResult = registrationWorker.handleShipmentRegistration(job, pkg.getId());
        assertThat(regResult).containsEntry("registered", true);

        System.setIn(new ByteArrayInputStream("y\n".getBytes(StandardCharsets.UTF_8)));
        Map<String, Object> scanResult = scanningWorker.handleRouteScanning(job, pkg.getId());
        assertThat(scanResult).containsEntry("pickedUp", true);

        optimizationWorker.handleRouteOptimization(pkg.getId());
        Map<String, Object> releaseResult = releaseStatusWorker.handleStatusRelease(pkg.getId());

        assertThat(releaseResult)
                .containsEntry("status", "Wydana do doręczenia")
                .containsEntry("wariant", "DOM");

        PackageEntity updated = packageRepository.findById(pkg.getId()).orElseThrow();
        assertThat(updated.getStatus()).isEqualTo("Wydana do doręczenia");
        assertThat(updated.getLabelCode()).matches("\\d{12}");
    }
}
