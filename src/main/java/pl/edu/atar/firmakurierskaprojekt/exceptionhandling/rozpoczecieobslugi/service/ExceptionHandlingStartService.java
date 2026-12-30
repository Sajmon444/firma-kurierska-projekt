package pl.edu.atar.firmakurierskaprojekt.exceptionhandling.rozpoczecieobslugi.service;

import io.camunda.client.CamundaClient;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pl.edu.atar.firmakurierskaprojekt.exceptionhandling.jpa.DeliveryExceptionEntity;
import pl.edu.atar.firmakurierskaprojekt.exceptionhandling.jpa.DeliveryExceptionRepository;
import pl.edu.atar.firmakurierskaprojekt.exceptionhandling.jpa.DeliveryExceptionStatus;
import pl.edu.atar.firmakurierskaprojekt.exceptionhandling.rozpoczecieobslugi.dto.ExceptionHandlingStartRequest;
import pl.edu.atar.firmakurierskaprojekt.exceptionhandling.rozpoczecieobslugi.dto.ExceptionHandlingSummaryDto;

import java.time.Clock;
import java.time.Instant;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Waliduje żądanie rozpoczęcia obsługi wyjątku, zapisuje je w bazie i uruchamia proces
 * {@code Process_ExceptionHandling} w Camundzie 8. Gdy start procesu zakończy się błędem,
 * usuwa zapisany wcześniej rekord (kompensacja dual-write).
 *
 * @author Szymon Pawełczek
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ExceptionHandlingStartService {

    /** ID procesu z pliku {@code bpmn/Exception_handling.bpmn}. */
    public static final String PROCESS_ID = "Process_ExceptionHandling";

    private static final int MAX_REASON_CODE_LENGTH = 100;

    private final CamundaClient camundaClient;
    private final DeliveryExceptionRepository deliveryExceptionRepository;
    private final Clock clock;

    /**
     * Waliduje dane wejściowe, zapisuje zgłoszenie wyjątku w bazie i uruchamia instancję
     * {@code Process_ExceptionHandling} w Camundzie 8. Przy błędzie po stronie Camundy cofa zapis.
     *
     * @param reportedByLogin login osoby zgłaszającej wyjątek
     * @param request         dane inicjujące obsługę wyjątku
     * @return klucz instancji procesu w Camundzie 8
     * @throws IllegalArgumentException gdy login lub dane wejściowe są niepoprawne
     * @throws IllegalStateException    gdy nie uda się uruchomić procesu w Camundzie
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
        String reasonCode = trimOrNull(request.reasonCode());
        if (reasonCode != null && reasonCode.length() > MAX_REASON_CODE_LENGTH) {
            throw new IllegalArgumentException("Kod przyczyny nie może przekraczać 100 znaków.");
        }

        DeliveryExceptionEntity entity = DeliveryExceptionEntity.builder()
                .packageId(request.packageId())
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
     * Zwraca zgłoszenia wyjątków powiązane z podaną paczką.
     *
     * @param packageId identyfikator paczki
     * @return lista zgłoszeń albo pusta lista dla niepoprawnego ID paczki
     */
    @Transactional(readOnly = true)
    public List<ExceptionHandlingSummaryDto> getExceptionsForPackage(Long packageId) {
        if (packageId == null || packageId <= 0) {
            return Collections.emptyList();
        }
        return deliveryExceptionRepository.findByPackageIdOrderByIdDesc(packageId).stream()
                .map(ExceptionHandlingSummaryDto::from)
                .toList();
    }

    private static String trimOrNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
