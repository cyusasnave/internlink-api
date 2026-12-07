package rw.ac.ur.internlink.repo;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import rw.ac.ur.internlink.domain.Message;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface MessageRepository extends JpaRepository<Message, Long> {
    List<Message> findByApplicationIdOrderByCreatedAtAsc(Long applicationId);
    Optional<Message> findFirstByApplicationIdOrderByCreatedAtDesc(Long applicationId);
    long countByApplicationIdAndSenderIdNotAndReadAtIsNull(Long applicationId, Long senderId);

    @Modifying
    @Query("update Message m set m.readAt = :now where m.application.id = :applicationId and m.sender.id <> :userId and m.readAt is null")
    int markRead(@Param("applicationId") Long applicationId, @Param("userId") Long userId, @Param("now") Instant now);

    @Query("select distinct m.application.id from Message m where m.application.student.user.id = :userId")
    List<Long> threadIdsForStudent(@Param("userId") Long userId);

    @Query("select distinct m.application.id from Message m where m.application.internship.company.user.id = :userId")
    List<Long> threadIdsForCompany(@Param("userId") Long userId);

    @Query("select count(m) from Message m where m.readAt is null and m.sender.id <> :userId and m.application.student.user.id = :userId")
    long unreadForStudent(@Param("userId") Long userId);

    @Query("select count(m) from Message m where m.readAt is null and m.sender.id <> :userId and m.application.internship.company.user.id = :userId")
    long unreadForCompany(@Param("userId") Long userId);
}
