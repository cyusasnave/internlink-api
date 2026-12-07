package rw.ac.ur.internlink.repo;

import org.springframework.data.jpa.repository.JpaRepository;
import rw.ac.ur.internlink.domain.ApplicationEvent;

import java.util.List;

public interface ApplicationEventRepository extends JpaRepository<ApplicationEvent, Long> {
    List<ApplicationEvent> findByApplicationIdOrderByCreatedAtAsc(Long applicationId);
}
