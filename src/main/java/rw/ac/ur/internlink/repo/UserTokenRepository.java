package rw.ac.ur.internlink.repo;

import org.springframework.data.jpa.repository.JpaRepository;
import rw.ac.ur.internlink.domain.UserToken;

import java.util.Optional;

public interface UserTokenRepository extends JpaRepository<UserToken, Long> {
    Optional<UserToken> findByToken(String token);
}
