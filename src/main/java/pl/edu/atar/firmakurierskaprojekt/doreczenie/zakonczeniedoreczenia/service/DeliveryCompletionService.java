package pl.edu.atar.firmakurierskaprojekt.doreczenie.zakonczeniedoreczenia.service;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.jpa.CourierRepository;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.jpa.PackageEntity;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.jpa.PackageRepository;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.jpa.PackageStatus;

import java.security.SecureRandom;
import java.util.function.BooleanSupplier;

/**
 * Obsługuje końcowe etapy doręczenia po wydaniu paczki kurierowi: próby doręczenia pod adres (z limitem prób),
 * wygenerowanie kodu do skrytki, potwierdzenie odbioru oraz procedurę zwrotu ze zwolnieniem obciążenia kuriera.
 *
 * @author Szymon Pawełczyk
 */
@Slf4j
@Service
public class DeliveryCompletionService {

    /** Maksymalna liczba prób doręczenia paczki pod adres domowy. */
    public static final int MAX_HOME_DELIVERY_ATTEMPTS = 2;
    private static final SecureRandom RANDOM = new SecureRandom();

    /**
     * Wynik pojedynczej próby doręczenia pod adres.
     *
     * @param recipientPresent czy odbiorca był obecny
     * @param retry            czy należy ponowić próbę doręczenia
     * @param attemptCount     łączna liczba wykonanych prób
     */
    public record DeliveryAttemptResult(boolean recipientPresent, boolean retry, int attemptCount) {
    }

    private final PackageRepository packageRepository;
    private final CourierRepository courierRepository;
    private final BooleanSupplier recipientPresenceSupplier;

    /**
     * Tworzy serwis z domyślną symulacją obecności odbiorcy (75% szans).
     *
     * @param packageRepository repozytorium paczek
     * @param courierRepository repozytorium kurierów
     */
    @Autowired
    public DeliveryCompletionService(PackageRepository packageRepository, CourierRepository courierRepository) {
        this(packageRepository, courierRepository, () -> RANDOM.nextInt(100) < 75);
    }

    /**
     * Tworzy serwis z własnym źródłem decyzji o obecności odbiorcy.
     *
     * @param packageRepository         repozytorium paczek
     * @param courierRepository         repozytorium kurierów
     * @param recipientPresenceSupplier dostawca informacji o obecności odbiorcy
     */
    public DeliveryCompletionService(
            PackageRepository packageRepository,
            CourierRepository courierRepository,
            BooleanSupplier recipientPresenceSupplier
    ) {
        this.packageRepository = packageRepository;
        this.courierRepository = courierRepository;
        this.recipientPresenceSupplier = recipientPresenceSupplier;
    }

    /**
     * Zapisuje kolejną próbę doręczenia pod adres i zwraca jej wynik.
     *
     * @param packageId identyfikator paczki
     * @return wynik próby doręczenia
     */
    @Transactional
    public DeliveryAttemptResult attemptHomeDelivery(Long packageId) {
        PackageEntity pkg = packageRepository.getByIdOrThrow(packageId);

        if (pkg.getStatus() == PackageStatus.DELIVERED) {
            return new DeliveryAttemptResult(true, false, pkg.getDeliveryAttempts());
        }

        int attempt = pkg.getDeliveryAttempts() + 1;
        pkg.setDeliveryAttempts(attempt);

        boolean present = recipientPresenceSupplier.getAsBoolean();
        boolean retry = !present && attempt < MAX_HOME_DELIVERY_ATTEMPTS;
        packageRepository.save(pkg);

        log.info("Próba doręczenia #{} dla paczki ID {}: obecny={}, ponowić={}.",
                attempt, packageId, present, retry);
        return new DeliveryAttemptResult(present, retry, attempt);
    }

    /**
     * Generuje 6-cyfrowy kod odbioru, zapisuje go przy paczce i ustawia status {@link PackageStatus#IN_LOCKER}.
     * Jeśli kod już istnieje, zwraca go bez ponownego generowania.
     *
     * @param packageId identyfikator paczki
     * @return 6-cyfrowy kod odbioru ze skrytki
     */
    @Transactional
    public String placeInLockerAndSendCode(Long packageId) {
        PackageEntity pkg = packageRepository.getByIdOrThrow(packageId);

        if (pkg.getPickupCode() != null && !pkg.getPickupCode().isBlank()) {
            return pkg.getPickupCode();
        }

        String code = String.format("%06d", RANDOM.nextInt(1_000_000));
        pkg.setPickupCode(code);
        pkg.setStatus(PackageStatus.IN_LOCKER);
        packageRepository.save(pkg);

        log.info("Umieszczono paczkę ID {} w skrytce {} i wysłano kod odbioru do odbiorcy.",
                packageId, pkg.getLockerCode());
        return code;
    }

    /**
     * Oznacza paczkę jako doręczoną i zwalnia obciążenie przypisanego kuriera.
     *
     * @param packageId identyfikator paczki
     */
    @Transactional
    public void confirmDelivery(Long packageId) {
        PackageEntity pkg = packageRepository.getByIdOrThrow(packageId);

        if (pkg.getStatus() == PackageStatus.DELIVERED) {
            return;
        }

        pkg.setStatus(PackageStatus.DELIVERED);
        packageRepository.save(pkg);
        releaseCourierCapacity(pkg);
        log.info("Doręczono paczkę ID {} i wysłano potwierdzenie do nadawcy '{}'.",
                packageId, pkg.getSenderLogin());
    }

    /**
     * Oznacza paczkę jako zwróconą i zwalnia obciążenie przypisanego kuriera.
     *
     * @param packageId identyfikator paczki
     */
    @Transactional
    public void processReturn(Long packageId) {
        PackageEntity pkg = packageRepository.getByIdOrThrow(packageId);

        if (pkg.getStatus() == PackageStatus.RETURNED) {
            return;
        }

        pkg.setStatus(PackageStatus.RETURNED);
        packageRepository.save(pkg);
        releaseCourierCapacity(pkg);
        log.info("Przeprowadzono procedurę zwrotu paczki ID {}. Status zmieniony na 'Zwrócona'.", packageId);
    }

    private void releaseCourierCapacity(PackageEntity pkg) {
        if (pkg.getAssignedCourier() != null && !pkg.getAssignedCourier().isBlank()) {
            courierRepository.decrementLoadByName(pkg.getAssignedCourier());
        }
    }
}
