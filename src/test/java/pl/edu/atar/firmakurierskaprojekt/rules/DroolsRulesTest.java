package pl.edu.atar.firmakurierskaprojekt.rules;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.kie.api.runtime.KieContainer;
import pl.edu.atar.firmakurierskaprojekt.config.DroolsConfig;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.jpa.PackageEntity;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.jpa.PackageRepository;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.jpa.PackageStatus;
import pl.edu.atar.firmakurierskaprojekt.exceptionhandling.ewaluacjaregul.service.ExceptionRulesService;
import pl.edu.atar.firmakurierskaprojekt.reklamacja.ewaluacjaregul.service.ClaimRulesService;
import pl.edu.atar.firmakurierskaprojekt.reklamacja.jpa.ClaimEntity;
import pl.edu.atar.firmakurierskaprojekt.reklamacja.jpa.ClaimRepository;
import pl.edu.atar.firmakurierskaprojekt.reklamacja.jpa.ClaimStatus;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@Tag("common")
class DroolsRulesTest {

    private static final KieContainer CONTAINER = new DroolsConfig().kieContainer();

    private ClaimRepository claimRepository;
    private PackageRepository packageRepository;
    private ClaimRulesService claimRulesService;
    private ExceptionRulesService exceptionRulesService;

    @BeforeEach
    void setUp() {
        claimRepository = mock(ClaimRepository.class);
        packageRepository = mock(PackageRepository.class);
        claimRulesService = new ClaimRulesService(CONTAINER, claimRepository, packageRepository);
        exceptionRulesService = new ExceptionRulesService(CONTAINER);
    }

    @Test
    void damageFastTrackBoundariesAndFormalRejection() {
        var fastTrackAtLimit = claimRulesService.validate("DAMAGE", Map.of(
                "claimCategory", "DAMAGE",
                "protokol", true,
                "dniOdDoreczenia", 7,
                "wycena", 500.0
        ));
        assertEquals(true, fastTrackAtLimit.get("formalRequirementsMet"));
        assertEquals(true, fastTrackAtLimit.get("claimEligibleForFastTrack"));

        var manualAboveLimit = claimRulesService.validate("DAMAGE", Map.of(
                "claimCategory", "DAMAGE",
                "protokol", true,
                "dniOdDoreczenia", 7,
                "wycena", 500.01
        ));
        assertEquals(true, manualAboveLimit.get("formalRequirementsMet"));
        assertEquals(false, manualAboveLimit.get("claimEligibleForFastTrack"));

        var lateClaim = claimRulesService.validate("DAMAGE", Map.of(
                "claimCategory", "DAMAGE",
                "protokol", true,
                "dniOdDoreczenia", 8,
                "wycena", 100.0
        ));
        assertEquals(false, lateClaim.get("formalRequirementsMet"));
        assertEquals(false, lateClaim.get("claimEligibleForFastTrack"));
    }

    @Test
    void lossMapsInTransitPackageFromDatabaseAndIgnoresUnknownCategory() {
        Instant now = Instant.parse("2026-12-30T12:00:00Z");
        ClaimEntity claim = ClaimEntity.builder()
                .id(15L)
                .packageId(99L)
                .claimCategory("UNKNOWN")
                .status(ClaimStatus.UNDER_REVIEW)
                .createdAt(now)
                .build();
        PackageEntity inTransitPkg = PackageEntity.builder()
                .id(99L)
                .status(PackageStatus.IN_SORTING_CENTER)
                .createdAt(now.minus(40, ChronoUnit.DAYS))
                .placedAt(now.minus(30, ChronoUnit.DAYS))
                .build();

        when(claimRepository.getByIdOrThrow(15L)).thenReturn(claim);
        when(packageRepository.findById(99L)).thenReturn(Optional.of(inTransitPkg));

        var validLoss = claimRulesService.validate("LOSS", Map.of("claimId", 15L));
        assertEquals("LOSS", validLoss.get("claimCategory"));
        assertEquals(true, validLoss.get("formalRequirementsMet"));
        assertEquals(true, validLoss.get("claimEligibleForFastTrack"));

        inTransitPkg.setStatus(PackageStatus.DELIVERED);
        var deliveredNotLost = claimRulesService.validate("LOSS", Map.of("claimId", 15L));
        assertEquals(false, deliveredNotLost.get("formalRequirementsMet"));
        assertEquals(false, deliveredNotLost.get("claimEligibleForFastTrack"));
    }

    @Test
    void delayValidAfterSlaAndRespectsValuationLimit() {
        var res = claimRulesService.validate("DELAY", Map.of(
                "claimCategory", "DELAY",
                "gwarantowanaGodzina", true,
                "minutyPoSLA", 15
        ));
        assertEquals(true, res.get("formalRequirementsMet"));
        assertEquals(true, res.get("claimEligibleForFastTrack"));

        var highValuation = claimRulesService.validate("DELAY", Map.of(
                "claimCategory", "DELAY",
                "gwarantowanaGodzina", true,
                "minutyPoSLA", 15,
                "wycena", 900.0
        ));
        assertEquals(true, highValuation.get("formalRequirementsMet"));
        assertEquals(false, highValuation.get("claimEligibleForFastTrack"));
    }

    @Test
    void claimMissingDataRoutesToManualReviewInsteadOfAutoReject() {
        var res = claimRulesService.validate("DAMAGE", Map.of("claimCategory", "DAMAGE"));
        assertNull(res.get("formalRequirementsMet"));
        assertEquals(false, res.get("claimEligibleForFastTrack"));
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
        assertEquals("PONOWIENIE", exceptionRulesService.evaluatePath(2L, 10L, Map.of(
                "kod_przyczyny", "odbiOrca_nieobecny",
                "liczba_prob", "1"
        )));
        assertEquals("ZWROT", exceptionRulesService.evaluatePath(3L, 10L, Map.of(
                "kod_przyczyny", "NIEOBECNY",
                "liczba_prob", 2
        )));
        assertEquals("ZWROT", exceptionRulesService.evaluatePath(4L, 10L, Map.of(
                "kod_przyczyny", "BRAK_DOSTEPU"
        )));
    }
}