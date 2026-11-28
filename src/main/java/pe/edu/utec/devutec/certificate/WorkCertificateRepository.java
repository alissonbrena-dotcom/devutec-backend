package pe.edu.utec.devutec.certificate;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface WorkCertificateRepository extends JpaRepository<WorkCertificate, Long> {

    Optional<WorkCertificate> findByContract_Id(Long contractId);

    Optional<WorkCertificate> findByCodeIgnoreCase(String code);
}
