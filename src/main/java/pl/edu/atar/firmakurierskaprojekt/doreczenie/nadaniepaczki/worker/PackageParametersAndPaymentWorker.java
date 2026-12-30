package pl.edu.atar.firmakurierskaprojekt.doreczenie.nadaniepaczki.worker;

import io.camunda.client.annotation.JobWorker;
import io.camunda.client.annotation.Variable;
import io.camunda.client.exception.CamundaError;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.nadaniepaczki.service.PackageDispatchService;

import java.util.Map;

/**
 * Worker Camundy obsługujący zadanie zatwierdzenia parametrów i opłacenia przesyłki.
 *
 * @author Szymon Pawełczyk
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class PackageParametersAndPaymentWorker {

    /** Kod błędu BPMN zgłaszany przy niepoprawnych parametrach przesyłki. */
    public static final String ERR_NIEPOPRAWNE_PARAMETRY = "NIEPOPRAWNE_PARAMETRY";

    private final PackageDispatchService packageDispatchService;

    /**
     * Zatwierdza parametry i płatność dla wskazanej paczki.
     *
     * @param packageId identyfikator paczki
     * @return mapa zmiennych wyjściowych zawierająca flagę {@code paid}
     */
    @JobWorker(
            type = "wprowadzenie_parametrow_i_oplacenie",
            fetchVariables = {"packageId"},
            timeout = 30_000L,
            retryBackoff = 5_000L
    )
    public Map<String, Object> handleParametersAndPayment(@Variable Long packageId) {
        log.info("Uruchomiono worker wprowadzenie_parametrow_i_oplacenie dla paczki ID: {}.", packageId);
        try {
            packageDispatchService.confirmParametersAndPayment(packageId);
            return Map.of("paid", true);
        } catch (IllegalArgumentException ex) {
            throw CamundaError.bpmnError(ERR_NIEPOPRAWNE_PARAMETRY, ex.getMessage(), Map.of("paid", false), ex);
        }
    }
}
