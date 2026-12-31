package pl.edu.atar.firmakurierskaprojekt.exceptionhandling.pobieraniekontekstu.worker;

import io.camunda.client.annotation.JobWorker;
import io.camunda.client.annotation.Variable;
import io.camunda.client.exception.CamundaError;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import pl.edu.atar.firmakurierskaprojekt.exceptionhandling.pobieraniekontekstu.service.ContextFetchService;

import java.time.Duration;
import java.util.Map;

/**
 * Worker Camundy obsługujący zadanie odczytu parametrów przesyłki i historii prób doręczenia
 * ({@code pobierz-kontekst}) w podprocesie {@code Process_ExceptionHandling}.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ContextFetchWorker {

    private final ContextFetchService contextFetchService;

    /**
     * Pobiera z bazy danych liczbę prób, gabaryt oraz opcje dodatkowe dla wskazanej przesyłki.
     *
     * @param exceptionId identyfikator zgłoszenia wyjątku
     * @param packageId   identyfikator przesyłki ({@code id_paczki})
     * @return mapa zawierająca zmienne {@code liczba_prob}, {@code gabaryt} oraz {@code opcje_dodatkowe}
     */
    @JobWorker(
            type = "pobierz-kontekst",
            fetchVariables = {"exceptionId", "id_paczki"},
            timeout = 30_000L,
            retryBackoff = 5_000L
    )
    public Map<String, Object> handleFetchContext(
            @Variable(name = "exceptionId") Long exceptionId,
            @Variable(name = "id_paczki") Long packageId
    ) {
        log.info("Uruchomiono worker pobierz-kontekst (exceptionId={}, id_paczki={}).", exceptionId, packageId);
        try {
            return contextFetchService.fetchContext(exceptionId, packageId);
        } catch (IllegalArgumentException ex) {
            throw CamundaError.jobError(ex.getMessage(), Map.of(), 0, Duration.ZERO, ex);
        }
    }
}