package pl.edu.atar.firmakurierskaprojekt.doreczenie.doreczaniedodomu.service;

import io.camunda.client.CamundaClient;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.jpa.CourierRepository;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.jpa.PackageEntity;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.jpa.PackageRepository;

import java.security.SecureRandom;
import java.time.Instant;
import java.util.Map;

/**
 * Symuluje w profilu deweloperskim ({@code dev}) próby doręczenia paczki pod adres domowy
 * (wraz z pętlą ponowienia) oraz przekazanie przesyłki za kodem PIN lub podpisem.
 *
 * @author Szymon Pawełczyk
 */
@Slf4j
@Service
@Profile("dev")
@RequiredArgsConstructor
public class DevHomeDeliveryService implements HomeDeliveryService {

    private static final int MAX_ATTEMPTS = 2;
    private static final SecureRandom RANDOM = new SecureRandom();

    private final PackageRepository packageRepository;
    private final CourierRepository courierRepository;
    private final CamundaClient camundaClient;

    /**
     * Losuje obecność odbiorcy podczas próby doręczenia (maksymalnie 2 próby z symulacją
     * odczekania 24h w razie nieobecności) i zapisuje liczbę prób w bazie danych.
     *
     * @param packageId identyfikator paczki w bazie danych
     * @return wynik próby doręczenia ({@code obecny} oraz {@code ponowic}) dla bramek Camundy
     * @throws IllegalArgumentException gdy paczka o podanym identyfikatorze nie istnieje
     */
    @Override
    public HomeDeliveryAttemptResult attemptDelivery(Long packageId) {
        PackageEntity packageEntity = packageRepository.findById(packageId)
                .orElseThrow(() -> new IllegalArgumentException("Nie znaleziono paczki o ID: " + packageId));

        for (int attempt = 1; attempt <= MAX_ATTEMPTS; attempt++) {
            packageEntity.setDeliveryAttempts(attempt);
            int simulatedArrivalMinutes = 15 + RANDOM.nextInt(180);
            boolean recipientPresent = RANDOM.nextInt(100) < 65;

            log.info("Próba doręczenia #{} paczki ID {} (symulowany czas dojazdu: {} min) — odbiorca obecny: {}.",
                    attempt, packageId, simulatedArrivalMinutes, recipientPresent);

            if (recipientPresent) {
                packageRepository.save(packageEntity);
                return new HomeDeliveryAttemptResult(true, false);
            }

            if (attempt < MAX_ATTEMPTS) {
                packageEntity.setStatus("Awizowana (ponowna próba)");
                packageRepository.save(packageEntity);
                log.info("Odbiorca nieobecny dla paczki ID {}. Symulacja odczekania 24h przed próbą #{}.",
                        packageId, attempt + 1);
            }
        }

        packageEntity.setStatus("Niedostarczona (zwrot)");
        packageRepository.save(packageEntity);
        log.warn("Wyczerpano limit {} prób doręczenia dla paczki ID {}. Przesyłka kierowana do zwrotu.",
                MAX_ATTEMPTS, packageId);
        return new HomeDeliveryAttemptResult(false, false);
    }

    /**
     * Symuluje podanie kodu PIN lub złożenie podpisu u kuriera, oznacza paczkę jako {@code Odebrana},
     * zmniejsza obciążenie kuriera o jeden i zamyka zadanie użytkownika w Camundzie 8.
     *
     * @param userTaskKey        identyfikator zadania użytkownika w silniku Camunda
     * @param processInstanceKey identyfikator instancji procesu w silniku Camunda
     */
    @Override
    public void completeHandover(long userTaskKey, long processInstanceKey) {
        PackageEntity packageEntity = packageRepository.findByProcessInstanceKey(processInstanceKey)
                .orElse(null);

        if (packageEntity == null) {
            log.warn("Nie znaleziono paczki dla instancji procesu Camunda ID: {}.", processInstanceKey);
            return;
        }

        int simulatedHandoverMinutes = 1 + RANDOM.nextInt(10);
        boolean usedPin = RANDOM.nextBoolean();
        String method = usedPin ? "PIN" : "PODPIS";

        String courierName = packageEntity.getAssignedCourier();
        packageEntity.setDeliveredByCourier(courierName);
        packageEntity.setDeliveredAt(Instant.now());
        packageEntity.setStatus("Odebrana");
        packageRepository.save(packageEntity);

        if (courierName != null && !courierName.isBlank()) {
            courierRepository.findByName(courierName).ifPresent(courier -> {
                courier.setCurrentLoad(Math.max(0, courier.getCurrentLoad() - 1));
                courierRepository.save(courier);
                log.info("Kurier '{}' przekazał paczkę ID {} ({}, czas: {} min). Obciążenie kuriera: {}/{}.",
                        courierName, packageEntity.getId(), method, simulatedHandoverMinutes,
                        courier.getCurrentLoad(), courier.getMaxCapacity());
            });
        }

        camundaClient.newCompleteUserTaskCommand(userTaskKey)
                .variables(Map.of(
                        "delivered", true,
                        "confirmationMethod", method
                ))
                .send()
                .join();

        log.info("Zakończono UserTask_PodanieKoduLubPodpisu dla paczki ID {} (metoda: {}). Status: 'Odebrana'.",
                packageEntity.getId(), method);
    }
}
