package vn.quankhu.baove.roster;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface RosterImportRowRepository extends JpaRepository<RosterImportRow, Long> {
    List<RosterImportRow> findByImportIdOrderByRowNoAsc(Long importId);
    long countByImportIdAndErrorIsNotNull(Long importId);
}