package pe.edu.utec.devutec.rehire;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.context.ApplicationEventPublisher;
import pe.edu.utec.devutec.auth.domain.Role;
import pe.edu.utec.devutec.auth.domain.User;
import pe.edu.utec.devutec.auth.infrastructure.UserRepository;
import pe.edu.utec.devutec.exceptions.InvalidOperationException;
import pe.edu.utec.devutec.model.FreelancerProfile;
import pe.edu.utec.devutec.model.Project;
import pe.edu.utec.devutec.model.ProjectStatus;
import pe.edu.utec.devutec.model.application.Application;
import pe.edu.utec.devutec.model.contract.Contract;
import pe.edu.utec.devutec.model.contract.ContractStatus;
import pe.edu.utec.devutec.repository.ApplicationRepository;
import pe.edu.utec.devutec.repository.ContractRepository;
import pe.edu.utec.devutec.repository.ProjectRepository;
import pe.edu.utec.devutec.service.CurrentUserService;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class ProjectInvitationServiceTest {

    private final ContractRepository contracts = mock(ContractRepository.class);
    private final ProjectRepository projects = mock(ProjectRepository.class);
    private final ApplicationRepository applications = mock(ApplicationRepository.class);
    private final UserRepository users = mock(UserRepository.class);
    private final CurrentUserService currentUser = mock(CurrentUserService.class);
    private final ApplicationEventPublisher publisher = mock(ApplicationEventPublisher.class);
    private ProjectInvitationService service;

    private User client;
    private User sofia;
    private User otro;

    @BeforeEach
    void setUp() {
        client = user(1L, "Mario", Role.CLIENT);
        sofia = user(2L, "Sofía", Role.FREELANCER);
        otro = user(3L, "Luis", Role.FREELANCER);
        when(users.findById(2L)).thenReturn(Optional.of(sofia));
        when(users.findById(3L)).thenReturn(Optional.of(otro));
        when(users.findById(1L)).thenReturn(Optional.of(client));
        when(contracts.findByApplication_Project_ClientId(1L)).thenReturn(List.of(contract(10L, sofia, "Web de la pizzería", ContractStatus.CONFIRMED)));
        service = new ProjectInvitationService(contracts, projects, applications, users, currentUser, publisher);
    }

    private static User user(Long id, String name, Role role) {
        User user = new User();
        user.setId(id);
        user.setNombre(name);
        user.setRol(role);
        return user;
    }

    private static Contract contract(Long id, User student, String title, ContractStatus status) {
        FreelancerProfile profile = new FreelancerProfile();
        profile.setUser(student);
        Project project = new Project();
        project.setTitle(title);
        project.setClientId(1L);
        Application application = new Application();
        application.setFreelancer(profile);
        application.setProject(project);
        Contract contract = new Contract();
        contract.setId(id);
        contract.setApplication(application);
        contract.setStatus(status);
        return contract;
    }

    private Project invited(LocalDateTime expiresAt) {
        Project project = new Project();
        project.setId(50L);
        project.setClientId(1L);
        project.setTitle("Web de la panadería");
        project.setStatus(ProjectStatus.OPEN);
        project.setInvitedFreelancerUserId(2L);
        project.setInviteExpiresAt(expiresAt);
        return project;
    }

    @Test
    void invitesAStudentWithAFinishedContract_for48Hours() {
        Project project = new Project();
        service.prepare(project, client, 2L);

        assertEquals(2L, project.getInvitedFreelancerUserId());
        long hours = Duration.between(LocalDateTime.now(), project.getInviteExpiresAt()).toHours();
        assertTrue(hours == 47 || hours == 48, "debería vencer en 48 horas: " + hours);
        assertEquals(InvitationStatus.PENDING, service.status(project));
    }

    @Test
    void cannotInviteSomeoneWithoutAFinishedProject() {
        assertThrows(InvalidOperationException.class, () -> service.prepare(new Project(), client, 3L));
    }

    @Test
    void duringThe48Hours_onlyTheInvitedSeesItAndApplies() {
        Project project = invited(LocalDateTime.now().plusHours(10));

        assertTrue(service.canSee(project, sofia));
        assertTrue(service.canSee(project, client));
        assertFalse(service.canSee(project, otro));
        assertFalse(service.canSee(project, null));
        assertThrows(InvalidOperationException.class, () -> service.beforeApply(project, otro));

        service.beforeApply(project, sofia);
        assertEquals(InvitationStatus.ACCEPTED, service.status(project));
        assertFalse(service.canSee(project, otro), "si Sofía postuló, sigue siendo para ella");
    }

    @Test
    void after48HoursWithoutAnswer_itIsPublic() {
        Project project = invited(LocalDateTime.now().minusMinutes(1));

        assertEquals(InvitationStatus.EXPIRED, service.status(project));
        assertTrue(service.canSee(project, otro));
        assertTrue(service.canSee(project, null));
        assertDoesNotThrow(() -> service.beforeApply(project, otro));
    }

    @Test
    void theStudentDeclines_andItIsPublicRightAway() {
        Project project = invited(LocalDateTime.now().plusHours(10));
        when(projects.findById(50L)).thenReturn(Optional.of(project));
        when(currentUser.getCurrentUser()).thenReturn(sofia);

        service.decline(50L);

        assertEquals(InvitationStatus.DECLINED, service.status(project));
        assertTrue(service.canSee(project, otro));
    }

    @Test
    void clientRejectsTheInvitedProposal_andItIsPublic() {
        Project project = invited(LocalDateTime.now().plusHours(10));
        service.beforeApply(project, sofia);

        service.afterReject(project, sofia);

        assertEquals(InvitationStatus.DECLINED, service.status(project));
        assertTrue(service.canSee(project, otro));
    }

    @Test
    void myInvitations_onlyPendingAndNotYetApplied() {
        Project pending = invited(LocalDateTime.now().plusHours(30));
        Project old = invited(LocalDateTime.now().minusHours(1));
        old.setId(51L);
        when(currentUser.getCurrentUser()).thenReturn(sofia);
        when(projects.findByInvitedFreelancerUserIdAndStatus(2L, ProjectStatus.OPEN)).thenReturn(List.of(pending, old));
        when(applications.existsByProjectIdAndFreelancer_User_Id(any(), any())).thenReturn(false);

        List<InvitationDTO> list = service.myInvitations();

        assertEquals(1, list.size());
        assertEquals("Mario", list.getFirst().clientName());
        assertTrue(list.getFirst().hoursLeft() >= 29);
    }

    @Test
    void candidates_areTheStudentsOfFinishedContracts() {
        when(currentUser.getCurrentUser()).thenReturn(client);
        when(contracts.findByApplication_Project_ClientId(1L)).thenReturn(List.of(
                contract(10L, sofia, "Web de la pizzería", ContractStatus.CONFIRMED),
                contract(11L, sofia, "Carta digital", ContractStatus.CONFIRMED),
                contract(12L, otro, "Logo", ContractStatus.IN_PROGRESS)));

        List<RehireCandidateDTO> list = service.candidates();

        assertEquals(1, list.size());
        assertEquals("Carta digital", list.getFirst().lastProjectTitle());
    }

    @Test
    void theInvitedStudentWithdraws_andItIsPublic() {
        Project project = invited(LocalDateTime.now().plusHours(10));
        service.beforeApply(project, sofia);
        assertFalse(service.canSee(project, otro));

        // ApplicationServiceImpl.withdraw llama a afterReject con el estudiante que se retira
        service.afterReject(project, sofia);

        assertEquals(InvitationStatus.DECLINED, service.status(project));
        assertTrue(service.canSee(project, otro));
    }

    @Test
    void anotherStudentWithdrawing_doesNotChangeTheInvitation() {
        Project project = invited(LocalDateTime.now().minusHours(1));
        service.afterReject(project, otro);
        assertEquals(InvitationStatus.EXPIRED, service.status(project));
    }
}
