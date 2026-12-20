package pl.edu.atar.firmakurierskaprojekt.doreczenie;

import io.camunda.client.CamundaClient;
import io.camunda.client.api.CamundaFuture;
import io.camunda.client.api.command.CancelProcessInstanceCommandStep1;
import io.camunda.client.api.response.ActivatedJob;
import io.camunda.client.api.response.CancelProcessInstanceResponse;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.generowanieetykiety.service.LabelGenerationService;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.generowanieetykiety.worker.LabelGenerationWorker;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.nadaniepaczki.service.PackageDispatchService;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.nadaniepaczki.worker.PackageParametersAndPaymentWorker;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.optymalizacjatras.service.RouteOptimizationResult;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.optymalizacjatras.service.RouteOptimizationService;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.optymalizacjatras.worker.RouteOptimizationWorker;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.rejestracjanadania.service.ShipmentRegistrationService;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.rejestracjanadania.worker.ShipmentRegistrationWorker;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.skanowanietrasy.service.RouteAssignment;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.skanowanietrasy.service.RouteScanningService;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.skanowanietrasy.worker.RouteScanningWorker;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.zmianastatusuwydana.service.ReleaseStatusService;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.zmianastatusuwydana.worker.ReleaseStatusWorker;

import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@Tag("common")
@ExtendWith(MockitoExtension.class)
class CamundaWorkersTest {

    @Mock
    private CamundaClient camundaClient;

    @Test
    void packageParametersAndPaymentWorkerShouldReturnPaidTrue() {
        PackageDispatchService service = mock(PackageDispatchService.class);
        PackageParametersAndPaymentWorker worker = new PackageParametersAndPaymentWorker(service);

        Map<String, Object> result = worker.handleParametersAndPayment(10L);

        verify(service).confirmParametersAndPayment(10L);
        assertThat(result).containsEntry("paid", true);
    }

    @Test
    void labelGenerationWorkerShouldReturnLabelCode() {
        LabelGenerationService service = mock(LabelGenerationService.class);
        when(service.generateShippingLabel(10L)).thenReturn("123456789012");
        LabelGenerationWorker worker = new LabelGenerationWorker(service);

        Map<String, Object> result = worker.handleLabelGeneration(10L);

        assertThat(result).containsEntry("labelCode", "123456789012");
    }

    @Test
    void shipmentRegistrationWorkerShouldReturnRegisteredTrueWithoutCancelling() {
        ShipmentRegistrationService service = mock(ShipmentRegistrationService.class);
        ActivatedJob job = mock(ActivatedJob.class);
        when(service.registerShipment(10L)).thenReturn(true);
        ShipmentRegistrationWorker worker = new ShipmentRegistrationWorker(service, camundaClient);

        Map<String, Object> result = worker.handleShipmentRegistration(job, 10L);

        assertThat(result).containsEntry("registered", true);
        verify(camundaClient, never()).newCancelInstanceCommand(10L);
    }

    @Test
    @SuppressWarnings("unchecked")
    void shipmentRegistrationWorkerShouldCancelProcessWhenNotRegistered() {
        ShipmentRegistrationService service = mock(ShipmentRegistrationService.class);
        ActivatedJob job = mock(ActivatedJob.class);
        when(job.getProcessInstanceKey()).thenReturn(555L);
        when(service.registerShipment(10L)).thenReturn(false);

        CancelProcessInstanceCommandStep1 cancelStep = mock(CancelProcessInstanceCommandStep1.class);
        CamundaFuture<CancelProcessInstanceResponse> future = mock(CamundaFuture.class);
        when(camundaClient.newCancelInstanceCommand(555L)).thenReturn(cancelStep);
        when(cancelStep.send()).thenReturn(future);

        ShipmentRegistrationWorker worker = new ShipmentRegistrationWorker(service, camundaClient);
        Map<String, Object> result = worker.handleShipmentRegistration(job, 10L);

        assertThat(result).containsEntry("registered", false);
        verify(camundaClient).newCancelInstanceCommand(555L);
        verify(future).join();
    }

    @Test
    void routeScanningWorkerShouldReturnAssignmentWhenPickedUp() {
        RouteScanningService service = mock(RouteScanningService.class);
        ActivatedJob job = mock(ActivatedJob.class);
        when(service.scanAndAssignRoute(10L)).thenReturn(Optional.of(new RouteAssignment("Małopolska", "HUB-KRA -> KRA-03")));
        RouteScanningWorker worker = new RouteScanningWorker(service, camundaClient);

        Map<String, Object> result = worker.handleRouteScanning(job, 10L);

        assertThat(result)
                .containsEntry("pickedUp", true)
                .containsEntry("region", "Małopolska")
                .containsEntry("route", "HUB-KRA -> KRA-03");
    }

    @Test
    @SuppressWarnings("unchecked")
    void routeScanningWorkerShouldCancelProcessWhenNotPickedUp() {
        RouteScanningService service = mock(RouteScanningService.class);
        ActivatedJob job = mock(ActivatedJob.class);
        when(job.getProcessInstanceKey()).thenReturn(777L);
        when(service.scanAndAssignRoute(10L)).thenReturn(Optional.empty());

        CancelProcessInstanceCommandStep1 cancelStep = mock(CancelProcessInstanceCommandStep1.class);
        CamundaFuture<CancelProcessInstanceResponse> future = mock(CamundaFuture.class);
        when(camundaClient.newCancelInstanceCommand(777L)).thenReturn(cancelStep);
        when(cancelStep.send()).thenReturn(future);

        RouteScanningWorker worker = new RouteScanningWorker(service, camundaClient);
        Map<String, Object> result = worker.handleRouteScanning(job, 10L);

        assertThat(result).containsEntry("pickedUp", false);
        verify(camundaClient).newCancelInstanceCommand(777L);
        verify(future).join();
    }

    @Test
    void routeOptimizationWorkerShouldReturnCourierSubAreaAndOrder() {
        RouteOptimizationService service = mock(RouteOptimizationService.class);
        when(service.optimizeAndAssignCourier(10L))
                .thenReturn(new RouteOptimizationResult("Kurier-MAŁ-02", "Rejon-03", 1));
        RouteOptimizationWorker worker = new RouteOptimizationWorker(service);

        Map<String, Object> result = worker.handleRouteOptimization(10L);

        assertThat(result)
                .containsEntry("courier", "Kurier-MAŁ-02")
                .containsEntry("subArea", "Rejon-03")
                .containsEntry("deliveryOrder", 1);
    }

    @Test
    void releaseStatusWorkerShouldReturnStatusAndVariant() {
        ReleaseStatusService service = mock(ReleaseStatusService.class);
        pl.edu.atar.firmakurierskaprojekt.doreczenie.doreczaniedodomu.service.HomeDeliveryService homeDeliveryService =
                mock(pl.edu.atar.firmakurierskaprojekt.doreczenie.doreczaniedodomu.service.HomeDeliveryService.class);
        when(service.markAsOutForDelivery(10L)).thenReturn("DOM");
        when(homeDeliveryService.attemptDelivery(10L))
                .thenReturn(new pl.edu.atar.firmakurierskaprojekt.doreczenie.doreczaniedodomu.service.HomeDeliveryAttemptResult(true, false));
        ReleaseStatusWorker worker = new ReleaseStatusWorker(service, homeDeliveryService);

        Map<String, Object> result = worker.handleStatusRelease(10L);

        assertThat(result)
                .containsEntry("status", "Wydana do doręczenia")
                .containsEntry("wariant", "DOM")
                .containsEntry("obecny", true)
                .containsEntry("ponowic", false);
    }

    @Test
    void deliveryConfirmationWorkerShouldReturnConfirmedStatus() {
        pl.edu.atar.firmakurierskaprojekt.doreczenie.potwierdzeniedoreczenia.service.DeliveryConfirmationService service =
                mock(pl.edu.atar.firmakurierskaprojekt.doreczenie.potwierdzeniedoreczenia.service.DeliveryConfirmationService.class);
        pl.edu.atar.firmakurierskaprojekt.doreczenie.potwierdzeniedoreczenia.worker.DeliveryConfirmationWorker worker =
                new pl.edu.atar.firmakurierskaprojekt.doreczenie.potwierdzeniedoreczenia.worker.DeliveryConfirmationWorker(service);

        Map<String, Object> result = worker.handleDeliveryConfirmation(10L);

        verify(service).sendDeliveryConfirmation(10L);
        assertThat(result)
                .containsEntry("deliveryConfirmed", true)
                .containsEntry("status", "Odebrana");
    }
}
