package pl.edu.atar.firmakurierskaprojekt.exceptionhandling.odbieraniepaczki.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pl.edu.atar.firmakurierskaprojekt.exceptionhandling.jpa.DeliveryExceptionEntity;
import pl.edu.atar.firmakurierskaprojekt.exceptionhandling.jpa.DeliveryExceptionRepository;
import pl.edu.atar.firmakurierskaprojekt.exceptionhandling.jpa.DeliveryExceptionStatus;

import java.util.Map;

/**
 * Potwierdza odbiór paczki w punkcie PUDO i ustawia status wyjątku na {@code RESOLVED}.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class PickupConfirmationService {

    private final DeliveryExceptionRepository deliveryExceptionRepository;

    @Transactional
    public Map<String, Object> confirmPickup(Long exceptionId, Long packageId) {
        DeliveryExceptionEntity entity = resolveException(exceptionId, packageId);
        if (entity != null) {
            entity.setStatus(DeliveryExceptionStatus.RESOLVED);
            deliveryExceptionRepository.save(entity);
        }

        String status = "Odebrana w punkcie";
        log.info("Potwierdzono odbiór paczki ID: {} w punkcie (status={}).", packageId, status);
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