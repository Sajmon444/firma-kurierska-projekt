package pl.edu.atar.firmakurierskaprojekt.doreczenie.generowanieetykiety.worker;

import io.camunda.client.annotation.JobWorker;
import io.camunda.client.annotation.Variable;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.generowanieetykiety.service.LabelGenerationService;

import java.util.Map;

/**
 * Obsługuje zadanie serwisowe generowania etykiety przewozowej w procesie doręczenia.
 *
 * @author Szymon Pawełczyk
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class LabelGenerationWorker {

    private final LabelGenerationService labelGenerationService;

    /**
     * Wykonuje zadanie {@code generowanie_etykiety}, generując unikalny kod etykiety
     * i zapisując go przy paczce w bazie danych.
     *
     * @param packageId identyfikator paczki przekazany w zmiennych procesu
     * @return mapa zawierająca wygenerowany kod etykiety przewozowej
     */
    @JobWorker(type = "generowanie_etykiety")
    public Map<String, Object> handleLabelGeneration(@Variable Long packageId) {
        log.info("Uruchomiono worker generowanie_etykiety dla paczki ID: {}.", packageId);
        String labelCode = labelGenerationService.generateShippingLabel(packageId);
        return Map.of("labelCode", labelCode);
    }
}
