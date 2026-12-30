package pl.edu.atar.firmakurierskaprojekt.reklamacja.jpa;

/**
 * Statusy reklamacji w procesie {@code Process_Claims}.
 *
 * @author Szymon Pawełczyk
 */
public enum ClaimStatus {
    SUBMITTED,
    UNDER_REVIEW,
    APPROVED,
    REJECTED
}
