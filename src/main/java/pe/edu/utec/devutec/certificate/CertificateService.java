package pe.edu.utec.devutec.certificate;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pe.edu.utec.devutec.auth.domain.User;
import pe.edu.utec.devutec.auth.infrastructure.UserRepository;
import pe.edu.utec.devutec.exceptions.ForbiddenOperationException;
import pe.edu.utec.devutec.exceptions.InvalidOperationException;
import pe.edu.utec.devutec.exceptions.ResourceNotFoundException;
import pe.edu.utec.devutec.model.Project;
import pe.edu.utec.devutec.model.contract.Contract;
import pe.edu.utec.devutec.model.contract.ContractStage;
import pe.edu.utec.devutec.model.contract.ContractStatus;
import pe.edu.utec.devutec.model.contract.StageStatus;
import pe.edu.utec.devutec.model.review.Review;
import pe.edu.utec.devutec.repository.ContractRepository;
import pe.edu.utec.devutec.repository.ReviewRepository;
import pe.edu.utec.devutec.service.CurrentUserService;

import java.security.SecureRandom;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.Map;
import java.util.Objects;

// Certificado verificable (Fase 6 del plan): cuando el contrato termina, el estudiante tiene un código único y una
// página pública para ponerla en su CV o LinkedIn. Cualquiera puede verificarla; no muestra montos ni contactos.
@Service
public class CertificateService {

    // Sin letras que se confunden (0/O, 1/I/L)
    private static final String ALPHABET = "ABCDEFGHJKMNPQRSTUVWXYZ23456789";
    private static final SecureRandom RANDOM = new SecureRandom();
    private static final Map<String, String> CATEGORIES = Map.of("WEB", "Web", "APP", "App", "AUTOMATIZACION", "Automatización");

    private final WorkCertificateRepository certificateRepository;
    private final ContractRepository contractRepository;
    private final ReviewRepository reviewRepository;
    private final UserRepository userRepository;
    private final CurrentUserService currentUserService;
    private final String frontendUrl;

    public CertificateService(WorkCertificateRepository certificateRepository, ContractRepository contractRepository,
                              ReviewRepository reviewRepository, UserRepository userRepository,
                              CurrentUserService currentUserService,
                              @Value("${app.frontend-url:https://devutec.vercel.app}") String frontendUrl) {
        this.certificateRepository = certificateRepository;
        this.contractRepository = contractRepository;
        this.reviewRepository = reviewRepository;
        this.userRepository = userRepository;
        this.currentUserService = currentUserService;
        this.frontendUrl = frontendUrl.replaceAll("/+$", "");
    }

    // El cliente o el estudiante de un contrato terminado: se crea la primera vez y después es siempre el mismo
    @Transactional
    public CertificateDTO forContract(Long contractId) {
        Contract contract = contractRepository.findById(contractId)
                .orElseThrow(() -> new ResourceNotFoundException("Contrato no encontrado con id: " + contractId));
        Long userId = currentUserService.getCurrentUser().getId();
        boolean isClient = userId.equals(contract.getApplication().getProject().getClientId());
        boolean isStudent = userId.equals(contract.getApplication().getFreelancer().getUser().getId());
        if (!isClient && !isStudent) {
            throw new ForbiddenOperationException("No tienes acceso a este contrato");
        }
        if (contract.getStatus() != ContractStatus.CONFIRMED) {
            throw new InvalidOperationException("El certificado se entrega cuando el cliente aprueba la entrega final");
        }
        WorkCertificate certificate = certificateRepository.findByContract_Id(contractId).orElseGet(() -> {
            WorkCertificate created = new WorkCertificate();
            created.setContract(contract);
            created.setCode(newCode());
            created.setIssuedAt(LocalDateTime.now());
            return certificateRepository.save(created);
        });
        return toDTO(certificate);
    }

    // Público: verificar un certificado por su código
    @Transactional(readOnly = true)
    public CertificateDTO verify(String code) {
        return certificateRepository.findByCodeIgnoreCase(code == null ? "" : code.trim())
                .map(this::toDTO)
                .orElseThrow(() -> new ResourceNotFoundException("No existe un certificado con ese código"));
    }

    static String newCode() {
        StringBuilder code = new StringBuilder("DV-");
        for (int i = 0; i < 8; i++) {
            if (i == 4) code.append('-');
            code.append(ALPHABET.charAt(RANDOM.nextInt(ALPHABET.length())));
        }
        return code.toString();
    }

    private CertificateDTO toDTO(WorkCertificate certificate) {
        Contract contract = certificate.getContract();
        Project project = contract.getApplication().getProject();
        User student = contract.getApplication().getFreelancer().getUser();
        String clientName = userRepository.findById(project.getClientId()).map(User::getNombre).orElse(null);
        // La reseña que dejó el cliente sobre el estudiante (si la dejó)
        Review clientReview = reviewRepository.findByContract_IdOrderByCreatedAtDesc(contract.getId()).stream()
                .filter(review -> Objects.equals(review.getAuthor().getId(), project.getClientId()))
                .findFirst().orElse(null);
        LocalDate completedOn = contract.getStages().stream()
                .map(ContractStage::getApprovedAt)
                .filter(Objects::nonNull)
                .max(Comparator.naturalOrder())
                .map(LocalDateTime::toLocalDate)
                .orElse(certificate.getIssuedAt().toLocalDate());
        return new CertificateDTO(
                certificate.getCode(),
                frontendUrl + "/certificados/" + certificate.getCode(),
                student.getNombre(),
                contract.getApplication().getFreelancer().getUniversidad(),
                project.getTitle(),
                CATEGORIES.getOrDefault(project.getCategory(), null),
                clientName,
                contract.getStages().stream()
                        .filter(stage -> stage.getStatus() == StageStatus.APPROVED)
                        .sorted(Comparator.comparing(ContractStage::getPosition))
                        .map(ContractStage::getName)
                        .toList(),
                contract.getStartedAt() == null ? null : contract.getStartedAt().toLocalDate(),
                completedOn,
                clientReview == null ? null : clientReview.getRating(),
                clientReview == null ? null : clientReview.getComment(),
                certificate.getIssuedAt().toLocalDate());
    }
}
