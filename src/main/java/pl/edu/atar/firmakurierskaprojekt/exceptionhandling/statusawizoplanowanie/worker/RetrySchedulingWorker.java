package pl.edu.atar.firmakurierskaprojekt.exceptionhandling.statusawizoplanowanie.worker;

import io.camunda.client.annotation.JobWorker;
import io.camunda.client.annotation.Variable;
import io.camunda.client.exception.CamundaError;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import pl.edu.atar.firmakurierskaprojekt.exceptionhandling.statusawizoplanowanie.service.RetrySchedulingService;

import java.time.Duration;
import java.util.Map;

/**
 * Worker Camundy obsługujący zadanie inkrementacji liczby prób doręczenia i planowania ponowienia
 * ({@code zaplanuj-ponowienie}) w podprocesie {@code Process_ExceptionHandling}.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class RetrySchedulingWorker {

    private final RetrySchedulingService retrySchedulingService;

    /**
     * Rejestruje w bazie danych kolejną próbę doręczenia oraz status zaplanowanego ponowienia.
     *
     * @param exceptionId identyfikator zgłoszenia wyjątku
     * @param packageId   identyfikator przesyłki ({@code id_paczki})
     * @return mapa zawierająca opis stanu ({@code status}) oraz zaktualizowaną liczbę prób ({@code liczba_prob})
     */
    @JobWorker(
            type = "zaplanuj-ponowienie",
            fetchVariables = {"exceptionId", "id_paczki"},
            timeout = 30_000L,
            retryBackoff = 5_000L
    )
    public Map<String, Object> handleScheduleRetry(
            @Variable(name = "exceptionId") Long exceptionId,
            @Variable(name = "id_paczki") Long packageId
    ) {
        log.info("Uruchomiono worker zaplanuj-ponowienie (exceptionId={}, id_paczki={}).", exceptionId, packageId);
        try {
            return retrySchedulingService.scheduleRetry(exceptionId, packageId);
        } catch (IllegalArgumentException ex) {
            throw CamundaError.jobError(ex.getMessage(), Map.of(), 0, Duration.ZERO, ex);
        }
    }
}