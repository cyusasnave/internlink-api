package rw.ac.ur.internlink.repo;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import rw.ac.ur.internlink.domain.Application;
import rw.ac.ur.internlink.domain.ApplicationStatus;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface ApplicationRepository extends JpaRepository<Application, Long>, JpaSpecificationExecutor<Application> {
    List<Application> findByStudentIdOrderByUpdatedAtDesc(Long studentId);
    Optional<Application> findByStudentIdAndInternshipId(Long studentId, Long internshipId);
    boolean existsByStudentIdAndInternshipId(Long studentId, Long internshipId);
    List<Application> findByInternshipIdOrderByCreatedAtDesc(Long internshipId);
    List<Application> findByInternshipCompanyIdOrderByUpdatedAtDesc(Long companyId);

    long countByStatus(ApplicationStatus status);
    long countByInternshipId(Long internshipId);
    long countByInternshipIdAndStatus(Long internshipId, ApplicationStatus status);
    long countByInternshipCompanyId(Long companyId);
    long countByInternshipCompanyIdAndStatus(Long companyId, ApplicationStatus status);
    long countByInternshipCompanyIdAndStatusAndInterviewAtAfter(Long companyId, ApplicationStatus status, Instant after);
    long countByStudentIdAndStatus(Long studentId, ApplicationStatus status);

    @Query("select a.internship.id from Application a where a.student.id = :studentId")
    List<Long> internshipIds(@Param("studentId") Long studentId);

    @Query("select a.status, count(a) from Application a group by a.status")
    List<Object[]> countGroupedByStatus();
}
