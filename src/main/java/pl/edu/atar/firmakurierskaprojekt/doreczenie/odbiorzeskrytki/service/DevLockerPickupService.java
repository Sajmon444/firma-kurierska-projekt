package pl.edu.atar.firmakurierskaprojekt.doreczenie.odbiorzeskrytki.service;

import io.camunda.client.CamundaClient;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.jpa.PackageEntity;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.jpa.PackageRepository;

import java.security.SecureRandom;
import java.time.Instant;
import java.util.Map;

/**
 * Symuluje w tle odbiór paczki ze skrytki automatu paczkowego przez odbiorcę
 * w profilu deweloperskim ({@code dev}), losując czas odbioru względem limitu 48 godzin.
 *
 * @author Szymon Pawełczyk
 */
@Slf4j
@Service
@Profile("dev")
@RequiredArgsConstructor
public class DevLockerPickupService implements LockerPickupService {

    private static final int MAX_LOCKER_HOURS = 48;
    private static final int MAX_SIMULATED_HOURS = 72;
    private static final SecureRandom RANDOM = new SecureRandom();

    private final PackageRepository packageRepository;
    private final CamundaClient camundaClient;

    /**
     * Losuje symulowany czas odbioru paczki ze skrytki (od 1 do 72 godzin).
     * Jeśli odbiorca zmieści się w limicie 48 godzin, kończy zadanie użytkownika w Camundzie
     * i zmienia status paczki na {@code Odebrana}. Po przekroczeniu 48 godzin oznacza paczkę
     * jako nieodebraną i anuluje instancję procesu.
     *
     * @param userTaskKey        identyfikator zadania użytkownika w silniku Camunda
     * @param processInstanceKey identyfikator instancji procesu w silniku Camunda
     * @return {@code true}, jeśli paczka została odebrana w limicie 48 godzin, w przeciwnym razie {@code false}
     */
    @Override
    public boolean processLockerPickup(long userTaskKey, long processInstanceKey) {
        PackageEntity packageEntity = packageRepository.findByProcessInstanceKey(processInstanceKey)
                .orElse(null);

        if (packageEntity == null) {
            log.warn("Nie znaleziono paczki dla instancji procesu Camunda ID: {}.", processInstanceKey);
            return false;
        }

        int simulatedHours = 1 + RANDOM.nextInt(MAX_SIMULATED_HOURS);
        log.info("Symulowany czas odbioru paczki ID {} ze skrytki: {} godz. (limit: {} godz.).",
                packageEntity.getId(), simulatedHours, MAX_LOCKER_HOURS);

        if (simulatedHours <= MAX_LOCKER_HOURS) {
            packageEntity.setStatus("Odebrana");
            packageEntity.setDeliveredAt(Instant.now());
            packageRepository.save(packageEntity);

            String pickupCode = packageEntity.getPickupCode() != null ? packageEntity.getPickupCode() : "";
            camundaClient.newCompleteUserTaskCommand(userTaskKey)
                    .variables(Map.of(
                            "pickedUpFromLocker", true,
                            "enteredPickupCode", pickupCode
                    ))
                    .send()
                    .join();

            log.info("Odbiorca wprowadził kod {} i odebrał paczkę ID {} ze skrytki w terminie. Status: 'Odebrana'.",
                    pickupCode, packageEntity.getId());
            return true;
        }

        packageEntity.setStatus("Nieodebrana ze skrytki (zwrot)");
        packageRepository.save(packageEntity);

        camundaClient.newCancelInstanceCommand(processInstanceKey).send().join();
        log.warn("Przekroczono limit 48h dla paczki ID {}. Status: 'Nieodebrana ze skrytki (zwrot)', anulowano instancję procesu {}.",
                packageEntity.getId(), processInstanceKey);
        return false;
    }
}
