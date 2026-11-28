package pe.edu.utec.devutec.chat;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pe.edu.utec.devutec.auth.domain.User;
import pe.edu.utec.devutec.exceptions.ApiException;
import pe.edu.utec.devutec.exceptions.ForbiddenOperationException;
import pe.edu.utec.devutec.exceptions.InvalidOperationException;
import pe.edu.utec.devutec.exceptions.ResourceNotFoundException;
import pe.edu.utec.devutec.model.contract.Contract;
import pe.edu.utec.devutec.model.contract.ContractStatus;
import pe.edu.utec.devutec.moderation.ContactGuard;
import pe.edu.utec.devutec.repository.ContractRepository;
import pe.edu.utec.devutec.service.CurrentUserService;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

// Chat del contrato: el cliente y el estudiante conversan dentro de DEVUTEC (dudas a mitad de una etapa, avisos).
// Como DEVUTEC no comparte celulares, el chat pasa por el mismo filtro: no deja mandar teléfonos, correos ni
// intentos de pagar o hablar por fuera, y cada bloqueo queda reportado para el admin.
@Service
public class ChatService {

    static final int PER_MINUTE = 20;

    private final ContractRepository contractRepository;
    private final ContractMessageRepository messageRepository;
    private final CurrentUserService currentUserService;
    private final ContactGuard contactGuard;
    private final Clock clock;
    // Mensajes por usuario en el minuto actual (frena el spam): "id:minuto" → cantidad
    private final Map<String, Integer> perMinute = new ConcurrentHashMap<>();

    @Autowired
    public ChatService(ContractRepository contractRepository, ContractMessageRepository messageRepository,
                       CurrentUserService currentUserService, ContactGuard contactGuard) {
        this(contractRepository, messageRepository, currentUserService, contactGuard, Clock.systemDefaultZone());
    }

    ChatService(ContractRepository contractRepository, ContractMessageRepository messageRepository,
                CurrentUserService currentUserService, ContactGuard contactGuard, Clock clock) {
        this.contractRepository = contractRepository;
        this.messageRepository = messageRepository;
        this.currentUserService = currentUserService;
        this.contactGuard = contactGuard;
        this.clock = clock;
    }

    // Mensajes del contrato (todos, o solo los nuevos después de afterId). Al leerlos, quedan como leídos.
    @Transactional
    public List<MessageResponseDTO> list(Long contractId, Long afterId) {
        User user = currentUserService.getCurrentUser();
        Contract contract = findContractOfParticipant(contractId, user);
        messageRepository.markRead(contract.getId(), user.getId(), LocalDateTime.now(clock));
        List<ContractMessage> messages = afterId == null
                ? messageRepository.findByContract_IdOrderByIdAsc(contractId)
                : messageRepository.findByContract_IdAndIdGreaterThanOrderByIdAsc(contractId, afterId);
        return messages.stream().map(message -> toResponse(message, user)).toList();
    }

    @Transactional
    public MessageResponseDTO send(Long contractId, MessageRequestDTO request) {
        User user = currentUserService.getCurrentUser();
        Contract contract = findContractOfParticipant(contractId, user);
        if (contract.getStatus() == ContractStatus.CANCELLED) {
            throw new InvalidOperationException("Este contrato se cerró: ya no se pueden mandar mensajes");
        }
        String text = request.text() == null ? "" : request.text().trim();
        if (text.isEmpty()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Escribe un mensaje");
        }
        // Ni datos de contacto ni intención de salirse (pagar por fuera); cada bloqueo queda reportado
        contactGuard.checkInChat(user, "Contrato " + contractId + " (chat)", text);
        useOne(user.getId());

        ContractMessage message = new ContractMessage();
        message.setContract(contract);
        message.setSender(user);
        message.setText(text);
        message.setCreatedAt(LocalDateTime.now(clock));
        return toResponse(messageRepository.save(message), user);
    }

    @Transactional(readOnly = true)
    public long unread(Long contractId) {
        User user = currentUserService.getCurrentUser();
        findContractOfParticipant(contractId, user);
        return messageRepository.countByContract_IdAndSender_IdNotAndReadAtIsNull(contractId, user.getId());
    }

    private Contract findContractOfParticipant(Long contractId, User user) {
        Contract contract = contractRepository.findById(contractId)
                .orElseThrow(() -> new ResourceNotFoundException("Contrato no encontrado con id: " + contractId));
        boolean isClient = user.getId().equals(contract.getApplication().getProject().getClientId());
        boolean isStudent = user.getId().equals(contract.getApplication().getFreelancer().getUser().getId());
        if (!isClient && !isStudent) {
            throw new ForbiddenOperationException("Solo el cliente y el estudiante del contrato pueden ver este chat");
        }
        return contract;
    }

    private void useOne(Long userId) {
        String key = userId + ":" + LocalDateTime.now(clock).withSecond(0).withNano(0);
        if (perMinute.size() > 10_000) perMinute.clear();
        if (perMinute.merge(key, 1, Integer::sum) > PER_MINUTE) {
            throw new ApiException(HttpStatus.TOO_MANY_REQUESTS, "Estás mandando muchos mensajes seguidos. Espera un momento");
        }
    }

    private static MessageResponseDTO toResponse(ContractMessage message, User viewer) {
        User sender = message.getSender();
        boolean mine = sender.getId().equals(viewer.getId());
        return new MessageResponseDTO(
                message.getId(),
                sender.getId(),
                sender.getNombre(),
                mine,
                message.getText(),
                message.getCreatedAt(),
                message.getReadAt() != null);
    }
}
