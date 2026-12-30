package pl.edu.atar.firmakurierskaprojekt.doreczenie.jpa;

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
 * Encja przesyłki przechowywana w tabeli {@code packages}, odzwierciedlająca jej dane adresowe,
 * przypisanie logistyczne oraz aktualny stan w procesie doręczenia.
 *
 * @author Szymon Pawełczyk
 */
@Entity
@DynamicUpdate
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

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private DeliveryType deliveryType;

    private String street;

    private String postalCode;

    private String city;

    private String lockerCode;

    private String lockerCity;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private PackageSize packageSize;

    @Column(nullable = false)
    private double weight;

    private String notes;

    @Column(updatable = false)
    private Long processInstanceKey;

    @Column(unique = true)
    private String labelCode;

    private String region;

    private String route;

    private String assignedCourier;

    private String subArea;

    private Integer deliveryOrder;

    private String pickupCode;

    @Builder.Default
    @Column(nullable = false)
    private int deliveryAttempts = 0;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private PackageStatus status;

    @Column(nullable = false, updatable = false)
    private Instant createdAt;

    private Instant placedAt;

    @PrePersist
    protected void onCreate() {
        if (this.createdAt == null) {
            this.createdAt = Instant.now();
        }
    }
}
