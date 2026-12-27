package pl.edu.atar.firmakurierskaprojekt.doreczenie;

import io.camunda.client.api.response.ActivatedJob;
import io.camunda.client.exception.BpmnError;
import io.camunda.client.exception.JobError;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.junit.jupiter.MockitoExtension;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.generowanieetykiety.service.LabelGenerationService;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.generowanieetykiety.worker.LabelGenerationWorker;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.jpa.AwaitingConfirmationException;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.nadaniepaczki.service.PackageDispatchService;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.nadaniepaczki.worker.PackageParametersAndPaymentWorker;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.odbiorpaczki.service.CourierPickupService;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.odbiorpaczki.worker.CourierPickupWorker;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.optymalizacjatras.service.RouteOptimizationResult;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.optymalizacjatras.service.RouteOptimizationService;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.optymalizacjatras.worker.RouteOptimizationWorker;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.rejestracjanadania.service.ShipmentRegistrationService;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.rejestracjanadania.worker.ShipmentRegistrationWorker;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.rozladunekimagazyn.service.WarehouseUnloadingService;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.rozladunekimagazyn.worker.WarehouseUnloadingWorker;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.skanowanietrasy.service.RouteAssignment;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.skanowanietrasy.service.RouteScanningService;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.skanowanietrasy.worker.RouteScanningWorker;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.umieszczeniepaczki.service.PackagePlacementService;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.umieszczeniepaczki.worker.PackagePlacementWorker;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.zakonczeniedoreczenia.service.DeliveryCompletionService;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.zakonczeniedoreczenia.service.DeliveryCompletionService.DeliveryAttemptResult;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.zakonczeniedoreczenia.worker.DeliveryCompletionWorkers;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.zaladunekpaczki.service.PackageLoadingService;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.zaladunekpaczki.worker.PackageLoadingWorker;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.zmianastatusuwydana.service.ReleaseStatusService;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.zmianastatusuwydana.worker.ReleaseStatusWorker;
import pl.edu.atar.firmakurierskaprojekt.exceptionhandling.rozpoczecieobslugi.dto.ExceptionHandlingStartRequest;
import pl.edu.atar.firmakurierskaprojekt.exceptionhandling.rozpoczecieobslugi.service.ExceptionHandlingStartService;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * @author Szymon Pawełczyk
 */
@Tag("common")
@ExtendWith(MockitoExtension.class)
class CamundaWorkersTest {

    @Test
    void packageParametersAndPaymentWorkerShouldCompleteOrThrowBpmnError() {
        PackageDispatchService service = mock(PackageDispatchService.class);
        PackageParametersAndPaymentWorker worker = new PackageParametersAndPaymentWorker(service);

        assertThat(worker.handleParametersAndPayment(10L)).containsEntry("paid", true);
        verify(service).confirmParametersAndPayment(10L);

        doThrow(new IllegalArgumentException("Błędna waga")).when(service).confirmParametersAndPayment(99L);
        assertThatThrownBy(() -> worker.handleParametersAndPayment(99L))
                .isInstanceOf(BpmnError.class)
                .extracting(ex -> ((BpmnError) ex).getErrorCode())
                .isEqualTo("NIEPOPRAWNE_PARAMETRY");
    }

    @Test
    void labelGenerationWorkerShouldReturnLabelCodeOrZeroRetriesJobError() {
        LabelGenerationService service = mock(LabelGenerationService.class);
        when(service.generateShippingLabel(10L)).thenReturn("123456789012");
        LabelGenerationWorker worker = new LabelGenerationWorker(service);

        assertThat(worker.handleLabelGeneration(10L)).containsEntry("labelCode", "123456789012");

        when(service.generateShippingLabel(99L)).thenThrow(new IllegalArgumentException("Brak paczki"));
        assertThatThrownBy(() -> worker.handleLabelGeneration(99L))
                .isInstanceOf(JobError.class)
                .extracting(ex -> ((JobError) ex).getRetries())
                .isEqualTo(0);
    }

    @Test
    void packagePlacementWorkerShouldHandleSuccessTimeoutAndAwaitingBackoff() {
        PackagePlacementService service = mock(PackagePlacementService.class);
        ActivatedJob job = mock(ActivatedJob.class);
        when(job.getRetries()).thenReturn(3);
        PackagePlacementWorker worker = new PackagePlacementWorker(service);

        when(service.confirmPackagePlaced(1L)).thenReturn(true);
        assertThat(worker.handlePackagePlacement(job, 1L)).containsEntry("placed", true);

        when(service.confirmPackagePlaced(2L)).thenReturn(false);
        assertThatThrownBy(() -> worker.handlePackagePlacement(job, 2L))
                .isInstanceOf(BpmnError.class)
                .extracting(ex -> ((BpmnError) ex).getErrorCode())
                .isEqualTo("PRZESYLKA_ANULOWANA");

        when(service.confirmPackagePlaced(3L)).thenThrow(new AwaitingConfirmationException("Oczekiwanie"));
        assertThatThrownBy(() -> worker.handlePackagePlacement(job, 3L))
                .isInstanceOf(JobError.class)
                .extracting(ex -> ((JobError) ex).getRetries())
                .isEqualTo(3);
    }

    @Test
    void shipmentRegistrationAndCourierPickupAndScanningWorkersShouldFollowContracts() {
        ShipmentRegistrationService regService = mock(ShipmentRegistrationService.class);
        ShipmentRegistrationWorker regWorker = new ShipmentRegistrationWorker(regService);
        assertThat(regWorker.handleShipmentRegistration(10L)).containsEntry("registered", true);
        verify(regService).registerShipment(10L);

        CourierPickupService pickupService = mock(CourierPickupService.class);
        ActivatedJob job = mock(ActivatedJob.class);
        when(job.getRetries()).thenReturn(3);
        CourierPickupWorker pickupWorker = new CourierPickupWorker(pickupService);

        when(pickupService.pickupPackage(10L)).thenReturn(true);
        assertThat(pickupWorker.handleCourierPickup(job, 10L)).containsEntry("pickedUp", true);

        when(pickupService.pickupPackage(11L)).thenReturn(false);
        assertThatThrownBy(() -> pickupWorker.handleCourierPickup(job, 11L))
                .isInstanceOf(BpmnError.class)
                .extracting(ex -> ((BpmnError) ex).getErrorCode())
                .isEqualTo("BRAK_ODBIORU_W_TERMINIE");

        when(pickupService.pickupPackage(12L)).thenThrow(new AwaitingConfirmationException("Oczekiwanie"));
        assertThatThrownBy(() -> pickupWorker.handleCourierPickup(job, 12L))
                .isInstanceOf(JobError.class)
                .extracting(ex -> ((JobError) ex).getRetries())
                .isEqualTo(3);

        RouteScanningService scanService = mock(RouteScanningService.class);
        when(scanService.scanAndAssignRoute(10L)).thenReturn(new RouteAssignment("Małopolska", "HUB-KRA -> KRA-03"));
        RouteScanningWorker scanWorker = new RouteScanningWorker(scanService);
        assertThat(scanWorker.handleRouteScanning(10L))
                .containsEntry("region", "Małopolska")
                .containsEntry("route", "HUB-KRA -> KRA-03");
    }

    @Test
    void warehouseOptimizationLoadingReleaseAndCompletionWorkersShouldHandleFlowsAndBackoff() {
        WarehouseUnloadingService warehouseService = mock(WarehouseUnloadingService.class);
        assertThat(new WarehouseUnloadingWorker(warehouseService).handleWarehouseUnloading(10L))
                .containsEntry("inWarehouse", true);

        RouteOptimizationService optService = mock(RouteOptimizationService.class);
        ActivatedJob job = mock(ActivatedJob.class);
        when(job.getRetries()).thenReturn(3);
        RouteOptimizationWorker optWorker = new RouteOptimizationWorker(optService);

        when(optService.optimizeAndAssignCourier(10L))
                .thenReturn(new RouteOptimizationResult("Kurier-MALOPOLSKA-02", "Rejon-03", 1));
        assertThat(optWorker.handleRouteOptimization(job, 10L))
                .containsEntry("courier", "Kurier-MALOPOLSKA-02")
                .containsEntry("subArea", "Rejon-03")
                .containsEntry("deliveryOrder", 1);

        when(optService.optimizeAndAssignCourier(12L))
                .thenThrow(new IllegalStateException("Brak wolnych kurierów"));
        assertThatThrownBy(() -> optWorker.handleRouteOptimization(job, 12L))
                .isInstanceOf(JobError.class)
                .extracting(ex -> ((JobError) ex).getRetries())
                .isEqualTo(2);

        PackageLoadingService loadingService = mock(PackageLoadingService.class);
        assertThat(new PackageLoadingWorker(loadingService).handlePackageLoading(10L))
                .containsEntry("loaded", true);

        ReleaseStatusService releaseService = mock(ReleaseStatusService.class);
        when(releaseService.markAsOutForDelivery(10L)).thenReturn("DOM");
        assertThat(new ReleaseStatusWorker(releaseService).handleStatusRelease(10L))
                .containsEntry("status", "Wydana do doręczenia")
                .containsEntry("wariant", "DOM");

        DeliveryCompletionService completionService = mock(DeliveryCompletionService.class);
        ExceptionHandlingStartService exceptionHandlingStartService = mock(ExceptionHandlingStartService.class);
        when(completionService.attemptHomeDelivery(10L)).thenReturn(new DeliveryAttemptResult(false, true, 1));
        when(completionService.placeInLockerAndSendCode(10L)).thenReturn("654321");
        when(exceptionHandlingStartService.startExceptionHandling("SYSTEM_DORECZENIE", new ExceptionHandlingStartRequest(10L, null)))
                .thenReturn(999L);
        DeliveryCompletionWorkers completionWorkers = new DeliveryCompletionWorkers(completionService, exceptionHandlingStartService);

        assertThat(completionWorkers.handleDeliveryAttempt(10L))
                .containsEntry("obecny", false)
                .containsEntry("ponowic", true)
                .containsEntry("attemptCount", 1);
        assertThat(completionWorkers.handleSendLockerCode(10L))
                .containsEntry("pickupCode", "654321");
        Map<String, Object> deliveredVars = completionWorkers.handleSendDeliveryConfirmation(10L);
        assertThat(deliveredVars).containsEntry("delivered", true).containsEntry("status", "Doręczona");
        Map<String, Object> returnedVars = completionWorkers.handleReturnProcedure(10L);
        assertThat(returnedVars)
                .containsEntry("returned", true)
                .containsEntry("status", "Zwrócona")
                .containsEntry("exceptionProcessInstanceKey", 999L);
        verify(exceptionHandlingStartService).startExceptionHandling("SYSTEM_DORECZENIE", new ExceptionHandlingStartRequest(10L, null));
    }
}
