package rw.ac.ur.internlink.repo;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import rw.ac.ur.internlink.domain.Internship;
import rw.ac.ur.internlink.domain.InternshipStatus;

import java.util.List;

public interface InternshipRepository extends JpaRepository<Internship, Long>, JpaSpecificationExecutor<Internship> {
    List<Internship> findByCompanyIdOrderByCreatedAtDesc(Long companyId);
    long countByStatus(InternshipStatus status);
    long countByCompanyIdAndStatus(Long companyId, InternshipStatus status);
}
