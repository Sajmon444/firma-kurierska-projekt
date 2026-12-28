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
 * Worker Camundy obsługujący zadanie {@code rozlicz-zwrot}.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ReturnSettlementWorker {

    private final ReturnSettlementService returnSettlementService;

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