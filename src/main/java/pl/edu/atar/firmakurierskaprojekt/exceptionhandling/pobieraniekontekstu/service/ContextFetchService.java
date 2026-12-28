package pl.edu.atar.firmakurierskaprojekt.exceptionhandling.pobieraniekontekstu.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pl.edu.atar.firmakurierskaprojekt.exceptionhandling.jpa.DeliveryExceptionEntity;
import pl.edu.atar.firmakurierskaprojekt.exceptionhandling.jpa.DeliveryExceptionRepository;

import java.util.Map;

/**
 * Pobiera kontekst zgłoszenia wyjątku i paczki na potrzeby procesu {@code Process_ExceptionHandling}.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ContextFetchService {

    private final DeliveryExceptionRepository deliveryExceptionRepository;

    @Transactional(readOnly = true)
    public Map<String, Object> fetchContext(Long exceptionId, Long packageId) {
        DeliveryExceptionEntity entity = resolveException(exceptionId, packageId);

        int attempts = 1;
        String size = "M";
        String additionalOptions = "";

        log.info("Pobrano kontekst wyjątku (exceptionId={}, packageId={}, reasonCode={}).",
                entity != null ? entity.getId() : exceptionId,
                packageId,
                entity != null ? entity.getReasonCode() : null);

        return Map.of(
                "liczba_prob", attempts,
                "gabaryt", size,
                "opcje_dodatkowe", additionalOptions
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