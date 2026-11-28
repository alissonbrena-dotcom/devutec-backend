package pe.edu.utec.devutec.rehire;

import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/invitations")
@RequiredArgsConstructor
public class InvitationController {

    private final ProjectInvitationService service;

    // Estudiante: proyectos a los que lo invitaron y todavía están en sus 48 horas
    @GetMapping
    @PreAuthorize("hasRole('FREELANCER')")
    public ResponseEntity<List<InvitationDTO>> mine() {
        return ResponseEntity.ok(service.myInvitations());
    }

    // Estudiante: no puede tomarlo, el proyecto se vuelve público
    @PostMapping("/{projectId}/decline")
    @PreAuthorize("hasRole('FREELANCER')")
    public ResponseEntity<Void> decline(@PathVariable Long projectId) {
        service.decline(projectId);
        return ResponseEntity.noContent().build();
    }

    // Cliente: estudiantes con los que ya terminó un proyecto (a quienes puede volver a contratar)
    @GetMapping("/candidates")
    @PreAuthorize("hasRole('CLIENT')")
    public ResponseEntity<List<RehireCandidateDTO>> candidates() {
        return ResponseEntity.ok(service.candidates());
    }
}
