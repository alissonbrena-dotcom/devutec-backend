package pe.edu.utec.devutec.rehire;

import lombok.Getter;
import org.springframework.context.ApplicationEvent;

import java.time.LocalDateTime;

// Un cliente invitó a un estudiante a un proyecto nuevo (volver a contratar): se le avisa por correo
@Getter
public class ProjectInvitedEvent extends ApplicationEvent {

    private final Long studentId;
    private final String clientName;
    private final String projectTitle;
    private final Long projectId;
    private final LocalDateTime expiresAt;

    public ProjectInvitedEvent(Object source, Long studentId, String clientName, String projectTitle, Long projectId,
                               LocalDateTime expiresAt) {
        super(source);
        this.studentId = studentId;
        this.clientName = clientName;
        this.projectTitle = projectTitle;
        this.projectId = projectId;
        this.expiresAt = expiresAt;
    }
}
