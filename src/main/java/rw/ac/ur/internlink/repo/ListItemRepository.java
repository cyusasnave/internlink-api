package rw.ac.ur.internlink.repo;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import rw.ac.ur.internlink.domain.ListItem;

import java.util.List;
import java.util.Optional;

public interface ListItemRepository extends JpaRepository<ListItem, Long> {
    List<ListItem> findByStudentIdOrderByCreatedAtDesc(Long studentId);
    Optional<ListItem> findByStudentIdAndInternshipId(Long studentId, Long internshipId);
    boolean existsByStudentIdAndInternshipId(Long studentId, Long internshipId);
    long countByStudentId(Long studentId);

    @Query("select l.internship.id from ListItem l where l.student.id = :studentId")
    List<Long> internshipIds(@Param("studentId") Long studentId);
}
