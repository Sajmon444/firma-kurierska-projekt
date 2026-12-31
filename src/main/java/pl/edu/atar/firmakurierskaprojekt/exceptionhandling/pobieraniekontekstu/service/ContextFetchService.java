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
 * Pobiera z bazy danych parametry przesyłki (dotychczasową liczbę prób doręczenia, gabaryt
 * oraz opcje dodatkowe) na potrzeby ewaluacji reguł w podprocesie {@code Process_ExceptionHandling}.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ContextFetchService {

    private final DeliveryExceptionRepository deliveryExceptionRepository;
    private final PackageRepository packageRepository;

    /**
     * Odczytuje kontekst przesyłki powiązanej ze zgłoszeniem wyjątku i zwraca go jako zmienne procesu.
     *
     * @param exceptionId opcjonalny identyfikator zgłoszenia wyjątku
     * @param packageId   identyfikator przesyłki
     * @return mapa zawierająca zmienne {@code liczba_prob}, {@code gabaryt} oraz {@code opcje_dodatkowe}
     * @throws IllegalArgumentException gdy wskazane zgłoszenie wyjątku lub przesyłka nie istnieje
     */
    @Transactional(readOnly = true)
    public Map<String, Object> fetchContext(Long exceptionId, Long packageId) {
        DeliveryExceptionEntity entity = exceptionId != null
                ? deliveryExceptionRepository.getByIdOrThrow(exceptionId)
                : (packageId != null
                        ? deliveryExceptionRepository.findByPackageIdOrderByIdDesc(packageId).stream().findFirst().orElse(null)
                        : null);

        Long resolvedPackageId = entity != null ? entity.getPackageId() : packageId;
        PackageEntity pkg = packageRepository.getByIdOrThrow(resolvedPackageId);

        int attempts = pkg.getDeliveryAttempts();
        String size = mapPackageSize(pkg.getPackageSize());
        String additionalOptions = pkg.getNotes() != null ? pkg.getNotes().trim() : "";

        log.info("Pobrano kontekst wyjątku (exceptionId={}, packageId={}, reasonCode={}, attempts={}, size={}).",
                entity != null ? entity.getId() : null,
                pkg.getId(),
                entity != null ? entity.getReasonCode() : null,
                attempts,
                size);

        return Map.of(
                "liczba_prob", attempts,
                "gabaryt", size,
                "opcje_dodatkowe", additionalOptions
        );
    }

    private static String mapPackageSize(PackageSize size) {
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