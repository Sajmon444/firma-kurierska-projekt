package pl.edu.atar.firmakurierskaprojekt.doreczenie.nadaniepaczki.service;

import io.camunda.client.CamundaClient;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.jpa.DeliveryType;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.jpa.PackageEntity;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.jpa.PackageRepository;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.jpa.PackageSize;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.jpa.PackageStatus;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.nadaniepaczki.dto.PackageDispatchRequest;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.nadaniepaczki.dto.PackageSummaryDto;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.nadaniepaczki.dto.UserPackagesResponse;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.odbiorpaczki.service.CourierPickupService;
import pl.edu.atar.firmakurierskaprojekt.userregistration.jpa.UserRepository;
import pl.edu.atar.firmakurierskaprojekt.userregistration.service.UserRegistrationService;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * Waliduje dane przesyłki, uruchamia proces doręczenia w Camundzie 8 (z kompensacją w razie błędu)
 * oraz obsługuje operacje potwierdzenia nadania, odbioru i odczytu przesyłek użytkownika.
 *
 * @author Szymon Pawełczyk
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class PackageDispatchService {

    private static final String PROCESS_ID = "doreczenie_przesylki";
    private static final double MAX_WEIGHT_KG = 1000.0;
    private static final Duration MAX_PLACEMENT_DURATION = Duration.ofDays(3);
    private static final Pattern POSTAL_CODE_PATTERN = Pattern.compile("^\\d{2}-\\d{3}$");

    private final CamundaClient camundaClient;
    private final PackageRepository packageRepository;
    private final UserRepository userRepository;
    private final Clock clock;

    @Value("${app.bpmn.retry-delay:PT24H}")
    private String retryDelay = "PT24H";

    @Value("${app.bpmn.locker-pickup-timeout:PT48H}")
    private String lockerPickupTimeout = "PT48H";

    /**
     * Waliduje dane wejściowe, zapisuje paczkę w bazie danych i uruchamia instancję procesu BPMN.
     * Jeśli start procesu nie powiedzie się, usuwa wcześniej zapisaną paczkę.
     *
     * @param senderLogin login nadawcy
     * @param request     dane przesyłki
     * @return klucz uruchomionej instancji procesu w Camundzie 8
     * @throws IllegalArgumentException gdy dane nadawcy lub przesyłki są niepoprawne
     * @throws IllegalStateException    gdy uruchomienie procesu BPMN zakończy się błędem
     */
    public long startDeliveryProcess(String senderLogin, PackageDispatchRequest request) {
        if (senderLogin == null || senderLogin.isBlank()) {
            throw new IllegalArgumentException("Login nadawcy jest wymagany.");
        }
        if (request == null) {
            throw new IllegalArgumentException("Dane przesyłki są wymagane.");
        }

        String normalizedSender = senderLogin.trim();
        String recipientName = requireNonBlank(request.recipientName(), "Imię i nazwisko odbiorcy jest wymagane.");
        String normalizedPhone = UserRegistrationService.normalizePhone(request.recipientPhone());
        DeliveryType deliveryType = DeliveryType.fromString(request.deliveryType());
        PackageSize packageSize = PackageSize.fromString(request.packageSize());

        if (request.weight() == null || !Double.isFinite(request.weight()) || request.weight() <= 0 || request.weight() > MAX_WEIGHT_KG) {
            throw new IllegalArgumentException("Waga paczki musi być liczbą dodatnią nieprzekraczającą 1000 kg.");
        }

        String street = trimOrNull(request.street());
        String postalCode = trimOrNull(request.postalCode());
        String city = trimOrNull(request.city());
        String lockerCode = trimOrNull(request.lockerCode());
        String lockerCity = trimOrNull(request.lockerCity());

        if (deliveryType == DeliveryType.HOME) {
            requireNonBlank(street, "Ulica i numer domu są wymagane dla dostawy pod adres.");
            requireNonBlank(postalCode, "Kod pocztowy jest wymagany dla dostawy pod adres.");
            if (!POSTAL_CODE_PATTERN.matcher(postalCode).matches()) {
                throw new IllegalArgumentException("Kod pocztowy musi mieć format 00-000.");
            }
            requireNonBlank(city, "Miejscowość jest wymagana dla dostawy pod adres.");
        } else {
            requireNonBlank(lockerCode, "Kod paczkomatu jest wymagany dla dostawy do skrytki.");
            requireNonBlank(lockerCity, "Miejscowość paczkomatu jest wymagana dla dostawy do skrytki.");
        }

        PackageEntity packageEntity = PackageEntity.builder()
                .senderLogin(normalizedSender)
                .recipientName(recipientName)
                .recipientPhone(normalizedPhone)
                .recipientEmail(trimOrNull(request.recipientEmail()))
                .deliveryType(deliveryType)
                .street(street)
                .postalCode(postalCode)
                .city(city)
                .lockerCode(lockerCode)
                .lockerCity(lockerCity)
                .packageSize(packageSize)
                .weight(request.weight())
                .notes(trimOrNull(request.notes()))
                .status(PackageStatus.REGISTERED)
                .createdAt(Instant.now(clock))
                .build();

        packageEntity = packageRepository.save(packageEntity);

        Map<String, Object> variables = new HashMap<>();
        variables.put("packageId", packageEntity.getId());
        variables.put("senderLogin", normalizedSender);
        variables.put("deliveryType", deliveryType.name());
        variables.put("retryDelay", retryDelay);
        variables.put("lockerPickupTimeout", lockerPickupTimeout);

        final long instanceKey;
        try {
            var processInstance = camundaClient.newCreateInstanceCommand()
                    .bpmnProcessId(PROCESS_ID)
                    .latestVersion()
                    .variables(variables)
                    .send()
                    .join();
            instanceKey = processInstance.getProcessInstanceKey();
        } catch (RuntimeException ex) {
            // Kompensacja dual-write: nie zostawiamy osieroconej paczki bez procesu BPMN
            packageRepository.deleteById(packageEntity.getId());
            throw new IllegalStateException("Nie udało się uruchomić procesu doręczenia w silniku Camunda 8.", ex);
        }

        packageRepository.updateProcessInstanceKey(packageEntity.getId(), instanceKey);
        log.info("Rozpoczęto proces doręczenia paczki (ID paczki: {}, ID instancji Camunda: {}).",
                packageEntity.getId(), instanceKey);
        return instanceKey;
    }

    /**
     * Sprawdza podstawowe parametry paczki i oznacza ją jako opłaconą, jeśli nadal ma status {@link PackageStatus#REGISTERED}.
     *
     * @param packageId identyfikator paczki
     * @throws IllegalArgumentException gdy paczka nie istnieje lub ma niepoprawne parametry
     */
    @Transactional
    public void confirmParametersAndPayment(Long packageId) {
        PackageEntity packageEntity = packageRepository.getByIdOrThrow(packageId);

        if (packageEntity.getWeight() <= 0 || packageEntity.getDeliveryType() == null) {
            throw new IllegalArgumentException("Niepoprawne parametry paczki o ID: " + packageId);
        }

        if (packageEntity.getStatus() != PackageStatus.REGISTERED) {
            return;
        }

        packageEntity.setStatus(PackageStatus.PAID);
        log.info("Zatwierdzono parametry i opłacono zlecenie dla paczki ID: {}.", packageId);
    }

    /**
     * Zapisuje fakt umieszczenia paczki w punkcie nadania, jeśli nie przekroczono limitu 3 dni od utworzenia.
     *
     * @param packageId  identyfikator paczki
     * @param actorLogin login użytkownika potwierdzającego nadanie
     * @return zaktualizowany widok przesyłki
     * @throws IllegalArgumentException gdy użytkownik nie jest nadawcą paczki lub paczka nie istnieje
     * @throws IllegalStateException    gdy przekroczono limit 3 dni
     */
    @Transactional
    public PackageSummaryDto recordPackagePlacedInPoint(Long packageId, String actorLogin) {
        PackageEntity pkg = packageRepository.getByIdOrThrow(packageId);
        if (actorLogin != null && !pkg.getSenderLogin().equals(actorLogin.trim())) {
            throw new IllegalArgumentException("Brak uprawnień do potwierdzenia nadania tej przesyłki.");
        }
        if (pkg.getPlacedAt() != null) {
            return PackageSummaryDto.from(pkg);
        }
        Instant now = Instant.now(clock);
        Instant base = pkg.getCreatedAt() != null ? pkg.getCreatedAt() : now;
        if (Duration.between(base, now).compareTo(MAX_PLACEMENT_DURATION) > 0) {
            pkg.setStatus(PackageStatus.CANCELLED);
            throw new IllegalStateException("Przekroczono limit 3 dni na umieszczenie paczki w punkcie.");
        }
        pkg.setPlacedAt(now);
        pkg.setStatus(PackageStatus.PLACED_IN_POINT);
        return PackageSummaryDto.from(pkg);
    }

    /**
     * Rejestruje odbiór paczki z punktu przez kuriera, o ile nie minął termin odbioru.
     *
     * @param packageId identyfikator paczki
     * @return zaktualizowany widok przesyłki
     * @throws IllegalStateException gdy termin odbioru już upłynął
     */
    @Transactional
    public PackageSummaryDto recordCourierPickup(Long packageId) {
        PackageEntity pkg = packageRepository.getByIdOrThrow(packageId);
        if (pkg.getStatus() == PackageStatus.PICKED_UP) {
            return PackageSummaryDto.from(pkg);
        }
        Instant now = Instant.now(clock);
        Instant placedAt = pkg.getPlacedAt() != null ? pkg.getPlacedAt() : pkg.getCreatedAt();
        Instant deadline = CourierPickupService.calculatePickupDeadline(placedAt != null ? placedAt : now, clock.getZone());
        if (now.isAfter(deadline)) {
            pkg.setStatus(PackageStatus.PICKUP_EXPIRED);
            throw new IllegalStateException("Przekroczono termin odbioru paczki przez kuriera.");
        }
        pkg.setStatus(PackageStatus.PICKED_UP);
        return PackageSummaryDto.from(pkg);
    }

    /**
     * Zwraca paczki nadane przez podanego użytkownika.
     *
     * @param login login użytkownika
     * @return lista paczek nadanych lub pusta lista dla pustego loginu
     */
    @Transactional(readOnly = true)
    public List<PackageEntity> getSentPackages(String login) {
        if (login == null || login.isBlank()) {
            return Collections.emptyList();
        }
        return packageRepository.findBySenderLoginOrderByIdDesc(login.trim());
    }

    /**
     * Zwraca paczki adresowane na numer telefonu użytkownika, nadane przez inne osoby.
     *
     * @param login login użytkownika
     * @return lista paczek oczekiwanych lub pusta lista, gdy użytkownik nie istnieje
     */
    @Transactional(readOnly = true)
    public List<PackageEntity> getExpectedPackages(String login) {
        if (login == null || login.isBlank()) {
            return Collections.emptyList();
        }
        return userRepository.findByLogin(login.trim())
                .map(user -> packageRepository.findByRecipientPhoneAndSenderLoginNotOrderByIdDesc(
                        user.getPhone(), user.getLogin()))
                .orElse(Collections.emptyList());
    }

    /**
     * Buduje zestawienie paczek nadanych i oczekiwanych w postaci obiektu DTO.
     *
     * @param login login użytkownika
     * @return odpowiedź z listami przesyłek użytkownika
     */
    @Transactional(readOnly = true)
    public UserPackagesResponse getUserPackagesSummary(String login) {
        String trimmed = login != null ? login.trim() : "";
        List<PackageSummaryDto> sent = getSentPackages(trimmed).stream()
                .map(PackageSummaryDto::from)
                .toList();
        List<PackageSummaryDto> expected = getExpectedPackages(trimmed).stream()
                .map(PackageSummaryDto::from)
                .toList();
        return new UserPackagesResponse(trimmed, sent, expected);
    }

    private static String requireNonBlank(String value, String message) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(message);
        }
        return value.trim();
    }

    private static String trimOrNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
