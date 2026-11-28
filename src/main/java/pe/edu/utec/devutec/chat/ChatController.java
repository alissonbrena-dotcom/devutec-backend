package pe.edu.utec.devutec.chat;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/contracts/{contractId}/messages")
@RequiredArgsConstructor
public class ChatController {

    private final ChatService service;

    // Mensajes del chat del contrato. Con ?after=ID trae solo los nuevos (la web pregunta cada pocos segundos)
    @GetMapping
    public ResponseEntity<List<MessageResponseDTO>> list(@PathVariable Long contractId,
                                                         @RequestParam(required = false) Long after) {
        return ResponseEntity.ok(service.list(contractId, after));
    }

    @PostMapping
    public ResponseEntity<MessageResponseDTO> send(@PathVariable Long contractId,
                                                   @Valid @RequestBody MessageRequestDTO request) {
        return ResponseEntity.ok(service.send(contractId, request));
    }

    // Cuántos mensajes sin leer tiene quien inició sesión (para el aviso en el contrato)
    @GetMapping("/unread")
    public ResponseEntity<Map<String, Long>> unread(@PathVariable Long contractId) {
        return ResponseEntity.ok(Map.of("count", service.unread(contractId)));
    }
}
