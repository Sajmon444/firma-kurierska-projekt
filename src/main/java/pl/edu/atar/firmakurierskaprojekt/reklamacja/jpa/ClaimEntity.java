package pl.edu.atar.firmakurierskaprojekt.reklamacja.jpa;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.DynamicUpdate;

import java.time.Instant;

/**
 * Encja zgłoszenia reklamacyjnego przechowywana w tabeli {@code claims}, wiążąca reklamowaną
 * przesyłkę, wynik klasyfikacji, klucz instancji procesu {@code Process_Claims} oraz aktualny status.
 *
 * @author Szymon Pawełczyk
 */
@Entity
@DynamicUpdate
@Table(name = "claims")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ClaimEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private Long packageId;

    @Column(nullable = false)
    private String claimantLogin;

    @Column(nullable = false, length = 2000)
    private String description;

    private String claimCategory;

    private Double aiConfidence;

    @Column(updatable = false)
    private Long processInstanceKey;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private ClaimStatus status;

    @Column(nullable = false, updatable = false)
    private Instant createdAt;

    @PrePersist
    protected void onCreate() {
        if (this.createdAt == null) {
            this.createdAt = Instant.now();
        }
    }
}
