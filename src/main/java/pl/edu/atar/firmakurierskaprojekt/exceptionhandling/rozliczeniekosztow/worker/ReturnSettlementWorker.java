package pl.edu.atar.firmakurierskaprojekt.exceptionhandling.rozliczeniekosztow.worker;

import io.camunda.client.annotation.JobWorker;
import io.camunda.client.annotation.Variable;
import io.camunda.client.exception.CamundaError;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import pl.edu.atar.firmakurierskaprojekt.exceptionhandling.rozliczeniekosztow.service.ReturnSettlementService;

import java.time.Duration;
import java.util.Map;

/**
 * Worker Camundy obsługujący zadanie wygenerowania dokumentu rozliczenia i zamknięcia zwrotu
 * ({@code rozlicz-zwrot}) w podprocesie {@code Process_ExceptionHandling}.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ReturnSettlementWorker {

    private final ReturnSettlementService returnSettlementService;

    /**
     * Rozlicza koszty zwrotu, oznacza przesyłkę oraz zgłoszenie wyjątku jako zwrócone i zwraca numer dokumentu.
     *
     * @param exceptionId identyfikator zgłoszenia wyjątku
     * @param packageId   identyfikator przesyłki ({@code id_paczki})
     * @return mapa zawierająca opis stanu ({@code status}) oraz numer dokumentu ({@code dokument_rozliczenia})
     */
    @JobWorker(
            type = "rozlicz-zwrot",
            fetchVariables = {"exceptionId", "id_paczki"},
            timeout = 30_000L,
            retryBackoff = 5_000L
    )
    public Map<String, Object> handleSettleReturn(
            @Variable(name = "exceptionId") Long exceptionId,
            @Variable(name = "id_paczki") Long packageId
    ) {
        log.info("Uruchomiono worker rozlicz-zwrot (exceptionId={}, id_paczki={}).", exceptionId, packageId);
        try {
            return returnSettlementService.settleReturn(exceptionId, packageId);
        } catch (IllegalArgumentException ex) {
            throw CamundaError.jobError(ex.getMessage(), Map.of(), 0, Duration.ZERO, ex);
        }
    }
}