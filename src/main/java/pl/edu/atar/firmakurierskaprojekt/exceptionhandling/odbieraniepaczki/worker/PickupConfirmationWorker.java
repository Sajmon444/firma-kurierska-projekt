package pl.edu.atar.firmakurierskaprojekt.exceptionhandling.odbieraniepaczki.worker;

import io.camunda.client.annotation.JobWorker;
import io.camunda.client.annotation.Variable;
import io.camunda.client.exception.CamundaError;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import pl.edu.atar.firmakurierskaprojekt.exceptionhandling.odbieraniepaczki.service.PickupConfirmationService;

import java.time.Duration;
import java.util.Map;

/**
 * Worker Camundy obsługujący zadanie finalizacji odbioru przesyłki z punktu PUDO
 * ({@code potwierdz-odbior-w-punkcie}) po odebraniu wiadomości {@code Message_Odebrano}
 * w podprocesie {@code Process_ExceptionHandling}.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class PickupConfirmationWorker {

    private final PickupConfirmationService pickupConfirmationService;

    /**
     * Potwierdza odbiór przesyłki w punkcie PUDO i zamyka zgłoszenie wyjątku w bazie danych.
     *
     * @param exceptionId identyfikator zgłoszenia wyjątku
     * @param packageId   identyfikator przesyłki ({@code id_paczki})
     * @return mapa zawierająca końcowy opis statusu w zmiennej {@code status}
     */
    @JobWorker(
            type = "potwierdz-odbior-w-punkcie",
            fetchVariables = {"exceptionId", "id_paczki"},
            timeout = 30_000L,
            retryBackoff = 5_000L
    )
    public Map<String, Object> handleConfirmPickup(
            @Variable(name = "exceptionId") Long exceptionId,
            @Variable(name = "id_paczki") Long packageId
    ) {
        log.info("Uruchomiono worker potwierdz-odbior-w-punkcie (exceptionId={}, id_paczki={}).", exceptionId, packageId);
        try {
            return pickupConfirmationService.confirmPickup(exceptionId, packageId);
        } catch (IllegalArgumentException ex) {
            throw CamundaError.jobError(ex.getMessage(), Map.of(), 0, Duration.ZERO, ex);
        }
    }
}