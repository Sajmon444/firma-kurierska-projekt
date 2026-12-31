package pl.edu.atar.firmakurierskaprojekt.exceptionhandling.ewaluacjaregul.service;

import lombok.extern.slf4j.Slf4j;
import org.kie.api.runtime.KieContainer;
import org.kie.api.runtime.KieSession;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pl.edu.atar.firmakurierskaprojekt.exceptionhandling.jpa.DeliveryExceptionEntity;
import pl.edu.atar.firmakurierskaprojekt.exceptionhandling.jpa.DeliveryExceptionRepository;
import pl.edu.atar.firmakurierskaprojekt.exceptionhandling.jpa.DeliveryExceptionStatus;

import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

/**
 * Ewaluuje reguły biznesowe Drools ({@code rules/wyjatki.drl}) wyznaczające ścieżkę obsługi
 * nieudanego doręczenia ({@code PRZEKIEROWANIE}, {@code PONOWIENIE} lub {@code ZWROT})
 * oraz zapisuje ślad ewaluacji ({@link DeliveryExceptionStatus#EVALUATED}) w bazie danych.
 */
@Slf4j
@Service
public class ExceptionRulesService {

    private final KieContainer kieContainer;
    private final DeliveryExceptionRepository deliveryExceptionRepository;

    /**
     * Tworzy serwis ewaluacji reguł wyjątków z dostępem do kontenera Drools oraz repozytorium wyjątków.
     *
     * @param kieContainer                skompilowany kontener reguł Drools
     * @param deliveryExceptionRepository repozytorium zgłoszeń wyjątków
     */
    @Autowired
    public ExceptionRulesService(
            KieContainer kieContainer,
            DeliveryExceptionRepository deliveryExceptionRepository
    ) {
        this.kieContainer = kieContainer;
        this.deliveryExceptionRepository = deliveryExceptionRepository;
    }

    /**
     * Konstruktor pomocniczy do izolowanych testów reguł bez warstwy bazy danych.
     *
     * @param kieContainer skompilowany kontener reguł Drools
     */
    public ExceptionRulesService(KieContainer kieContainer) {
        this(kieContainer, null);
    }

    /**
     * Wyznacza ścieżkę postępowania dla zgłoszenia wyjątku na podstawie kodu przyczyny,
     * liczby dotychczasowych prób oraz gabarytu paczki.
     *
     * @param exceptionId opcjonalny identyfikator zgłoszenia wyjątku
     * @param packageId   identyfikator przesyłki
     * @param variables   zmienne procesu przekazane do zadania regułowego
     * @return nazwa wyznaczonej ścieżki ({@code PRZEKIEROWANIE}, {@code PONOWIENIE} albo {@code ZWROT})
     * @throws IllegalArgumentException gdy wskazane zgłoszenie wyjątku nie istnieje w bazie
     */
    @Transactional
    public String evaluatePath(Long exceptionId, Long packageId, Map<String, Object> variables) {
        Map<String, Object> safeVars = variables != null ? variables : Map.of();
        DeliveryExceptionEntity entity = resolveEntityIfRepositoryPresent(exceptionId, packageId);

        String reasonCode = normalizeUpper(safeVars.get("kod_przyczyny"));
        if (reasonCode == null && entity != null) {
            reasonCode = normalizeUpper(entity.getReasonCode());
        }
        String size = normalizeUpper(safeVars.get("gabaryt"));
        Integer attempts = toInteger(safeVars.get("liczba_prob"));

        Map<String, Object> facts = new LinkedHashMap<>();
        facts.put("rodzaj", "PACZKA");
        if (reasonCode != null) {
            facts.put("kod_przyczyny", reasonCode);
        }
        if (size != null) {
            facts.put("gabaryt", size);
        }
        if (attempts != null) {
            facts.put("liczba_prob", attempts);
        }

        int firedRules;
        KieSession kieSession = kieContainer.newKieSession();
        try {
            kieSession.insert(facts);
            firedRules = kieSession.fireAllRules();
        } finally {
            kieSession.dispose();
        }

        String sciezka = facts.get("sciezka") != null
                ? facts.get("sciezka").toString()
                : "ZWROT";

        if (entity != null) {
            if (entity.getReasonCode() == null && reasonCode != null) {
                entity.setReasonCode(reasonCode);
            }
            entity.setStatus(DeliveryExceptionStatus.EVALUATED);
            deliveryExceptionRepository.save(entity);
        }

        log.info("Ewaluacja Drools dla wyjątków (exceptionId={}, id_paczki={}): firedRules={}, kod_przyczyny={}, liczba_prob={}, sciezka={}",
                exceptionId, packageId, firedRules, reasonCode, attempts, sciezka);

        return sciezka;
    }

    private DeliveryExceptionEntity resolveEntityIfRepositoryPresent(Long exceptionId, Long packageId) {
        if (deliveryExceptionRepository == null) {
            return null;
        }
        if (exceptionId != null) {
            return deliveryExceptionRepository.getByIdOrThrow(exceptionId);
        }
        if (packageId != null) {
            return deliveryExceptionRepository.findByPackageIdOrderByIdDesc(packageId).stream()
                    .findFirst()
                    .orElse(null);
        }
        return null;
    }

    private static String normalizeUpper(Object value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.toString().trim();
        return trimmed.isEmpty() ? null : trimmed.toUpperCase(Locale.ROOT);
    }

    private static Integer toInteger(Object value) {
        if (value == null) {
            return null;
        }
        if (value instanceof Number n) {
            return n.intValue();
        }
        try {
            return Integer.parseInt(value.toString().trim());
        } catch (NumberFormatException ex) {
            return null;
        }
    }
}