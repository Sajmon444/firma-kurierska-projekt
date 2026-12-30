package pl.edu.atar.firmakurierskaprojekt.rules;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.kie.api.runtime.KieContainer;
import pl.edu.atar.firmakurierskaprojekt.config.DroolsConfig;
import pl.edu.atar.firmakurierskaprojekt.exceptionhandling.ewaluacjaregul.service.ExceptionRulesService;
import pl.edu.atar.firmakurierskaprojekt.reklamacja.ewaluacjaregul.service.ClaimRulesService;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class DroolsRulesTest {

    private static ClaimRulesService claimRulesService;
    private static ExceptionRulesService exceptionRulesService;

    @BeforeAll
    static void setUp() {
        KieContainer container = new DroolsConfig().kieContainer();
        claimRulesService = new ClaimRulesService(container);
        exceptionRulesService = new ExceptionRulesService(container);
    }

    @Test
    void damageValidFastTrack() {
        var res = claimRulesService.validate("DAMAGE", Map.of(
                "claimCategory", "DAMAGE",
                "protokol", true,
                "dniOdDoreczenia", 3,
                "wycena", 250.0
        ));
        assertEquals(true, res.get("poprawna"));
        assertEquals(true, res.get("formalRequirementsMet"));
        assertEquals(true, res.get("claimEligibleForFastTrack"));
    }

    @Test
    void lossValidAfter30Days() {
        var res = claimRulesService.validate("LOSS", Map.of(
                "claimCategory", "LOSS",
                "statusTrackingu", "NIEDORECZONA",
                "dniOdNadania", 35
        ));
        assertEquals(true, res.get("claimEligibleForFastTrack"));
    }

    @Test
    void delayValidAfterSla() {
        var res = claimRulesService.validate("DELAY", Map.of(
                "claimCategory", "DELAY",
                "gwarantowanaGodzina", true,
                "minutyPoSLA", 15
        ));
        assertEquals(true, res.get("claimEligibleForFastTrack"));
    }

    @Test
    void claimMissingDataFallbackDoesNotThrow() {
        var res = claimRulesService.validate("DAMAGE", Map.of("claimCategory", "DAMAGE"));
        assertNotNull(res.get("ruleEvaluationSummary"));
    }

    @Test
    void exceptionRedirectAndRetryAndReturn() {
        assertEquals("PRZEKIEROWANIE", exceptionRulesService.evaluatePath(1L, 10L, Map.of(
                "kod_przyczyny", "PRZEKIEROWANIE",
                "gabaryt", "M"
        )));
        assertEquals("PONOWIENIE", exceptionRulesService.evaluatePath(2L, 10L, Map.of(
                "kod_przyczyny", "NIEOBECNY",
                "liczba_prob", 1
        )));
        assertEquals("ZWROT", exceptionRulesService.evaluatePath(3L, 10L, Map.of(
                "kod_przyczyny", "NIEOBECNY",
                "liczba_prob", 2
        )));
    }
}