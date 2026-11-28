package pe.edu.utec.devutec.model.application;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import pe.edu.utec.devutec.model.FreelancerProfile;
import pe.edu.utec.devutec.model.Project;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@NoArgsConstructor
@AllArgsConstructor
@Setter
@Getter
@Entity
@Table(
        name = "applications",
        uniqueConstraints = @UniqueConstraint(
                columnNames = {"project_id", "freelancer_id"}
        )
)

public class Application {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "project_id", nullable = false)
    private Project project;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "freelancer_id", nullable = false)
    private FreelancerProfile freelancer;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String message;

    @Column(name = "proposed_price", nullable = false)
    private BigDecimal proposedPrice;

    // Contraoferta de plazo: la fecha en que el freelancer propone entregar. null si acepta el plazo del proyecto.
    @Column(name = "proposed_deadline")
    private LocalDate proposedDeadline;

    // Reparto del pago por etapas que propuso el estudiante, como "10,30,40,10". null = el reparto estándar.
    @Column(name = "stage_percents", length = 20)
    private String stagePercents;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private AppStatus status;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @PrePersist
    protected void onCreate() {
        this.createdAt = LocalDateTime.now();
        if (this.status == null) {
            this.status = AppStatus.PENDING;
        }
    }
}