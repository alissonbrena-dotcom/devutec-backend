package pe.edu.utec.devutec.chat;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import pe.edu.utec.devutec.auth.domain.Role;
import pe.edu.utec.devutec.auth.domain.User;
import pe.edu.utec.devutec.exceptions.ApiException;
import pe.edu.utec.devutec.exceptions.ForbiddenOperationException;
import pe.edu.utec.devutec.exceptions.InvalidOperationException;
import pe.edu.utec.devutec.model.FreelancerProfile;
import pe.edu.utec.devutec.model.Project;
import pe.edu.utec.devutec.model.application.Application;
import pe.edu.utec.devutec.model.contract.Contract;
import pe.edu.utec.devutec.model.contract.ContractStatus;
import pe.edu.utec.devutec.moderation.ContactGuard;
import pe.edu.utec.devutec.repository.ContractRepository;
import pe.edu.utec.devutec.service.CurrentUserService;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class ChatServiceTest {

    private final ContractRepository contracts = mock(ContractRepository.class);
    private final ContractMessageRepository messages = mock(ContractMessageRepository.class);
    private final CurrentUserService currentUser = mock(CurrentUserService.class);
    private final ContactGuard guard = mock(ContactGuard.class);
    private final Clock clock = Clock.fixed(Instant.parse("2026-11-28T15:00:00Z"), ZoneId.of("America/Lima"));

    private User client;
    private User student;
    private Contract contract;
    private ChatService service;

    @BeforeEach
    void setUp() {
        client = user(1L, "Mario");
        student = user(2L, "Sofía");
        FreelancerProfile profile = new FreelancerProfile();
        profile.setUser(student);
        Project project = new Project();
        project.setClientId(1L);
        Application application = new Application();
        application.setProject(project);
        application.setFreelancer(profile);
        contract = new Contract();
        contract.setId(50L);
        contract.setApplication(application);
        contract.setStatus(ContractStatus.IN_PROGRESS);

        when(contracts.findById(50L)).thenReturn(Optional.of(contract));
        when(currentUser.getCurrentUser()).thenReturn(client);
        when(messages.save(any())).thenAnswer(invocation -> {
            ContractMessage message = invocation.getArgument(0);
            message.setId(10L);
            return message;
        });
        service = new ChatService(contracts, messages, currentUser, guard, clock);
    }

    private static User user(Long id, String name) {
        User user = new User();
        user.setId(id);
        user.setNombre(name);
        user.setRol(Role.CLIENT);
        return user;
    }

    private ContractMessage message(Long id, User sender, String text) {
        ContractMessage message = new ContractMessage();
        message.setId(id);
        message.setContract(contract);
        message.setSender(sender);
        message.setText(text);
        return message;
    }

    @Test
    void clientSendsAMessage_thatPassesTheContactFilter() {
        MessageResponseDTO sent = service.send(50L, new MessageRequestDTO("  ¿Puedes agregar la pizza del día?  "));

        assertEquals("¿Puedes agregar la pizza del día?", sent.text());
        assertTrue(sent.mine());
        assertEquals("Mario", sent.senderName());
        verify(guard).checkInChat(eq(client), contains("chat"), eq("¿Puedes agregar la pizza del día?"));
    }

    @Test
    void blockedByTheFilter_isNotSaved() {
        doThrow(new ApiException(HttpStatus.UNPROCESSABLE_ENTITY, "No compartas datos de contacto"))
                .when(guard).checkInChat(any(), any(), any());

        assertThrows(ApiException.class, () -> service.send(50L, new MessageRequestDTO("escríbeme al 987654321")));
        verify(messages, never()).save(any());
    }

    @Test
    void listMarksTheOtherPersonsMessagesAsRead_andSaysWhichAreMine() {
        when(messages.findByContract_IdOrderByIdAsc(50L))
                .thenReturn(List.of(message(1L, client, "Hola"), message(2L, student, "¡Hola Mario!")));

        List<MessageResponseDTO> list = service.list(50L, null);

        assertTrue(list.get(0).mine());
        assertFalse(list.get(1).mine());
        verify(messages).markRead(eq(50L), eq(1L), any());
    }

    @Test
    void afterOnlyBringsTheNewOnes() {
        when(messages.findByContract_IdAndIdGreaterThanOrderByIdAsc(50L, 7L)).thenReturn(List.of(message(8L, student, "Listo")));

        assertEquals(1, service.list(50L, 7L).size());
        verify(messages, never()).findByContract_IdOrderByIdAsc(any());
    }

    @Test
    void onlyTheParticipantsCanReadOrWrite() {
        when(currentUser.getCurrentUser()).thenReturn(user(9L, "Otro"));

        assertThrows(ForbiddenOperationException.class, () -> service.list(50L, null));
        assertThrows(ForbiddenOperationException.class, () -> service.send(50L, new MessageRequestDTO("hola")));
    }

    @Test
    void theStudentCanWriteToo() {
        when(currentUser.getCurrentUser()).thenReturn(student);
        assertEquals("Sofía", service.send(50L, new MessageRequestDTO("Ya subí el diseño")).senderName());
    }

    @Test
    void cancelledContract_canBeReadButNotWritten() {
        contract.setStatus(ContractStatus.CANCELLED);

        assertDoesNotThrow(() -> service.list(50L, null));
        assertThrows(InvalidOperationException.class, () -> service.send(50L, new MessageRequestDTO("hola")));
    }

    @Test
    void emptyMessage_isRejected() {
        assertThrows(ApiException.class, () -> service.send(50L, new MessageRequestDTO("   ")));
    }

    @Test
    void tooManyMessagesInAMinute() {
        for (int i = 0; i < ChatService.PER_MINUTE; i++) service.send(50L, new MessageRequestDTO("mensaje " + i));

        ApiException error = assertThrows(ApiException.class, () -> service.send(50L, new MessageRequestDTO("uno más")));
        assertEquals(HttpStatus.TOO_MANY_REQUESTS, error.getStatus());
    }
}
