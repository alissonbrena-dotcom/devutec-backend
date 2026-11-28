package pe.edu.utec.devutec.certificate;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import pe.edu.utec.devutec.model.contract.Contract;

import java.time.LocalDateTime;

// Certificado de un trabajo terminado en DEVUTEC: un código único por contrato que cualquiera puede verificar
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "work_certificates")
public class WorkCertificate {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 20)
    private String code;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "contract_id", nullable = false, unique = true)
    private Contract contract;

    @Column(name = "issued_at", nullable = false)
    private LocalDateTime issuedAt;
}
