package pl.edu.atar.firmakurierskaprojekt.reklamacja.jpa;

/**
 * Cykl życia zgłoszenia reklamacyjnego w procesie {@code Process_Claims}.
 *
 * @author Szymon Pawełczyk
 */
public enum ClaimStatus {
    /** Zgłoszenie zarejestrowane i przekazane do uruchomienia procesu BPMN. */
    SUBMITTED,
    /** Reklamacja sklasyfikowana i będąca w trakcie weryfikacji automatycznej lub ręcznej. */
    UNDER_REVIEW,
    /** Reklamacja uznana z przyznaniem wypłaty odszkodowania. */
    APPROVED,
    /** Reklamacja odrzucona formalnie lub merytorycznie. */
    REJECTED
}
