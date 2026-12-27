package pl.edu.atar.firmakurierskaprojekt.doreczenie.zakonczeniedoreczenia.worker;

import io.camunda.client.annotation.JobWorker;
import io.camunda.client.annotation.Variable;
import io.camunda.client.exception.CamundaError;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.jpa.PackageStatus;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.zakonczeniedoreczenia.service.DeliveryCompletionService;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.zakonczeniedoreczenia.service.DeliveryCompletionService.DeliveryAttemptResult;
import pl.edu.atar.firmakurierskaprojekt.exceptionhandling.rozpoczecieobslugi.dto.ExceptionHandlingStartRequest;
import pl.edu.atar.firmakurierskaprojekt.exceptionhandling.rozpoczecieobslugi.service.ExceptionHandlingStartService;

import java.time.Duration;
import java.util.Map;

/**
 * Grupuje workery obsługujące końcowe zadania doręczenia, skrytki oraz procedury zwrotu w procesie BPMN.
 *
 * @author Szymon Pawełczyk
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class DeliveryCompletionWorkers {

    private final DeliveryCompletionService deliveryCompletionService;
    private final ExceptionHandlingStartService exceptionHandlingStartService;

    /**
     * Wykonuje próbę doręczenia pod adres i zwraca wynik jako zmienne procesu.
     *
     * @param packageId identyfikator paczki
     * @return mapa zawierająca {@code obecny}, {@code ponowic} oraz {@code attemptCount}
     */
    @JobWorker(
            type = "proba_doreczenia_przez_kuriera",
            fetchVariables = {"packageId"},
            timeout = 30_000L,
            retryBackoff = 5_000L
    )
    public Map<String, Object> handleDeliveryAttempt(@Variable Long packageId) {
        log.info("Uruchomiono worker proba_doreczenia_przez_kuriera dla paczki ID: {}.", packageId);
        try {
            DeliveryAttemptResult result = deliveryCompletionService.attemptHomeDelivery(packageId);
            return Map.of(
                    "obecny", result.recipientPresent(),
                    "ponowic", result.retry(),
                    "attemptCount", result.attemptCount()
            );
        } catch (IllegalArgumentException ex) {
            throw CamundaError.jobError(ex.getMessage(), Map.of(), 0, Duration.ZERO, ex);
        }
    }

    /**
     * Umieszcza paczkę w skrytce i zwraca kod odbioru oraz etykietę statusu.
     *
     * @param packageId identyfikator paczki
     * @return mapa zawierająca {@code pickupCode} oraz {@code status}
     */
    @JobWorker(
            type = "wyslanie_kodu_do_odbiorcy",
            fetchVariables = {"packageId"},
            timeout = 30_000L,
            retryBackoff = 5_000L
    )
    public Map<String, Object> handleSendLockerCode(@Variable Long packageId) {
        log.info("Uruchomiono worker wyslanie_kodu_do_odbiorcy dla paczki ID: {}.", packageId);
        try {
            String pickupCode = deliveryCompletionService.placeInLockerAndSendCode(packageId);
            return Map.of(
                    "pickupCode", pickupCode,
                    "status", PackageStatus.IN_LOCKER.getLabel()
            );
        } catch (IllegalArgumentException ex) {
            throw CamundaError.jobError(ex.getMessage(), Map.of(), 0, Duration.ZERO, ex);
        }
    }

    /**
     * Potwierdza doręczenie paczki i zwraca wynik jako zmienne procesu.
     *
     * @param packageId identyfikator paczki
     * @return mapa zawierająca {@code delivered} oraz {@code status}
     */
    @JobWorker(
            type = "wyslanie_potwierdzenia_doreczenia",
            fetchVariables = {"packageId"},
            timeout = 30_000L,
            retryBackoff = 5_000L
    )
    public Map<String, Object> handleSendDeliveryConfirmation(@Variable Long packageId) {
        log.info("Uruchomiono worker wyslanie_potwierdzenia_doreczenia dla paczki ID: {}.", packageId);
        try {
            deliveryCompletionService.confirmDelivery(packageId);
            return Map.of(
                    "delivered", true,
                    "status", PackageStatus.DELIVERED.getLabel()
            );
        } catch (IllegalArgumentException ex) {
            throw CamundaError.jobError(ex.getMessage(), Map.of(), 0, Duration.ZERO, ex);
        }
    }

    /**
     * Przeprowadza procedurę zwrotu paczki, uruchamia podproces {@code Process_ExceptionHandling}
     * i zwraca wynik jako zmienne procesu.
     *
     * @param packageId identyfikator paczki
     * @return mapa zawierająca {@code returned}, {@code status} oraz {@code exceptionProcessInstanceKey}
     */
    @JobWorker(
            type = "procedura_zwrotu",
            fetchVariables = {"packageId"},
            timeout = 30_000L,
            retryBackoff = 5_000L
    )
    public Map<String, Object> handleReturnProcedure(@Variable Long packageId) {
        log.info("Uruchomiono worker procedura_zwrotu dla paczki ID: {}.", packageId);
        try {
            deliveryCompletionService.processReturn(packageId);
            long exceptionProcessInstanceKey = exceptionHandlingStartService.startExceptionHandling(
                    "SYSTEM_DORECZENIE",
                    new ExceptionHandlingStartRequest(packageId, null)
            );
            return Map.of(
                    "returned", true,
                    "status", PackageStatus.RETURNED.getLabel(),
                    "exceptionProcessInstanceKey", exceptionProcessInstanceKey
            );
        } catch (IllegalArgumentException ex) {
            throw CamundaError.jobError(ex.getMessage(), Map.of(), 0, Duration.ZERO, ex);
        }
    }
}
