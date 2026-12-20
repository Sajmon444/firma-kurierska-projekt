package pl.edu.atar.firmakurierskaprojekt.doreczenie.wyslaniekodu.worker;

import io.camunda.client.annotation.JobWorker;
import io.camunda.client.annotation.Variable;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.wyslaniekodu.service.PickupCodeService;

import java.util.Map;

/**
 * Obsługuje zadanie serwisowe wysłania kodu odbioru do odbiorcy w procesie doręczenia.
 *
 * @author Szymon Pawełczyk
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class PickupCodeWorker {

    private final PickupCodeService pickupCodeService;

    /**
     * Wykonuje zadanie {@code wyslanie_kodu_do_odbiorcy}, generując unikalny kod odbioru,
     * aktualizując status paczki i przekazując kod do zmiennych procesu Camunda 8.
     *
     * @param packageId identyfikator paczki przekazany w zmiennych procesu
     * @return mapa zawierająca wygenerowany kod odbioru paczki
     */
    @JobWorker(type = "wyslanie_kodu_do_odbiorcy")
    public Map<String, Object> handleSendPickupCode(@Variable Long packageId) {
        log.info("Uruchomiono worker wyslanie_kodu_do_odbiorcy dla paczki ID: {}.", packageId);
        String pickupCode = pickupCodeService.sendPickupCode(packageId);
        return Map.of("pickupCode", pickupCode);
    }
}
