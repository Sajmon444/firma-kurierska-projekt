package pl.edu.atar.firmakurierskaprojekt.doreczenie.potwierdzeniedoreczenia.worker;

import io.camunda.client.annotation.JobWorker;
import io.camunda.client.annotation.Variable;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.potwierdzeniedoreczenia.service.DeliveryConfirmationService;

import java.util.Map;

/**
 * Obsługuje zadanie serwisowe wysłania potwierdzenia doręczenia do nadawcy
 * przed zakończeniem procesu doręczenia przesyłki.
 *
 * @author Szymon Pawełczyk
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class DeliveryConfirmationWorker {

    private final DeliveryConfirmationService deliveryConfirmationService;

    /**
     * Wykonuje zadanie {@code wyslanie_potwierdzenia_doreczenia}, potwierdzając doręczenie
     * i umożliwiając przejście procesu do zdarzenia końcowego {@code EndEvent_OdebraniePaczki}.
     *
     * @param packageId identyfikator paczki przekazany w zmiennych procesu
     * @return mapa zmiennych wyjściowych przekazywana do silnika Camunda
     */
    @JobWorker(type = "wyslanie_potwierdzenia_doreczenia")
    public Map<String, Object> handleDeliveryConfirmation(@Variable Long packageId) {
        log.info("Uruchomiono worker wyslanie_potwierdzenia_doreczenia dla paczki ID: {}.", packageId);
        deliveryConfirmationService.sendDeliveryConfirmation(packageId);
        return Map.of(
                "deliveryConfirmed", true,
                "status", "Odebrana"
        );
    }
}
