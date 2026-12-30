package pl.edu.atar.firmakurierskaprojekt;

import io.camunda.client.CamundaClient;
import io.camunda.client.api.CamundaFuture;
import io.camunda.client.api.command.CreateProcessInstanceCommandStep1;
import io.camunda.client.api.response.ProcessInstanceEvent;

import java.util.function.LongSupplier;

import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * Wspólne stuby Mockito dla wywołań klienta Camunda 8 w testach.
 *
 * @author Szymon Pawełczyk
 */
public final class CamundaTestStubs {

    private CamundaTestStubs() {
    }

    @SuppressWarnings("unchecked")
    public static CreateProcessInstanceCommandStep1.CreateProcessInstanceCommandStep3 stubCreateInstance(
            CamundaClient camundaClient,
            LongSupplier instanceKeySupplier
    ) {
        var step1 = mock(CreateProcessInstanceCommandStep1.class);
        var step2 = mock(CreateProcessInstanceCommandStep1.CreateProcessInstanceCommandStep2.class);
        var step3 = mock(CreateProcessInstanceCommandStep1.CreateProcessInstanceCommandStep3.class);
        var future = mock(CamundaFuture.class);
        var event = mock(ProcessInstanceEvent.class);

        when(camundaClient.newCreateInstanceCommand()).thenReturn(step1);
        when(step1.bpmnProcessId(anyString())).thenReturn(step2);
        when(step2.latestVersion()).thenReturn(step3);
        when(step3.variables(anyMap())).thenReturn(step3);
        when(step3.send()).thenReturn(future);
        when(future.join()).thenReturn(event);
        when(event.getProcessInstanceKey()).thenAnswer(inv -> instanceKeySupplier.getAsLong());
        return step3;
    }
}
