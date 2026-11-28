package pe.edu.utec.devutec.rehire;

import java.math.BigDecimal;
import java.time.LocalDateTime;

// Una invitación que recibe el estudiante («Te invitaron»)
public record InvitationDTO(
        Long projectId,
        String projectTitle,
        String clientName,
        BigDecimal budget,
        LocalDateTime expiresAt,
        long hoursLeft
) {
}
