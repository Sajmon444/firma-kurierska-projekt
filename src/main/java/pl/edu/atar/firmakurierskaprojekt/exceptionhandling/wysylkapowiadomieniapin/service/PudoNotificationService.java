package pl.edu.atar.firmakurierskaprojekt.exceptionhandling.wysylkapowiadomieniapin.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pl.edu.atar.firmakurierskaprojekt.exceptionhandling.jpa.DeliveryExceptionEntity;
import pl.edu.atar.firmakurierskaprojekt.exceptionhandling.jpa.DeliveryExceptionRepository;
import pl.edu.atar.firmakurierskaprojekt.exceptionhandling.jpa.DeliveryExceptionStatus;

import java.security.SecureRandom;
import java.util.Map;

/**
 * Zapisuje awizację w punkcie PUDO, generuje PIN i ustawia status wyjątku na {@code REDIRECTED}.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class PudoNotificationService {

    private static final SecureRandom RANDOM = new SecureRandom();

    private final DeliveryExceptionRepository deliveryExceptionRepository;

    @Transactional
    public Map<String, Object> notifyAndAssignPin(Long exceptionId, Long packageId) {
        DeliveryExceptionEntity entity = resolveException(exceptionId, packageId);
        if (entity != null) {
            entity.setStatus(DeliveryExceptionStatus.REDIRECTED);
            deliveryExceptionRepository.save(entity);
        }

        int pin = 100_000 + RANDOM.nextInt(900_000);
        String status = "W punkcie";
        log.info("Zapisano awizację PUDO dla paczki ID: {} (status={}, pin={}).", packageId, status, pin);

        return Map.of(
                "status", status,
                "pin", pin
        );
    }

    private DeliveryExceptionEntity resolveException(Long exceptionId, Long packageId) {
        if (exceptionId != null) {
            return deliveryExceptionRepository.getByIdOrThrow(exceptionId);
        }
        if (packageId != null) {
            return deliveryExceptionRepository.findByPackageIdOrderByIdDesc(packageId)
                    .stream()
                    .findFirst()
                    .orElse(null);
        }
        return null;
    }
}