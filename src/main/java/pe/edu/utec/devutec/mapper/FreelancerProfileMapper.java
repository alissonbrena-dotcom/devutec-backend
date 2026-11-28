package pe.edu.utec.devutec.mapper;

import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import pe.edu.utec.devutec.dto.FreelancerProfileResponseDTO;
import pe.edu.utec.devutec.model.FreelancerProfile;
import pe.edu.utec.devutec.model.contract.ContractStatus;
import pe.edu.utec.devutec.repository.ContractRepository;

import java.util.List;
import pe.edu.utec.devutec.verification.CarnetStatus;
import pe.edu.utec.devutec.verification.StudentEmailPolicy;

@Component
@RequiredArgsConstructor
public class FreelancerProfileMapper {

    private final StudentEmailPolicy emailPolicy;
    // Para mostrar si el estudiante tiene un proyecto en curso. Se inyecta aparte para no cambiar el constructor.
    private ContractRepository contractRepository;

    @Autowired(required = false)
    void setContractRepository(ContractRepository contractRepository) {
        this.contractRepository = contractRepository;
    }

    public FreelancerProfileResponseDTO toResponse(FreelancerProfile profile) {
        FreelancerProfileResponseDTO dto = new FreelancerProfileResponseDTO(
                profile.getUser().getId(),
                profile.getUser().getNombre(),
                profile.getUniversidad(),
                profile.getCiclo(),
                profile.getEgresado(),
                profile.getTarifaHora(),
                profile.getPortafolioUrl(),
                profile.getGithubUsername(),
                profile.getCalificacionPromedio(),
                AvatarUrls.of(profile.getUser()),
                profile.getPresentacion(),
                emailPolicy.isUniversityEmail(profile.getUser().getEmail()),
                profile.getCarnetStatus() == CarnetStatus.APPROVED,
                null
        );
        // Contratos en curso o entregados esperando aprobación: el cliente ve si el estudiante está ocupado
        dto.setActiveProjects(contractRepository == null ? 0L
                : contractRepository.countByApplication_Freelancer_User_IdAndStatusIn(profile.getUser().getId(), ACTIVE));
        return dto;
    }

    private static final List<ContractStatus> ACTIVE = List.of(ContractStatus.IN_PROGRESS, ContractStatus.DELIVERED);
}
