package rw.ac.ur.internlink.repo;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import rw.ac.ur.internlink.domain.Bookmark;

import java.util.List;
import java.util.Optional;

public interface BookmarkRepository extends JpaRepository<Bookmark, Long> {
    List<Bookmark> findByStudentIdOrderByCreatedAtDesc(Long studentId);
    Optional<Bookmark> findByStudentIdAndInternshipId(Long studentId, Long internshipId);
    boolean existsByStudentIdAndInternshipId(Long studentId, Long internshipId);

    @Query("select b.internship.id from Bookmark b where b.student.id = :studentId")
    List<Long> internshipIds(@Param("studentId") Long studentId);
}
