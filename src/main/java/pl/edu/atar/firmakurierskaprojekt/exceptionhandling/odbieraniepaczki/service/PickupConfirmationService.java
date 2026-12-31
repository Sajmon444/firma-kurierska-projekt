package pl.edu.atar.firmakurierskaprojekt.exceptionhandling.odbieraniepaczki.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.zakonczeniedoreczenia.service.DeliveryCompletionService;
import pl.edu.atar.firmakurierskaprojekt.exceptionhandling.jpa.DeliveryExceptionEntity;
import pl.edu.atar.firmakurierskaprojekt.exceptionhandling.jpa.DeliveryExceptionRepository;
import pl.edu.atar.firmakurierskaprojekt.exceptionhandling.jpa.DeliveryExceptionStatus;

import java.util.Map;

/**
 * Finalizuje odbiór przesyłki z punktu PUDO po otrzymaniu wiadomości {@code Message_Odebrano}:
 * oznacza zgłoszenie wyjątku jako {@link DeliveryExceptionStatus#RESOLVED} oraz potwierdza
 * doręczenie przesyłki w tabeli {@code packages}.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class PickupConfirmationService {

    private final DeliveryExceptionRepository deliveryExceptionRepository;
    private final DeliveryCompletionService deliveryCompletionService;

    /**
     * Utrwala odbiór przesyłki w punkcie PUDO i aktualizuje stan paczki oraz zgłoszenia wyjątku.
     *
     * @param exceptionId opcjonalny identyfikator zgłoszenia wyjątku
     * @param packageId   identyfikator przesyłki
     * @return mapa zawierająca końcowy opis statusu ({@code status})
     * @throws IllegalArgumentException gdy zgłoszenie wyjątku lub przesyłka nie istnieje
     */
    @Transactional
    public Map<String, Object> confirmPickup(Long exceptionId, Long packageId) {
        DeliveryExceptionEntity entity = deliveryExceptionRepository.resolveOrThrow(exceptionId, packageId);
        entity.setStatus(DeliveryExceptionStatus.RESOLVED);
        deliveryExceptionRepository.save(entity);

        deliveryCompletionService.confirmDelivery(entity.getPackageId());

        String status = "Odebrana w punkcie";
        log.info("Potwierdzono odbiór paczki ID: {} w punkcie (status={}).", entity.getPackageId(), status);
        return Map.of("status", status);
    }
}