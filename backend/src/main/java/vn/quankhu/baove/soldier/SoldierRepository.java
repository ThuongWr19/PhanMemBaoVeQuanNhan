package vn.quankhu.baove.soldier;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

public interface SoldierRepository extends JpaRepository<Soldier, Long>{
    Optional<Soldier> findByServiceNumber(String serviceNumber);
}
