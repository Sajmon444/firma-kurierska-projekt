package pl.edu.atar.firmakurierskaprojekt.exceptionhandling.ewaluacjaregul.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pl.edu.atar.firmakurierskaprojekt.exceptionhandling.jpa.DeliveryExceptionEntity;
import pl.edu.atar.firmakurierskaprojekt.exceptionhandling.jpa.DeliveryExceptionRepository;
import pl.edu.atar.firmakurierskaprojekt.exceptionhandling.jpa.DeliveryExceptionStatus;

import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * Wyznacza ścieżkę obsługi wyjątku (Drools / reguły fallback) i aktualizuje status na {@code EVALUATED}.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ExceptionRulesService {

    private static final Set<String> PUDO_SIZES = Set.of("S", "M", "L");

    private final DeliveryExceptionRepository deliveryExceptionRepository;

    @Transactional
    public String evaluatePath(Long exceptionId, Long packageId, Map<String, Object> variables) {
        String reasonCode = Objects.toString(variables.get("kod_przyczyny"), "NIEOBECNY")
                .trim()
                .toUpperCase(Locale.ROOT);
        int attempts = variables.get("liczba_prob") instanceof Number n ? n.intValue() : 1;
        String size = Objects.toString(variables.get("gabaryt"), "M").trim().toUpperCase(Locale.ROOT);

        String path = resolvePath(reasonCode, attempts, size);

        DeliveryExceptionEntity entity = resolveException(exceptionId, packageId);
        if (entity != null) {
            if (entity.getReasonCode() == null || entity.getReasonCode().isBlank()) {
                entity.setReasonCode(reasonCode);
            }
            entity.setStatus(DeliveryExceptionStatus.EVALUATED);
            deliveryExceptionRepository.save(entity);
        }

        log.info("Wyznaczono ścieżkę {} dla wyjątku (exceptionId={}, packageId={}, reasonCode={}, attempts={}).",
                path, exceptionId, packageId, reasonCode, attempts);
        return path;
    }

    private String resolvePath(String reasonCode, int attempts, String size) {
        if ("PRZEKIEROWANIE".equals(reasonCode) && PUDO_SIZES.contains(size)) {
            return "PRZEKIEROWANIE";
        }
        if ("NIEOBECNY".equals(reasonCode) && attempts < 2) {
            return "PONOWIENIE";
        }
        return "ZWROT";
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