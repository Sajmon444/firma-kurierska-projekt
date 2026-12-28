package pl.edu.atar.firmakurierskaprojekt.exceptionhandling.rozliczeniekosztow.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pl.edu.atar.firmakurierskaprojekt.exceptionhandling.jpa.DeliveryExceptionEntity;
import pl.edu.atar.firmakurierskaprojekt.exceptionhandling.jpa.DeliveryExceptionRepository;
import pl.edu.atar.firmakurierskaprojekt.exceptionhandling.jpa.DeliveryExceptionStatus;

import java.util.HashMap;
import java.util.Map;

/**
 * Generuje dokument rozliczenia zwrotu i ustawia status wyjątku na {@code RETURNED}.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ReturnSettlementService {

    private final DeliveryExceptionRepository deliveryExceptionRepository;

    @Transactional
    public Map<String, Object> settleReturn(Long exceptionId, Long packageId) {
        DeliveryExceptionEntity entity = resolveException(exceptionId, packageId);
        if (entity != null) {
            entity.setStatus(DeliveryExceptionStatus.RETURNED);
            deliveryExceptionRepository.save(entity);
        }

        String document = "ZW-" + packageId;
        String status = "Zwrócona i rozliczona";
        log.info("Rozliczono zwrot paczki ID: {} (dokument={}, status={}).", packageId, document, status);

        Map<String, Object> result = new HashMap<>();
        result.put("status", status);
        result.put("dokument_rozliczenia", document);
        return result;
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