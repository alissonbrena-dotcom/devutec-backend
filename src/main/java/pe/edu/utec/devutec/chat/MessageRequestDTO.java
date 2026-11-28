package pe.edu.utec.devutec.chat;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record MessageRequestDTO(
        @NotBlank(message = "Escribe un mensaje")
        @Size(max = 1000, message = "El mensaje puede tener hasta 1000 caracteres")
        String text
) {
}
