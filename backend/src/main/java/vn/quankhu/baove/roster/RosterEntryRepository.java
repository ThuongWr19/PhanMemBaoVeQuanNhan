package vn.quankhu.baove.roster;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface RosterEntryRepository extends JpaRepository<RosterEntry, Long> {
    List<RosterEntry> findByActiveTrue();
    long countByActiveTrue();
}