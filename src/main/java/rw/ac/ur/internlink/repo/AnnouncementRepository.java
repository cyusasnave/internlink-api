package rw.ac.ur.internlink.repo;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import rw.ac.ur.internlink.domain.Announcement;
import rw.ac.ur.internlink.domain.Audience;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;

public interface AnnouncementRepository extends JpaRepository<Announcement, Long> {
    List<Announcement> findAllByOrderByCreatedAtDesc();

    @Query("select a from Announcement a where a.active = true and (a.expiresAt is null or a.expiresAt >= :today) "
            + "and a.audience in :audiences order by a.createdAt desc")
    List<Announcement> findActive(@Param("audiences") Collection<Audience> audiences, @Param("today") LocalDate today);
}
