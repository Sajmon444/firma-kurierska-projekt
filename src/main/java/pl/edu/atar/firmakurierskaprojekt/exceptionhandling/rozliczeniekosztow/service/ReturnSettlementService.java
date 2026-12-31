package pl.edu.atar.firmakurierskaprojekt.exceptionhandling.rozliczeniekosztow.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.zakonczeniedoreczenia.service.DeliveryCompletionService;
import pl.edu.atar.firmakurierskaprojekt.exceptionhandling.jpa.DeliveryExceptionEntity;
import pl.edu.atar.firmakurierskaprojekt.exceptionhandling.jpa.DeliveryExceptionRepository;
import pl.edu.atar.firmakurierskaprojekt.exceptionhandling.jpa.DeliveryExceptionStatus;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Finalizuje procedurę zwrotu przesyłki do nadawcy: generuje numer dokumentu rozliczenia,
 * oznacza zgłoszenie wyjątku jako {@link DeliveryExceptionStatus#RETURNED} oraz synchronizuje
 * status przesyłki w tabeli {@code packages} i zwalnia obciążenie kuriera.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ReturnSettlementService {

    private final DeliveryExceptionRepository deliveryExceptionRepository;
    private final DeliveryCompletionService deliveryCompletionService;

    /**
     * Rozlicza i zamyka zwrot przesyłki w bazie danych.
     *
     * @param exceptionId opcjonalny identyfikator zgłoszenia wyjątku
     * @param packageId   identyfikator przesyłki
     * @return mapa zawierająca końcowy opis statusu ({@code status}) oraz numer dokumentu ({@code dokument_rozliczenia})
     * @throws IllegalArgumentException gdy zgłoszenie wyjątku lub przesyłka nie istnieje
     */
    @Transactional
    public Map<String, Object> settleReturn(Long exceptionId, Long packageId) {
        DeliveryExceptionEntity entity = deliveryExceptionRepository.resolveOrThrow(exceptionId, packageId);
        entity.setStatus(DeliveryExceptionStatus.RETURNED);
        deliveryExceptionRepository.save(entity);

        deliveryCompletionService.processReturn(entity.getPackageId());

        String document = "ZW-" + entity.getPackageId();
        String status = "Zwrócona i rozliczona";
        log.info("Rozliczono zwrot paczki ID: {} (dokument={}, status={}).", entity.getPackageId(), document, status);

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("status", status);
        result.put("dokument_rozliczenia", document);
        return result;
    }
}