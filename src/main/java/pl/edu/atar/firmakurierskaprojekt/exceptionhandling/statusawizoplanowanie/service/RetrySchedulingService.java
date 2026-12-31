package pl.edu.atar.firmakurierskaprojekt.exceptionhandling.statusawizoplanowanie.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.jpa.PackageEntity;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.jpa.PackageRepository;
import pl.edu.atar.firmakurierskaprojekt.exceptionhandling.jpa.DeliveryExceptionEntity;
import pl.edu.atar.firmakurierskaprojekt.exceptionhandling.jpa.DeliveryExceptionRepository;
import pl.edu.atar.firmakurierskaprojekt.exceptionhandling.jpa.DeliveryExceptionStatus;

import java.util.Map;

/**
 * Inkrementuje licznik prób doręczenia na encji {@link PackageEntity} oraz oznacza zgłoszenie
 * wyjątku statusem {@link DeliveryExceptionStatus#RETRY_SCHEDULED}, umożliwiając przejście do zwrotu
 * przy kolejnym niepowodzeniu.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class RetrySchedulingService {

    private final DeliveryExceptionRepository deliveryExceptionRepository;
    private final PackageRepository packageRepository;

    /**
     * Zwiększa liczbę wykonanych prób doręczenia paczki i rejestruje zaplanowanie ponownej próby.
     *
     * @param exceptionId opcjonalny identyfikator zgłoszenia wyjątku
     * @param packageId   identyfikator przesyłki
     * @return mapa zawierająca opis statusu ({@code status}) oraz zaktualizowaną liczbę prób ({@code liczba_prob})
     * @throws IllegalArgumentException gdy zgłoszenie wyjątku lub przesyłka nie istnieje
     */
    @Transactional
    public Map<String, Object> scheduleRetry(Long exceptionId, Long packageId) {
        DeliveryExceptionEntity entity = deliveryExceptionRepository.resolveOrThrow(exceptionId, packageId);
        PackageEntity pkg = packageRepository.getByIdOrThrow(entity.getPackageId());

        int updatedAttempts = pkg.getDeliveryAttempts() + 1;
        pkg.setDeliveryAttempts(updatedAttempts);
        packageRepository.save(pkg);

        entity.setStatus(DeliveryExceptionStatus.RETRY_SCHEDULED);
        deliveryExceptionRepository.save(entity);

        String status = "Zaplanowano ponowienie";
        log.info("Zaplanowano ponowienie doręczenia dla paczki ID: {} (status={}, liczba_prob={}).",
                pkg.getId(), status, updatedAttempts);
        return Map.of(
                "status", status,
                "liczba_prob", updatedAttempts
        );
    }
}