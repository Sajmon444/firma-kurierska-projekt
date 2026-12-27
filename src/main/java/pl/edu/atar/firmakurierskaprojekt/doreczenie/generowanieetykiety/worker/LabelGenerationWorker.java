package pl.edu.atar.firmakurierskaprojekt.doreczenie.generowanieetykiety.worker;

import io.camunda.client.annotation.JobWorker;
import io.camunda.client.annotation.Variable;
import io.camunda.client.exception.CamundaError;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.generowanieetykiety.service.LabelGenerationService;

import java.time.Duration;
import java.util.Map;

/**
 * Worker Camundy obsługujący zadanie generowania etykiety przewozowej.
 *
 * @author Szymon Pawełczyk
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class LabelGenerationWorker {

    private final LabelGenerationService labelGenerationService;

    /**
     * Wywołuje generowanie etykiety dla paczki i zwraca jej kod jako zmienną procesu.
     *
     * @param packageId identyfikator paczki
     * @return mapa zawierająca zmienną {@code labelCode}
     */
    @JobWorker(
            type = "generowanie_etykiety",
            fetchVariables = {"packageId"},
            timeout = 30_000L,
            retryBackoff = 5_000L
    )
    public Map<String, Object> handleLabelGeneration(@Variable Long packageId) {
        log.info("Uruchomiono worker generowanie_etykiety dla paczki ID: {}.", packageId);
        try {
            String labelCode = labelGenerationService.generateShippingLabel(packageId);
            return Map.of("labelCode", labelCode);
        } catch (IllegalArgumentException ex) {
            throw CamundaError.jobError(ex.getMessage(), Map.of(), 0, Duration.ZERO, ex);
        }
    }
}
