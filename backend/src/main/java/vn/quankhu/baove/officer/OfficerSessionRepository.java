package vn.quankhu.baove.officer;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;


public interface OfficerSessionRepository extends JpaRepository<OfficerSession, Long>{
    Optional<OfficerSession> findByRefreshTokenHash(String refreshTokenHash);
}
