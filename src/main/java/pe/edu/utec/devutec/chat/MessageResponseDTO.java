package pe.edu.utec.devutec.chat;

import java.time.LocalDateTime;

// mine: lo mandó quien está viendo el chat. read: la otra persona ya lo leyó (para el ✓✓ de los propios)
public record MessageResponseDTO(
        Long id,
        Long senderId,
        String senderName,
        boolean mine,
        String text,
        LocalDateTime createdAt,
        boolean read
) {
}
