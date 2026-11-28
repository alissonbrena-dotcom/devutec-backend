package pe.edu.utec.devutec.certificate;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import pe.edu.utec.devutec.auth.domain.Role;
import pe.edu.utec.devutec.auth.domain.User;
import pe.edu.utec.devutec.auth.infrastructure.UserRepository;
import pe.edu.utec.devutec.exceptions.ForbiddenOperationException;
import pe.edu.utec.devutec.exceptions.InvalidOperationException;
import pe.edu.utec.devutec.exceptions.ResourceNotFoundException;
import pe.edu.utec.devutec.model.FreelancerProfile;
import pe.edu.utec.devutec.model.Project;
import pe.edu.utec.devutec.model.application.Application;
import pe.edu.utec.devutec.model.contract.Contract;
import pe.edu.utec.devutec.model.contract.ContractStage;
import pe.edu.utec.devutec.model.contract.ContractStatus;
import pe.edu.utec.devutec.model.contract.StageStatus;
import pe.edu.utec.devutec.model.review.Review;
import pe.edu.utec.devutec.repository.ContractRepository;
import pe.edu.utec.devutec.repository.ReviewRepository;
import pe.edu.utec.devutec.service.CurrentUserService;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class CertificateServiceTest {

    private final WorkCertificateRepository certificates = mock(WorkCertificateRepository.class);
    private final ContractRepository contracts = mock(ContractRepository.class);
    private final ReviewRepository reviews = mock(ReviewRepository.class);
    private final UserRepository users = mock(UserRepository.class);
    private final CurrentUserService currentUser = mock(CurrentUserService.class);
    private CertificateService service;
    private Contract contract;
    private User client;
    private User student;

    @BeforeEach
    void setUp() {
        client = user(1L, "Panadería Flujo");
        student = user(2L, "Lucía Flujo");
        FreelancerProfile profile = new FreelancerProfile();
        profile.setUser(student);
        profile.setUniversidad("UTEC");
        Project project = new Project();
        project.setTitle("Web para la panadería");
        project.setCategory("WEB");
        project.setClientId(1L);
        Application application = new Application();
        application.setProject(project);
        application.setFreelancer(profile);
        contract = new Contract();
        contract.setId(41L);
        contract.setApplication(application);
        contract.setStatus(ContractStatus.CONFIRMED);
        contract.setStartedAt(LocalDateTime.of(2026, 11, 2, 10, 0));
        contract.addStage(stage(1, "Diseño", LocalDateTime.of(2026, 11, 10, 9, 0)));
        contract.addStage(stage(2, "Entrega final", LocalDateTime.of(2026, 11, 28, 9, 0)));

        Review review = new Review();
        review.setAuthor(client);
        review.setRating(5);
        review.setComment("Quedó preciosa");
        when(contracts.findById(41L)).thenReturn(Optional.of(contract));
        when(users.findById(1L)).thenReturn(Optional.of(client));
        when(reviews.findByContract_IdOrderByCreatedAtDesc(41L)).thenReturn(List.of(review));
        when(certificates.findByContract_Id(41L)).thenReturn(Optional.empty());
        when(certificates.save(any())).thenAnswer(invocation -> invocation.getArgument(0));
        when(currentUser.getCurrentUser()).thenReturn(student);
        service = new CertificateService(certificates, contracts, reviews, users, currentUser, "https://devutec.vercel.app/");
    }

    private static User user(Long id, String name) {
        User user = new User();
        user.setId(id);
        user.setNombre(name);
        user.setRol(Role.CLIENT);
        return user;
    }

    private static ContractStage stage(int position, String name, LocalDateTime approvedAt) {
        ContractStage stage = new ContractStage();
        stage.setPosition(position);
        stage.setName(name);
        stage.setStatus(StageStatus.APPROVED);
        stage.setApprovedAt(approvedAt);
        return stage;
    }

    @Test
    void finishedContract_getsACertificateWithItsDetails() {
        CertificateDTO certificate = service.forContract(41L);

        assertTrue(certificate.code().matches("DV-[A-Z2-9]{4}-[A-Z2-9]{4}"));
        assertEquals("https://devutec.vercel.app/certificados/" + certificate.code(), certificate.verifyUrl());
        assertEquals("Lucía Flujo", certificate.studentName());
        assertEquals("UTEC", certificate.university());
        assertEquals("Web", certificate.category());
        assertEquals("Panadería Flujo", certificate.clientName());
        assertEquals(List.of("Diseño", "Entrega final"), certificate.stages());
        assertEquals("2026-11-28", certificate.completedOn().toString());
        assertEquals(5, certificate.clientRating());
    }

    @Test
    void notFinished_hasNoCertificateYet() {
        contract.setStatus(ContractStatus.IN_PROGRESS);
        assertThrows(InvalidOperationException.class, () -> service.forContract(41L));
    }

    @Test
    void onlyTheParticipantsCreateIt() {
        when(currentUser.getCurrentUser()).thenReturn(user(9L, "Otro"));
        assertThrows(ForbiddenOperationException.class, () -> service.forContract(41L));
    }

    @Test
    void anyoneVerifiesItByCode() {
        WorkCertificate saved = new WorkCertificate();
        saved.setCode("DV-ABCD-EFGH");
        saved.setContract(contract);
        saved.setIssuedAt(LocalDateTime.of(2026, 11, 28, 12, 0));
        when(certificates.findByCodeIgnoreCase("dv-abcd-efgh")).thenReturn(Optional.of(saved));

        assertEquals("Lucía Flujo", service.verify(" dv-abcd-efgh ").studentName());
        assertThrows(ResourceNotFoundException.class, () -> service.verify("DV-NOPE-0000"));
    }

    @Test
    void codesAreRandom() {
        assertNotEquals(CertificateService.newCode(), CertificateService.newCode());
    }
}
