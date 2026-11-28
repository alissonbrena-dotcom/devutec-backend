package pe.edu.utec.devutec.rehire;

import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pe.edu.utec.devutec.auth.domain.Role;
import pe.edu.utec.devutec.auth.domain.User;
import pe.edu.utec.devutec.auth.infrastructure.UserRepository;
import pe.edu.utec.devutec.exceptions.ForbiddenOperationException;
import pe.edu.utec.devutec.exceptions.InvalidOperationException;
import pe.edu.utec.devutec.exceptions.ResourceNotFoundException;
import pe.edu.utec.devutec.model.Project;
import pe.edu.utec.devutec.model.ProjectStatus;
import pe.edu.utec.devutec.model.contract.Contract;
import pe.edu.utec.devutec.model.contract.ContractStatus;
import pe.edu.utec.devutec.repository.ApplicationRepository;
import pe.edu.utec.devutec.repository.ContractRepository;
import pe.edu.utec.devutec.repository.ProjectRepository;
import pe.edu.utec.devutec.service.CurrentUserService;

import java.time.Clock;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

// «Volver a contratar»: el cliente invita a un estudiante con el que ya terminó un contrato a un proyecto nuevo.
// El estudiante tiene 48 horas de exclusividad: mientras tanto nadie más ve el proyecto ni puede postular. Si postula
// a tiempo, el proyecto sigue siendo para él; si no responde en 48 horas o no puede, el proyecto se vuelve público.
// No hace falta un job: el estado se calcula con la hora.
@Service
@RequiredArgsConstructor
public class ProjectInvitationService {

    public static final Duration WINDOW = Duration.ofHours(48);

    private final ContractRepository contractRepository;
    private final ProjectRepository projectRepository;
    private final ApplicationRepository applicationRepository;
    private final UserRepository userRepository;
    private final CurrentUserService currentUserService;
    private final ApplicationEventPublisher eventPublisher;
    private final Clock clock = Clock.systemDefaultZone();

    // ---------- Al crear el proyecto ----------

    // Prepara la invitación (antes de guardar el proyecto). Solo a estudiantes con un contrato terminado con este cliente.
    public void prepare(Project project, User client, Long studentUserId) {
        if (studentUserId == null) return;
        User student = userRepository.findById(studentUserId)
                .filter(user -> user.getRol() == Role.FREELANCER)
                .orElseThrow(() -> new ResourceNotFoundException("No encontramos a ese estudiante"));
        if (lastFinishedContract(client.getId(), student.getId()) == null) {
            throw new InvalidOperationException("Solo puedes volver a contratar a estudiantes con los que ya terminaste un proyecto");
        }
        project.setInvitedFreelancerUserId(student.getId());
        project.setInviteExpiresAt(now().plus(WINDOW));
    }

    // Después de guardar: el correo al estudiante («tienes 48 horas»)
    public void notifyInvited(Project project, User client) {
        if (project.getInvitedFreelancerUserId() == null) return;
        eventPublisher.publishEvent(new ProjectInvitedEvent(this, project.getInvitedFreelancerUserId(), client.getNombre(),
                project.getTitle(), project.getId(), project.getInviteExpiresAt()));
    }

    // ---------- Estado ----------

    public InvitationStatus status(Project project) {
        if (project.getInvitedFreelancerUserId() == null) return null;
        if (project.getInviteDeclinedAt() != null) return InvitationStatus.DECLINED;
        if (project.getInviteAcceptedAt() != null) return InvitationStatus.ACCEPTED;
        if (project.getInviteExpiresAt() != null && now().isBefore(project.getInviteExpiresAt())) return InvitationStatus.PENDING;
        return InvitationStatus.EXPIRED;
    }

    // true si el proyecto todavía es solo para el estudiante invitado
    public boolean isExclusive(Project project) {
        InvitationStatus status = status(project);
        return status == InvitationStatus.PENDING || status == InvitationStatus.ACCEPTED;
    }

    // Puede verlo: el dueño, el admin, el invitado o cualquiera si ya no es exclusivo
    public boolean canSee(Project project, User viewer) {
        if (!isExclusive(project) || viewer == null) return !isExclusive(project);
        return viewer.getRol() == Role.ADMIN
                || viewer.getId().equals(project.getClientId())
                || viewer.getId().equals(project.getInvitedFreelancerUserId());
    }

    // ---------- Al postular y al rechazar ----------

    // Antes de postular: durante la exclusividad solo puede el invitado. Si es él, la invitación queda aceptada.
    public void beforeApply(Project project, User student) {
        if (!isExclusive(project)) return;
        if (!student.getId().equals(project.getInvitedFreelancerUserId())) {
            throw new InvalidOperationException("Este proyecto es una invitación privada por 48 horas");
        }
        if (project.getInviteAcceptedAt() == null) project.setInviteAcceptedAt(now());
    }

    // Si el cliente rechaza la propuesta del invitado, o el invitado retira su postulación, el proyecto se abre para todos
    public void afterReject(Project project, User student) {
        if (Objects.equals(project.getInvitedFreelancerUserId(), student.getId()) && project.getInviteDeclinedAt() == null) {
            project.setInviteDeclinedAt(now());
        }
    }

    // ---------- Estudiante: sus invitaciones ----------

    @Transactional(readOnly = true)
    public List<InvitationDTO> myInvitations() {
        User student = currentUserService.getCurrentUser();
        return projectRepository.findByInvitedFreelancerUserIdAndStatus(student.getId(), ProjectStatus.OPEN).stream()
                .filter(project -> status(project) == InvitationStatus.PENDING)
                .filter(project -> !applicationRepository.existsByProjectIdAndFreelancer_User_Id(project.getId(), student.getId()))
                .map(project -> new InvitationDTO(
                        project.getId(),
                        project.getTitle(),
                        userRepository.findById(project.getClientId()).map(User::getNombre).orElse("Un cliente"),
                        project.getBudget(),
                        project.getInviteExpiresAt(),
                        Math.max(0, Duration.between(now(), project.getInviteExpiresAt()).toHours())))
                .toList();
    }

    // El estudiante no puede tomarlo: el proyecto se vuelve público de inmediato
    @Transactional
    public void decline(Long projectId) {
        User student = currentUserService.getCurrentUser();
        Project project = projectRepository.findById(projectId)
                .orElseThrow(() -> new ResourceNotFoundException("Proyecto no encontrado con id: " + projectId));
        if (!student.getId().equals(project.getInvitedFreelancerUserId())) {
            throw new ForbiddenOperationException("Esta invitación no es para ti");
        }
        if (status(project) != InvitationStatus.PENDING) {
            throw new InvalidOperationException("Esta invitación ya no está pendiente");
        }
        project.setInviteDeclinedAt(now());
    }

    // ---------- Cliente: a quién puede volver a contratar ----------

    @Transactional(readOnly = true)
    public List<RehireCandidateDTO> candidates() {
        User client = currentUserService.getCurrentUser();
        Map<Long, RehireCandidateDTO> byStudent = new LinkedHashMap<>();
        contractRepository.findByApplication_Project_ClientId(client.getId()).stream()
                .filter(contract -> contract.getStatus() == ContractStatus.CONFIRMED)
                .sorted(Comparator.comparing(Contract::getId).reversed())
                .forEach(contract -> {
                    User student = contract.getApplication().getFreelancer().getUser();
                    byStudent.putIfAbsent(student.getId(), new RehireCandidateDTO(student.getId(), student.getNombre(),
                            contract.getApplication().getProject().getTitle(), contract.getId()));
                });
        return List.copyOf(byStudent.values());
    }

    private Contract lastFinishedContract(Long clientId, Long studentId) {
        return contractRepository.findByApplication_Project_ClientId(clientId).stream()
                .filter(contract -> contract.getStatus() == ContractStatus.CONFIRMED)
                .filter(contract -> studentId.equals(contract.getApplication().getFreelancer().getUser().getId()))
                .max(Comparator.comparing(Contract::getId))
                .orElse(null);
    }

    LocalDateTime now() {
        return LocalDateTime.now(clock);
    }
}
