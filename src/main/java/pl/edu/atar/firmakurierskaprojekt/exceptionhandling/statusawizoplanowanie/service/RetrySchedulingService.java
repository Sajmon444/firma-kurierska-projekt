package pl.edu.atar.firmakurierskaprojekt.exceptionhandling.statusawizoplanowanie.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pl.edu.atar.firmakurierskaprojekt.exceptionhandling.jpa.DeliveryExceptionEntity;
import pl.edu.atar.firmakurierskaprojekt.exceptionhandling.jpa.DeliveryExceptionRepository;
import pl.edu.atar.firmakurierskaprojekt.exceptionhandling.jpa.DeliveryExceptionStatus;

import java.util.Map;

/**
 * Ustawia status wyjątku na {@code RETRY_SCHEDULED} i zwraca status ponowienia doręczenia.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class RetrySchedulingService {

    private final DeliveryExceptionRepository deliveryExceptionRepository;

    @Transactional
    public Map<String, Object> scheduleRetry(Long exceptionId, Long packageId) {
        DeliveryExceptionEntity entity = resolveException(exceptionId, packageId);
        if (entity != null) {
            entity.setStatus(DeliveryExceptionStatus.RETRY_SCHEDULED);
            deliveryExceptionRepository.save(entity);
        }

        String status = "Zaplanowano ponowienie";
        log.info("Zaplanowano ponowienie doręczenia dla paczki ID: {} (status={}).", packageId, status);
        return Map.of("status", status);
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