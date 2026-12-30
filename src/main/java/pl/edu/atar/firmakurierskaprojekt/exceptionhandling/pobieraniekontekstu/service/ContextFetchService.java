package pl.edu.atar.firmakurierskaprojekt.exceptionhandling.pobieraniekontekstu.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.jpa.PackageEntity;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.jpa.PackageRepository;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.jpa.PackageSize;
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
    private final PackageRepository packageRepository;

    @Transactional(readOnly = true)
    public Map<String, Object> fetchContext(Long exceptionId, Long packageId) {
        DeliveryExceptionEntity entity = resolveException(exceptionId, packageId);
        Long resolvedPackageId = entity != null ? entity.getPackageId() : packageId;

        int attempts = 0;
        String size = "M";

        if (resolvedPackageId != null) {
            PackageEntity pkg = packageRepository.findById(resolvedPackageId).orElse(null);
            if (pkg != null) {
                attempts = pkg.getDeliveryAttempts();
                size = mapPackageSize(pkg.getPackageSize());
            }
        }

        String additionalOptions = "";

        log.info("Pobrano kontekst wyjątku (exceptionId={}, packageId={}, reasonCode={}, attempts={}, size={}).",
                entity != null ? entity.getId() : exceptionId,
                resolvedPackageId,
                entity != null ? entity.getReasonCode() : null,
                attempts,
                size);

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

    private String mapPackageSize(PackageSize size) {
        if (size == null) {
            return "M";
        }
        return switch (size) {
            case SMALL -> "S";
            case MEDIUM -> "M";
            case LARGE -> "L";
        };
    }
}