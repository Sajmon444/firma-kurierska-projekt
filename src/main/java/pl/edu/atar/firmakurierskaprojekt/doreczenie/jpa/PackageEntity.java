package pl.edu.atar.firmakurierskaprojekt.doreczenie.jpa;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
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

import java.time.Instant;

/**
 * Reprezentuje encję paczki nadanej w procesie doręczenia.
 *
 * @author Szymon Pawełczyk
 */
@Entity
@Table(name = "packages")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PackageEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String senderLogin;

    @Column(nullable = false)
    private String recipientName;

    @Column(nullable = false)
    private String recipientPhone;

    private String recipientEmail;

    @Column(nullable = false)
    private String deliveryType;

    private String street;

    private String postalCode;

    private String city;

    private String lockerCode;

    private String lockerCity;

    @Column(nullable = false)
    private String packageSize;

    @Column(nullable = false)
    private double weight;

    private String notes;

    private Long processInstanceKey;

    @Column(unique = true)
    private String labelCode;

    @Column(unique = true)
    private String pickupCode;

    private String region;

    private String route;

    private String assignedCourier;

    private String deliveredByCourier;

    private String subArea;

    private Integer deliveryOrder;

    private Integer deliveryAttempts;

    @Column(nullable = false)
    private String status;

    @Column(nullable = false, updatable = false)
    private Instant createdAt;

    private Instant placedAt;

    private Instant deliveredAt;

    @PrePersist
    protected void onCreate() {
        if (this.createdAt == null) {
            this.createdAt = Instant.now();
        }
    }
}
