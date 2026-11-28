package pe.edu.utec.devutec.chat;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import pe.edu.utec.devutec.auth.domain.User;
import pe.edu.utec.devutec.model.contract.Contract;

import java.time.LocalDateTime;

// Un mensaje del chat del contrato entre el cliente y el estudiante. Todo se conversa dentro de DEVUTEC.
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "contract_messages", indexes = @Index(name = "idx_contract_messages_contract", columnList = "contract_id, id"))
public class ContractMessage {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "contract_id", nullable = false)
    private Contract contract;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "sender_id", nullable = false)
    private User sender;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String text;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    // Cuándo lo leyó la otra persona (null si todavía no lo abre)
    @Column(name = "read_at")
    private LocalDateTime readAt;
}
