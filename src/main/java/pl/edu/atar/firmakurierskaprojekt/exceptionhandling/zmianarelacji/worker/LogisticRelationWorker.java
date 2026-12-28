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
 * Worker Camundy obsługujący zadanie {@code zmien-odbiorce}.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class LogisticRelationWorker {

    private final LogisticRelationService logisticRelationService;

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