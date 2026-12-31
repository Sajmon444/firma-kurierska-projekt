package pl.edu.atar.firmakurierskaprojekt.exceptionhandling.wysylkapowiadomieniapin.worker;

import io.camunda.client.annotation.JobWorker;
import io.camunda.client.annotation.Variable;
import io.camunda.client.exception.CamundaError;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import pl.edu.atar.firmakurierskaprojekt.exceptionhandling.wysylkapowiadomieniapin.service.PudoNotificationService;

import java.time.Duration;
import java.util.Map;

/**
 * Worker Camundy obsługujący zadanie zapisu awizacji przesyłki w punkcie PUDO oraz przypisania
 * kodu odbioru ({@code awizuj-paczke}) w podprocesie {@code Process_ExceptionHandling}.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class PudoNotificationWorker {

    private final PudoNotificationService pudoNotificationService;

    /**
     * Zapisuje przekierowanie przesyłki do punktu PUDO oraz generuje kod PIN odbioru.
     *
     * @param exceptionId identyfikator zgłoszenia wyjątku
     * @param packageId   identyfikator przesyłki ({@code id_paczki})
     * @return mapa zawierająca opis stanu w zmiennej {@code status}
     */
    @JobWorker(
            type = "awizuj-paczke",
            fetchVariables = {"exceptionId", "id_paczki"},
            timeout = 30_000L,
            retryBackoff = 5_000L
    )
    public Map<String, Object> handleNotifyPackage(
            @Variable(name = "exceptionId") Long exceptionId,
            @Variable(name = "id_paczki") Long packageId
    ) {
        log.info("Uruchomiono worker awizuj-paczke (exceptionId={}, id_paczki={}).", exceptionId, packageId);
        try {
            return pudoNotificationService.notifyAndAssignPin(exceptionId, packageId);
        } catch (IllegalArgumentException ex) {
            throw CamundaError.jobError(ex.getMessage(), Map.of(), 0, Duration.ZERO, ex);
        }
    }
}