package vn.quankhu.baove.roster;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface RosterImportRepository extends JpaRepository<RosterImport, Long> {
    List<RosterImport> findTop50ByOrderByIdDesc();
}