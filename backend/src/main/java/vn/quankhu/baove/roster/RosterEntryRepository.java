package vn.quankhu.baove.roster;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface RosterEntryRepository extends JpaRepository<RosterEntry, Long> {
    List<RosterEntry> findByActiveTrue();
    long countByActiveTrue();
    Optional<RosterEntry> findByServiceNumberAndActiveTrue(String serviceNumber);
}