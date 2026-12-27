package pl.edu.atar.firmakurierskaprojekt.exceptionhandling.jpa;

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
 * Zgłoszenie nieudanego doręczenia (wyjątku) zapisywane w tabeli {@code delivery_exceptions}.
 * Przechowuje dane inicjujące podproces {@code Process_ExceptionHandling}.
 *
 * @author Szymon Pawełczek
 */
@Entity
@DynamicUpdate
@Table(name = "delivery_exceptions")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class DeliveryExceptionEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private Long packageId;

    @Column(nullable = false)
    private String reportedByLogin;

    @Column(length = 100)
    private String reasonCode;

    @Column(updatable = false)
    private Long processInstanceKey;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private DeliveryExceptionStatus status;

    @Column(nullable = false, updatable = false)
    private Instant createdAt;

    @PrePersist
    protected void onCreate() {
        if (this.createdAt == null) {
            this.createdAt = Instant.now();
        }
    }
}
