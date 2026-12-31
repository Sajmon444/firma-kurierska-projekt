package pl.edu.atar.firmakurierskaprojekt.exceptionhandling.wysylkapowiadomieniapin.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.jpa.PackageEntity;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.jpa.PackageRepository;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.jpa.PackageStatus;
import pl.edu.atar.firmakurierskaprojekt.exceptionhandling.jpa.DeliveryExceptionEntity;
import pl.edu.atar.firmakurierskaprojekt.exceptionhandling.jpa.DeliveryExceptionRepository;
import pl.edu.atar.firmakurierskaprojekt.exceptionhandling.jpa.DeliveryExceptionStatus;

import java.security.SecureRandom;
import java.util.Map;

/**
 * Rejestruje przekierowanie przesyłki do punktu PUDO lub automatu, w sposób idempotentny przypisuje
 * 6-cyfrowy kod odbioru na encji {@link PackageEntity} oraz ustawia status zgłoszenia wyjątku
 * na {@link DeliveryExceptionStatus#REDIRECTED}.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class PudoNotificationService {

    private static final SecureRandom RANDOM = new SecureRandom();

    private final DeliveryExceptionRepository deliveryExceptionRepository;
    private final PackageRepository packageRepository;

    /**
     * Utrwala w bazie awizację przesyłki w punkcie PUDO wraz z kodem PIN odbioru (bez wypisywania
     * kodu PIN do logów aplikacyjnych).
     *
     * @param exceptionId opcjonalny identyfikator zgłoszenia wyjątku
     * @param packageId   identyfikator przesyłki
     * @return mapa zawierająca status awizacji ({@code status})
     * @throws IllegalArgumentException gdy zgłoszenie wyjątku lub przesyłka nie istnieje
     */
    @Transactional
    public Map<String, Object> notifyAndAssignPin(Long exceptionId, Long packageId) {
        DeliveryExceptionEntity entity = deliveryExceptionRepository.resolveOrThrow(exceptionId, packageId);
        PackageEntity pkg = packageRepository.getByIdOrThrow(entity.getPackageId());

        if (pkg.getPickupCode() == null || pkg.getPickupCode().isBlank()) {
            pkg.setPickupCode(String.format("%06d", RANDOM.nextInt(1_000_000)));
        }
        pkg.setStatus(PackageStatus.IN_LOCKER);
        packageRepository.save(pkg);

        entity.setStatus(DeliveryExceptionStatus.REDIRECTED);
        deliveryExceptionRepository.save(entity);

        String status = "W punkcie";
        log.info("Zapisano awizację PUDO i przypisano kod odbioru dla paczki ID: {} (status={}).", pkg.getId(), status);

        return Map.of("status", status);
    }
}