package pl.edu.atar.firmakurierskaprojekt.exceptionhandling.zleceniepodjecia.worker;

import io.camunda.client.annotation.JobWorker;
import io.camunda.client.annotation.Variable;
import io.camunda.client.exception.CamundaError;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import pl.edu.atar.firmakurierskaprojekt.exceptionhandling.zleceniepodjecia.service.ReturnPickupOrderService;

import java.time.Duration;
import java.util.Map;

/**
 * Worker Camundy obsługujący zadanie wygenerowania zlecenia podjęcia nieodebranej przesyłki
 * z punktu PUDO ({@code zlec-podjecie}) po upływie okna czasowego w {@code Process_ExceptionHandling}.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ReturnPickupOrderWorker {

    private final ReturnPickupOrderService returnPickupOrderService;

    /**
     * Tworzy zlecenie podjęcia nieodebranej przesyłki dla wskazanego identyfikatora paczki.
     *
     * @param packageId identyfikator przesyłki ({@code id_paczki})
     * @return mapa zawierająca numer zlecenia w zmiennej {@code zlecenie_podjecia}
     */
    @JobWorker(
            type = "zlec-podjecie",
            fetchVariables = {"id_paczki"},
            timeout = 30_000L,
            retryBackoff = 5_000L
    )
    public Map<String, Object> handleCreatePickupOrder(@Variable(name = "id_paczki") Long packageId) {
        log.info("Uruchomiono worker zlec-podjecie dla paczki ID: {}.", packageId);
        try {
            return returnPickupOrderService.createPickupOrder(packageId);
        } catch (IllegalArgumentException ex) {
            throw CamundaError.jobError(ex.getMessage(), Map.of(), 0, Duration.ZERO, ex);
        }
    }
}