package pl.edu.atar.firmakurierskaprojekt.doreczenie.nadaniepaczki.worker;

import io.camunda.client.annotation.JobWorker;
import io.camunda.client.annotation.Variable;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.nadaniepaczki.service.PackageDispatchService;

import java.util.Map;

/**
 * Obsługuje zadanie serwisowe wprowadzenia parametrów i opłacenia zlecenia w procesie doręczenia.
 *
 * @author Szymon Pawełczyk
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class PackageParametersAndPaymentWorker {

    private final PackageDispatchService packageDispatchService;

    /**
     * Wykonuje zadanie {@code wprowadzenie_parametrow_i_oplacenie}, zatwierdzając parametry paczki
     * oraz oznaczając zlecenie jako opłacone.
     *
     * @param packageId identyfikator paczki przekazany w zmiennych procesu
     * @return mapa zmiennych wyjściowych przekazywana do silnika Camunda
     */
    @JobWorker(type = "wprowadzenie_parametrow_i_oplacenie")
    public Map<String, Object> handleParametersAndPayment(@Variable Long packageId) {
        log.info("Uruchomiono worker wprowadzenie_parametrow_i_oplacenie dla paczki ID: {}.", packageId);
        packageDispatchService.confirmParametersAndPayment(packageId);
        return Map.of("paid", true);
    }
}
