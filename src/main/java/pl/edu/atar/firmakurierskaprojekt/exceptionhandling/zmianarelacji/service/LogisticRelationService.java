package pl.edu.atar.firmakurierskaprojekt.exceptionhandling.zmianarelacji.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pl.edu.atar.firmakurierskaprojekt.exceptionhandling.jpa.DeliveryExceptionEntity;
import pl.edu.atar.firmakurierskaprojekt.exceptionhandling.jpa.DeliveryExceptionRepository;
import pl.edu.atar.firmakurierskaprojekt.exceptionhandling.jpa.DeliveryExceptionStatus;

import java.util.Map;
import java.util.Objects;

/**
 * Ustawia status wyjątku na {@code RETURN_INITIATED} i wyznacza nadawcę jako odbiorcę zwrotu.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class LogisticRelationService {

    private final DeliveryExceptionRepository deliveryExceptionRepository;

    @Transactional
    public Map<String, Object> changeRecipientToSender(Long exceptionId, Long packageId, Map<String, Object> variables) {
        DeliveryExceptionEntity entity = resolveException(exceptionId, packageId);
        if (entity != null) {
            entity.setStatus(DeliveryExceptionStatus.RETURN_INITIATED);
            deliveryExceptionRepository.save(entity);
        }

        Object sender = variables.get("nadawca");
        if (sender == null && entity != null) {
            sender = entity.getReportedByLogin();
        }
        String recipient = Objects.toString(sender, "Nadawca");

        log.info("Zmieniono odbiorcę zwrotu dla paczki ID: {} na {}.", packageId, recipient);
        return Map.of("odbiorca", recipient);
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