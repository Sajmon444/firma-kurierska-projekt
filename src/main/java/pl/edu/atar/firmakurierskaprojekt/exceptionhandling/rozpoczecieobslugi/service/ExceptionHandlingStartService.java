package pl.edu.atar.firmakurierskaprojekt.exceptionhandling.rozpoczecieobslugi.service;

import io.camunda.client.CamundaClient;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.jpa.PackageEntity;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.jpa.PackageRepository;
import pl.edu.atar.firmakurierskaprojekt.exceptionhandling.jpa.DeliveryExceptionEntity;
import pl.edu.atar.firmakurierskaprojekt.exceptionhandling.jpa.DeliveryExceptionRepository;
import pl.edu.atar.firmakurierskaprojekt.exceptionhandling.jpa.DeliveryExceptionStatus;
import pl.edu.atar.firmakurierskaprojekt.exceptionhandling.rozpoczecieobslugi.dto.ExceptionHandlingStartRequest;
import pl.edu.atar.firmakurierskaprojekt.exceptionhandling.rozpoczecieobslugi.dto.ExceptionHandlingSummaryDto;
import pl.edu.atar.firmakurierskaprojekt.userregistration.jpa.UserRepository;

import java.time.Clock;
import java.time.Instant;
import java.util.Collections;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Waliduje zgłoszenia wyjątków doręczenia (istnienie przesyłki, uprawnienia zgłaszającego, dozwolony
 * kod przyczyny oraz brak aktywnego duplikatu), uruchamia podproces {@code Process_ExceptionHandling}
 * w Camundzie 8 z kompensacją zapisu oraz obsługuje publikację wiadomości potwierdzającej odbiór
 * przesyłki z punktu PUDO ({@code Message_Odebrano}).
 *
 * @author Szymon Pawełczek
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ExceptionHandlingStartService {

    /** Identyfikator definicji procesu BPMN w pliku {@code bpmn/Exception_handling.bpmn}. */
    public static final String PROCESS_ID = "Process_ExceptionHandling";

    /** Nazwa wiadomości BPMN potwierdzającej odebranie paczki z punktu PUDO przed upływem czasu. */
    public static final String PUDO_PICKUP_MESSAGE = "Message_Odebrano";

    /** Techniczny identyfikator zgłaszającego używany przy automatycznym wywołaniu z procesu doręczenia. */
    public static final String SYSTEM_REPORTER = "SYSTEM_DORECZENIE";

    /** Zbiór obsługiwanych kodów przyczyn niepowodzenia doręczenia zgodny z regułami {@code wyjatki.drl}. */
    public static final Set<String> ALLOWED_REASON_CODES = Set.of(
            "NIEOBECNY",
            "ODBIORCA_NIEOBECNY",
            "PRZEKIEROWANIE",
            "ODMOWA",
            "BRAK_DOSTEPU",
            "ZWROT"
    );

    private static final int MAX_REASON_CODE_LENGTH = 100;
    private static final Set<DeliveryExceptionStatus> ACTIVE_EXCEPTION_STATUSES = EnumSet.of(
            DeliveryExceptionStatus.REPORTED,
            DeliveryExceptionStatus.EVALUATED,
            DeliveryExceptionStatus.REDIRECTED,
            DeliveryExceptionStatus.RETURN_INITIATED
    );

    private final CamundaClient camundaClient;
    private final DeliveryExceptionRepository deliveryExceptionRepository;
    private final PackageRepository packageRepository;
    private final UserRepository userRepository;
    private final Clock clock;

    /**
     * Weryfikuje dane wejściowe oraz uprawnienia do przesyłki, zapisuje zgłoszenie wyjątku w bazie
     * i uruchamia instancję {@code Process_ExceptionHandling} w Camundzie 8. W przypadku błędu startu
     * procesu usuwa utworzony rekord z bazy danych.
     *
     * @param reportedByLogin login zgłaszającego (kurier przypisany do paczki, nadawca, odbiorca lub konto systemowe)
     * @param request         dane inicjujące obsługę wyjątku
     * @return klucz uruchomionej instancji procesu w Camundzie 8
     * @throws IllegalArgumentException gdy dane wejściowe są niepoprawne, kod przyczyny jest nieobsługiwany,
     *                                  paczka nie istnieje lub zgłaszający nie ma do niej uprawnień
     * @throws IllegalStateException    gdy dla paczki trwa już aktywna obsługa wyjątku lub start procesu w Camundzie zawiedzie
     */
    public long startExceptionHandling(String reportedByLogin, ExceptionHandlingStartRequest request) {
        if (reportedByLogin == null || reportedByLogin.isBlank()) {
            throw new IllegalArgumentException("Login zgłaszającego jest wymagany.");
        }
        if (request == null) {
            throw new IllegalArgumentException("Dane zgłoszenia wyjątku są wymagane.");
        }
        if (request.packageId() == null || request.packageId() <= 0) {
            throw new IllegalArgumentException("Identyfikator paczki musi być liczbą dodatnią.");
        }

        String normalizedLogin = reportedByLogin.trim();
        String reasonCode = normalizeAndValidateReasonCode(request.reasonCode());
        if (reasonCode == null && SYSTEM_REPORTER.equals(normalizedLogin)) {
            reasonCode = "NIEOBECNY";
        }

        PackageEntity pkg = packageRepository.getByIdOrThrow(request.packageId());
        if (!isAuthorizedForPackage(pkg, normalizedLogin)) {
            throw new IllegalArgumentException("Brak uprawnień do zgłoszenia wyjątku dla tej przesyłki.");
        }
        if (deliveryExceptionRepository.existsByPackageIdAndStatusIn(pkg.getId(), ACTIVE_EXCEPTION_STATUSES)) {
            throw new IllegalStateException("Dla tej przesyłki trwa już aktywna obsługa wyjątku.");
        }

        DeliveryExceptionEntity entity = DeliveryExceptionEntity.builder()
                .packageId(pkg.getId())
                .reportedByLogin(normalizedLogin)
                .reasonCode(reasonCode)
                .status(DeliveryExceptionStatus.REPORTED)
                .createdAt(Instant.now(clock))
                .build();

        entity = deliveryExceptionRepository.save(entity);

        Map<String, Object> variables = new HashMap<>();
        variables.put("exceptionId", entity.getId());
        variables.put("id_paczki", entity.getPackageId());
        variables.put("reportedByLogin", normalizedLogin);
        if (pkg.getSenderLogin() != null && !pkg.getSenderLogin().isBlank()) {
            variables.put("nadawca", pkg.getSenderLogin());
        }
        if (reasonCode != null) {
            variables.put("kod_przyczyny", reasonCode);
        }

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
            // Kompensacja dual-write: nie zostawiamy osieroconego zgłoszenia bez procesu BPMN
            deliveryExceptionRepository.deleteById(entity.getId());
            throw new IllegalStateException("Nie udało się uruchomić procesu obsługi wyjątku w silniku Camunda 8.", ex);
        }

        deliveryExceptionRepository.updateProcessInstanceKey(entity.getId(), instanceKey);
        log.info("Rozpoczęto proces obsługi wyjątku (ID zgłoszenia: {}, ID paczki: {}, ID instancji Camunda: {}).",
                entity.getId(), entity.getPackageId(), instanceKey);
        return instanceKey;
    }

    /**
     * Weryfikuje kod PIN odbioru przesyłki przekierowanej do punktu PUDO i publikuje wiadomość
     * {@code Message_Odebrano} skorelowaną po tekstowym identyfikatorze paczki do silnika Camunda 8.
     *
     * @param packageId      identyfikator odbieranej przesyłki
     * @param pickupCode     6-cyfrowy kod PIN odbioru
     * @param requesterLogin login użytkownika potwierdzającego odbiór (odbiorca lub nadawca)
     * @throws IllegalArgumentException gdy paczka nie istnieje, użytkownik nie ma uprawnień lub kod PIN jest błędny
     * @throws IllegalStateException    gdy przesyłka nie oczekuje obecnie na odbiór w punkcie PUDO lub zawiedzie publikacja wiadomości
     */
    public void confirmPudoPickup(Long packageId, String pickupCode, String requesterLogin) {
        if (requesterLogin == null || requesterLogin.isBlank()) {
            throw new IllegalArgumentException("Login użytkownika jest wymagany.");
        }
        if (packageId == null || packageId <= 0) {
            throw new IllegalArgumentException("Identyfikator paczki musi być liczbą dodatnią.");
        }

        PackageEntity pkg = packageRepository.getByIdOrThrow(packageId);
        if (!isSenderOrRecipient(pkg, requesterLogin.trim())) {
            throw new IllegalArgumentException("Brak uprawnień do potwierdzenia odbioru tej przesyłki.");
        }

        DeliveryExceptionEntity exception = deliveryExceptionRepository.resolveOrThrow(null, pkg.getId());
        if (exception.getStatus() != DeliveryExceptionStatus.REDIRECTED) {
            throw new IllegalStateException("Przesyłka nie oczekuje na odbiór w punkcie PUDO.");
        }

        String normalizedPin = trimOrNull(pickupCode);
        if (normalizedPin == null || pkg.getPickupCode() == null || !pkg.getPickupCode().equals(normalizedPin)) {
            throw new IllegalArgumentException("Nieprawidłowy kod PIN odbioru przesyłki.");
        }

        try {
            camundaClient.newPublishMessageCommand()
                    .messageName(PUDO_PICKUP_MESSAGE)
                    .correlationKey(String.valueOf(pkg.getId()))
                    .variables(Map.of("exceptionId", exception.getId(), "id_paczki", pkg.getId()))
                    .send()
                    .join();
        } catch (RuntimeException ex) {
            throw new IllegalStateException("Nie udało się opublikować potwierdzenia odbioru w silniku Camunda 8.", ex);
        }

        log.info("Opublikowano wiadomość {} dla paczki ID: {} (zgłoszenie wyjątku ID: {}).",
                PUDO_PICKUP_MESSAGE, pkg.getId(), exception.getId());
    }

    /**
     * Zwraca zgłoszenia wyjątków utworzone przez podanego użytkownika.
     *
     * @param reportedByLogin login użytkownika
     * @return lista zgłoszeń albo pusta lista dla pustego loginu
     */
    @Transactional(readOnly = true)
    public List<ExceptionHandlingSummaryDto> getExceptionsForUser(String reportedByLogin) {
        if (reportedByLogin == null || reportedByLogin.isBlank()) {
            return Collections.emptyList();
        }
        return deliveryExceptionRepository.findByReportedByLoginOrderByIdDesc(reportedByLogin.trim()).stream()
                .map(ExceptionHandlingSummaryDto::from)
                .toList();
    }

    /**
     * Zwraca zgłoszenia wyjątków powiązane ze wskazaną przesyłką po zweryfikowaniu uprawnień użytkownika.
     *
     * @param packageId      identyfikator przesyłki
     * @param requesterLogin login użytkownika wysyłającego zapytanie
     * @return lista zgłoszeń wyjątków dla paczki posortowana od najnowszych
     * @throws IllegalArgumentException gdy identyfikator paczki lub login jest niepoprawny, paczka nie istnieje
     *                                  lub użytkownik nie jest jej nadawcą, odbiorcą ani przypisanym kurierem
     */
    @Transactional(readOnly = true)
    public List<ExceptionHandlingSummaryDto> getExceptionsForPackage(Long packageId, String requesterLogin) {
        if (requesterLogin == null || requesterLogin.isBlank()) {
            throw new IllegalArgumentException("Login użytkownika jest wymagany.");
        }
        if (packageId == null || packageId <= 0) {
            throw new IllegalArgumentException("Identyfikator paczki musi być liczbą dodatnią.");
        }

        PackageEntity pkg = packageRepository.getByIdOrThrow(packageId);
        if (!isAuthorizedForPackage(pkg, requesterLogin.trim())) {
            throw new IllegalArgumentException("Brak uprawnień do odczytu wyjątków tej przesyłki.");
        }

        return deliveryExceptionRepository.findByPackageIdOrderByIdDesc(pkg.getId()).stream()
                .map(ExceptionHandlingSummaryDto::from)
                .toList();
    }

    private boolean isAuthorizedForPackage(PackageEntity pkg, String login) {
        if (SYSTEM_REPORTER.equals(login)) {
            return true;
        }
        if (pkg.getAssignedCourier() != null && pkg.getAssignedCourier().equalsIgnoreCase(login)) {
            return true;
        }
        return isSenderOrRecipient(pkg, login);
    }

    private boolean isSenderOrRecipient(PackageEntity pkg, String login) {
        if (login.equals(pkg.getSenderLogin())) {
            return true;
        }
        if (pkg.getRecipientPhone() == null || pkg.getRecipientPhone().isBlank()) {
            return false;
        }
        return userRepository.findByLogin(login)
                .map(user -> pkg.getRecipientPhone().equals(user.getPhone()))
                .orElse(false);
    }

    private static String normalizeAndValidateReasonCode(String rawReasonCode) {
        String trimmed = trimOrNull(rawReasonCode);
        if (trimmed == null) {
            return null;
        }
        if (trimmed.length() > MAX_REASON_CODE_LENGTH) {
            throw new IllegalArgumentException("Kod przyczyny nie może przekraczać 100 znaków.");
        }
        String upper = trimmed.toUpperCase(Locale.ROOT);
        if (!ALLOWED_REASON_CODES.contains(upper)) {
            throw new IllegalArgumentException("Nieobsługiwany kod przyczyny niepowodzenia: " + upper);
        }
        return upper;
    }

    private static String trimOrNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
