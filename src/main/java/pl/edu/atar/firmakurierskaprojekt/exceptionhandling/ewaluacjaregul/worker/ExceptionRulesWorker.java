package pl.edu.atar.firmakurierskaprojekt.exceptionhandling.ewaluacjaregul.worker;

import io.camunda.client.annotation.JobWorker;
import io.camunda.client.annotation.Variable;
import io.camunda.client.api.response.ActivatedJob;
import io.camunda.client.exception.CamundaError;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import pl.edu.atar.firmakurierskaprojekt.exceptionhandling.ewaluacjaregul.service.ExceptionRulesService;

import java.time.Duration;
import java.util.Map;

/**
 * Worker Camundy obsługujący zadanie ewaluacji reguł biznesowych Drools ({@code wybierz-sciezke})
 * wyznaczających ścieżkę postępowania w podprocesie {@code Process_ExceptionHandling}.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ExceptionRulesWorker {

    private final ExceptionRulesService exceptionRulesService;

    /**
     * Wywołuje silnik reguł Drools i zwraca wyznaczoną ścieżkę obsługi wyjątku jako zmienną procesu.
     *
     * @param job         aktywowane zadanie z silnika Camunda 8
     * @param exceptionId identyfikator zgłoszenia wyjątku
     * @param packageId   identyfikator przesyłki ({@code id_paczki})
     * @return mapa zawierająca wyznaczoną ścieżkę w zmiennej {@code sciezka}
     */
    @JobWorker(
            type = "wybierz-sciezke",
            fetchVariables = {"exceptionId", "id_paczki", "kod_przyczyny", "liczba_prob", "gabaryt"},
            timeout = 30_000L,
            retryBackoff = 5_000L
    )
    public Map<String, Object> handleSelectPath(
            ActivatedJob job,
            @Variable(name = "exceptionId") Long exceptionId,
            @Variable(name = "id_paczki") Long packageId
    ) {
        log.info("Uruchomiono worker wybierz-sciezke (exceptionId={}, id_paczki={}).", exceptionId, packageId);
        try {
            String path = exceptionRulesService.evaluatePath(exceptionId, packageId, job.getVariablesAsMap());
            return Map.of("sciezka", path);
        } catch (IllegalArgumentException ex) {
            throw CamundaError.jobError(ex.getMessage(), Map.of(), 0, Duration.ZERO, ex);
        }
    }
}