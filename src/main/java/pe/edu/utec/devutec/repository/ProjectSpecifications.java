package pe.edu.utec.devutec.repository;

import jakarta.persistence.criteria.Join;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.jpa.domain.Specification;
import pe.edu.utec.devutec.dto.ProjectFilterDTO;
import pe.edu.utec.devutec.model.Project;
import pe.edu.utec.devutec.model.Skill;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

public final class ProjectSpecifications {

    private ProjectSpecifications() {
    }

    public static Specification<Project> withFilters(ProjectFilterDTO filters) {
        return (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();

            if (filters.getSearch() != null && !filters.getSearch().isBlank()) {
                String pattern = "%" + filters.getSearch().trim().toLowerCase() + "%";
                predicates.add(cb.like(cb.lower(root.<String>get("title")), pattern));
            }
            if (filters.getStatus() != null) {
                predicates.add(cb.equal(root.get("status"), filters.getStatus()));
            }
            Set<Long> skillIds = filters.allSkillIds();
            if (!skillIds.isEmpty()) {
                Join<Project, Skill> skills = root.join("skills");
                predicates.add(skills.get("id").in(skillIds));
                if (query != null) {
                    query.distinct(true);
                }
            }
            if (filters.getMinBudget() != null) {
                predicates.add(cb.greaterThanOrEqualTo(root.<BigDecimal>get("budget"), filters.getMinBudget()));
            }
            if (filters.getMaxBudget() != null) {
                predicates.add(cb.lessThanOrEqualTo(root.<BigDecimal>get("budget"), filters.getMaxBudget()));
            }
            if (filters.getDeadlineBefore() != null) {
                predicates.add(cb.lessThanOrEqualTo(root.<LocalDate>get("deadline"), filters.getDeadlineBefore()));
            }

            return cb.and(predicates.toArray(new Predicate[0]));
        };
    }

    // Invitaciones de «volver a contratar» en su exclusividad (48 horas sin respuesta, o aceptada): solo las ve el invitado
    public static Specification<Project> visibleTo(Long viewerId, java.time.LocalDateTime now) {
        return (root, query, cb) -> {
            Predicate noInvitation = cb.isNull(root.get("invitedFreelancerUserId"));
            Predicate declined = cb.isNotNull(root.get("inviteDeclinedAt"));
            Predicate expiredWithoutAnswer = cb.and(cb.isNull(root.get("inviteAcceptedAt")),
                    cb.lessThanOrEqualTo(root.<java.time.LocalDateTime>get("inviteExpiresAt"), now));
            Predicate open = cb.or(noInvitation, declined, expiredWithoutAnswer);
            return viewerId == null ? open : cb.or(open, cb.equal(root.get("invitedFreelancerUserId"), viewerId));
        };
    }
}
