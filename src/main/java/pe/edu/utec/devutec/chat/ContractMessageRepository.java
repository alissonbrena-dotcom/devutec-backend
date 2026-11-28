package pe.edu.utec.devutec.chat;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;

public interface ContractMessageRepository extends JpaRepository<ContractMessage, Long> {

    List<ContractMessage> findByContract_IdOrderByIdAsc(Long contractId);

    List<ContractMessage> findByContract_IdAndIdGreaterThanOrderByIdAsc(Long contractId, Long afterId);

    long countByContract_IdAndSender_IdNotAndReadAtIsNull(Long contractId, Long userId);

    // Marca como leídos los mensajes que la otra persona le mandó a este usuario
    @Modifying
    @Query("update ContractMessage m set m.readAt = :now where m.contract.id = :contractId and m.sender.id <> :userId and m.readAt is null")
    int markRead(@Param("contractId") Long contractId, @Param("userId") Long userId, @Param("now") LocalDateTime now);
}
