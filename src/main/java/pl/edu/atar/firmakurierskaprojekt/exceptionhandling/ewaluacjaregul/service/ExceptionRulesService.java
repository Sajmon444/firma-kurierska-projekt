package pl.edu.atar.firmakurierskaprojekt.exceptionhandling.ewaluacjaregul.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.kie.api.runtime.KieContainer;
import org.kie.api.runtime.KieSession;
import org.springframework.stereotype.Service;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Ewaluacja reguł wyjątków doręczenia z wykorzystaniem Drools.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ExceptionRulesService {

    private final KieContainer kieContainer;

    public String evaluatePath(Long exceptionId, Long packageId, Map<String, Object> variables) {
        Map<String, Object> facts = new LinkedHashMap<>(variables);
        facts.putIfAbsent("rodzaj", "PACZKA");

        int firedRules = 0;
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

        log.info("Ewaluacja Drools dla wyjątków (exceptionId={}, id_paczki={}): firedRules={}, kod_przyczyny={}, liczba_prob={}, sciezka={}",
                exceptionId, packageId, firedRules, facts.get("kod_przyczyny"), facts.get("liczba_prob"), sciezka);

        return sciezka;
    }
}