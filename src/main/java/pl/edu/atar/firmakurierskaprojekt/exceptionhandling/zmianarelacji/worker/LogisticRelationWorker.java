package pl.edu.atar.firmakurierskaprojekt.exceptionhandling.zmianarelacji.worker;

import io.camunda.client.annotation.JobWorker;
import io.camunda.client.annotation.Variable;
import io.camunda.client.api.response.ActivatedJob;
import io.camunda.client.exception.CamundaError;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import pl.edu.atar.firmakurierskaprojekt.exceptionhandling.zmianarelacji.service.LogisticRelationService;

import java.time.Duration;
import java.util.Map;

/**
 * Worker Camundy obsługujący zadanie zmiany relacji logistycznej przesyłki na transport zwrotny
 * do nadawcy ({@code zmien-odbiorce}) w podprocesie {@code Process_ExceptionHandling}.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class LogisticRelationWorker {

    private final LogisticRelationService logisticRelationService;

    /**
     * Ustawia pierwotnego nadawcę przesyłki jako odbiorcę zwrotu i zapisuje zmianę w bazie danych.
     *
     * @param job         aktywowane zadanie z silnika Camunda 8
     * @param exceptionId identyfikator zgłoszenia wyjątku
     * @param packageId   identyfikator przesyłki ({@code id_paczki})
     * @return mapa zawierająca wyznaczonego odbiorcę zwrotu w zmiennej {@code odbiorca}
     */
    @JobWorker(
            type = "zmien-odbiorce",
            fetchVariables = {"exceptionId", "id_paczki", "nadawca"},
            timeout = 30_000L,
            retryBackoff = 5_000L
    )
    public Map<String, Object> handleChangeRecipient(
            ActivatedJob job,
            @Variable(name = "exceptionId") Long exceptionId,
            @Variable(name = "id_paczki") Long packageId
    ) {
        log.info("Uruchomiono worker zmien-odbiorce (exceptionId={}, id_paczki={}).", exceptionId, packageId);
        try {
            return logisticRelationService.changeRecipientToSender(exceptionId, packageId, job.getVariablesAsMap());
        } catch (IllegalArgumentException ex) {
            throw CamundaError.jobError(ex.getMessage(), Map.of(), 0, Duration.ZERO, ex);
        }
    }
}