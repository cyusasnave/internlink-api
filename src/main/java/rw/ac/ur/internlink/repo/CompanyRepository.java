package rw.ac.ur.internlink.repo;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import rw.ac.ur.internlink.domain.Company;
import rw.ac.ur.internlink.domain.VerificationStatus;

import java.util.Optional;

public interface CompanyRepository extends JpaRepository<Company, Long>, JpaSpecificationExecutor<Company> {
    Optional<Company> findByUserId(Long userId);
    long countByVerificationStatus(VerificationStatus status);
}
