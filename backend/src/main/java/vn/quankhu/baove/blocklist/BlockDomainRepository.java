package vn.quankhu.baove.blocklist;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface BlockDomainRepository extends JpaRepository<BlockDomain, Long> {
    Optional<BlockDomain> findByDomainIgnoreCase(String domain);
    List<BlockDomain> findByStatusOrderByCreatedAtDesc(BlockStatus status);
    List<BlockDomain> findByStatusOrderByDomainAsc(BlockStatus status);
}