package pe.edu.utec.devutec.repository;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import pe.edu.utec.devutec.model.contract.Contract;
import pe.edu.utec.devutec.model.contract.ContractStatus;

import java.util.List;
import java.util.Optional;

public interface ContractRepository extends JpaRepository<Contract, Long> {

    List<Contract> findByApplication_Freelancer_User_Id(Long userId);

    // Proyectos en curso de un estudiante (para mostrar si está disponible)
    long countByApplication_Freelancer_User_IdAndStatusIn(Long userId, java.util.Collection<ContractStatus> statuses);

    List<Contract> findByApplication_Project_ClientId(Long clientId);
    boolean existsByApplication_Project_Id(Long projectId);
    // El estudiante contratado para el proyecto: puede descargar los archivos que subió el cliente
    boolean existsByApplication_Project_IdAndApplication_Freelancer_User_Id(Long projectId, Long userId);

    // Contratos terminados con su pago y las habilidades del proyecto: los usa PriceEstimator para sugerir precios
    @EntityGraph(attributePaths = {"payment", "application.project.skills"})
    List<Contract> findByStatus(ContractStatus status);
    @EntityGraph(attributePaths = {"application.project", "application.freelancer.user"})
    Optional<Contract> findByPayment_Id(Long paymentId);
}
