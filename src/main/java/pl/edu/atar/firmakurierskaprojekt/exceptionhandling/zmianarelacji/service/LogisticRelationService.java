package pl.edu.atar.firmakurierskaprojekt.exceptionhandling.zmianarelacji.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.jpa.PackageEntity;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.jpa.PackageRepository;
import pl.edu.atar.firmakurierskaprojekt.exceptionhandling.jpa.DeliveryExceptionEntity;
import pl.edu.atar.firmakurierskaprojekt.exceptionhandling.jpa.DeliveryExceptionRepository;
import pl.edu.atar.firmakurierskaprojekt.exceptionhandling.jpa.DeliveryExceptionStatus;

import java.util.Map;

/**
 * Zmienia relację logistyczną zwracanej przesyłki: oznacza zgłoszenie wyjątku statusem
 * {@link DeliveryExceptionStatus#RETURN_INITIATED} oraz wyznacza pierwotnego nadawcę
 * z encji {@link PackageEntity} jako odbiorcę zwrotu.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class LogisticRelationService {

    private final DeliveryExceptionRepository deliveryExceptionRepository;
    private final PackageRepository packageRepository;

    /**
     * Przypisuje pierwotnego nadawcę przesyłki jako odbiorcę w transporcie powrotnym
     * i aktualizuje rekord przesyłki oraz zgłoszenia wyjątku w bazie danych.
     *
     * @param exceptionId opcjonalny identyfikator zgłoszenia wyjątku
     * @param packageId   identyfikator przesyłki
     * @param variables   zmienne procesu (opcjonalnie zawierające zmienną {@code nadawca})
     * @return mapa zawierająca login odbiorcy zwrotu w zmiennej {@code odbiorca}
     * @throws IllegalArgumentException gdy zgłoszenie wyjątku lub przesyłka nie istnieje
     */
    @Transactional
    public Map<String, Object> changeRecipientToSender(Long exceptionId, Long packageId, Map<String, Object> variables) {
        DeliveryExceptionEntity entity = deliveryExceptionRepository.resolveOrThrow(exceptionId, packageId);
        PackageEntity pkg = packageRepository.getByIdOrThrow(entity.getPackageId());

        entity.setStatus(DeliveryExceptionStatus.RETURN_INITIATED);
        deliveryExceptionRepository.save(entity);

        String recipient = pkg.getSenderLogin();
        if (recipient == null || recipient.isBlank()) {
            Object fromVars = variables != null ? variables.get("nadawca") : null;
            recipient = fromVars != null && !fromVars.toString().isBlank()
                    ? fromVars.toString().trim()
                    : "Nadawca";
        }

        pkg.setRecipientName(recipient);
        packageRepository.save(pkg);

        log.info("Zmieniono odbiorcę zwrotu dla paczki ID: {} na nadawcę '{}'.", pkg.getId(), recipient);
        return Map.of("odbiorca", recipient);
    }
}