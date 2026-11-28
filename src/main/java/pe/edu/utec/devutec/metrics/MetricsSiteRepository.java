package pe.edu.utec.devutec.metrics;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface MetricsSiteRepository extends JpaRepository<MetricsSite, Long> {
    Optional<MetricsSite> findByContractId(Long contractId);

    // Otras webs del mismo cliente con plan pagado: desde la segunda, el plan cuesta menos
    @org.springframework.data.jpa.repository.Query("""
            select count(s) from MetricsSite s, pe.edu.utec.devutec.model.contract.Contract c
            where c.id = s.contractId and c.application.project.clientId = :clientId
              and s.plan <> pe.edu.utec.devutec.metrics.MetricsPlan.NONE and s.contractId <> :contractId""")
    long countOtherPaidSites(@org.springframework.data.repository.query.Param("clientId") Long clientId,
                             @org.springframework.data.repository.query.Param("contractId") Long contractId);

    // Otras webs del cliente que ya pagaban antes de que esta empezara su plan: si no hay ninguna, esta es la
    // primera web pagada y se muestra con su precio normal (aunque después haya pagado otras)
    @org.springframework.data.jpa.repository.Query("""
            select count(s) from MetricsSite s, pe.edu.utec.devutec.model.contract.Contract c
            where c.id = s.contractId and c.application.project.clientId = :clientId
              and s.plan <> pe.edu.utec.devutec.metrics.MetricsPlan.NONE and s.contractId <> :contractId
              and s.planStartedAt < :since""")
    long countOtherPaidSitesBefore(@org.springframework.data.repository.query.Param("clientId") Long clientId,
                                   @org.springframework.data.repository.query.Param("contractId") Long contractId,
                                   @org.springframework.data.repository.query.Param("since") java.time.LocalDateTime since);

    Optional<MetricsSite> findByPublicKey(String publicKey);
}
