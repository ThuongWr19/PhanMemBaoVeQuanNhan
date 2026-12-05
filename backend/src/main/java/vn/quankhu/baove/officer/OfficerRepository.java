package vn.quankhu.baove.officer;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

public interface OfficerRepository extends JpaRepository<Officer, Long>{
    Optional<Officer> findByUsername(String username);
}
