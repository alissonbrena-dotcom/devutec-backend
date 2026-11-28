package pe.edu.utec.devutec.rehire;

import lombok.RequiredArgsConstructor;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;
import pe.edu.utec.devutec.auth.infrastructure.UserRepository;
import pe.edu.utec.devutec.events.EmailLinks;
import pe.edu.utec.devutec.service.EmailService;

import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.Map;

// Correo al estudiante invitado: el cliente quiere volver a trabajar con él y tiene 48 horas para postular
@Component
@RequiredArgsConstructor
public class InvitationNotifier {

    private static final DateTimeFormatter WHEN = DateTimeFormatter.ofPattern("EEEE d 'de' MMMM, h:mm a", Locale.forLanguageTag("es-PE"));

    private final EmailService emailService;
    private final UserRepository userRepository;
    private final EmailLinks links;

    @Async
    @TransactionalEventListener
    public void onInvited(ProjectInvitedEvent event) {
        userRepository.findById(event.getStudentId()).ifPresent(student ->
                emailService.sendHtmlEmail(
                        student.getEmail(),
                        event.getClientName() + " quiere volver a trabajar contigo",
                        "project-invitation",
                        Map.of(
                                "studentName", student.getNombre(),
                                "clientName", event.getClientName(),
                                "projectTitle", event.getProjectTitle(),
                                "expiresAt", event.getExpiresAt().format(WHEN),
                                "appUrl", links.base(),
                                "actionUrl", links.to("/projects/" + event.getProjectId())
                        )
                )
        );
    }
}
