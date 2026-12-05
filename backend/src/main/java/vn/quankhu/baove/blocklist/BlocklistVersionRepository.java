package vn.quankhu.baove.blocklist;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface BlocklistVersionRepository extends JpaRepository<BlocklistVersion, Long> {

    @Query("SELECT COALESCE(MAX(v.version), 0) FROM BlocklistVersion v")
    Integer findMaxVersion();

    @Modifying
    @Query(value = "INSERT INTO blocklist_versions (version, diff_json, published_by) " +
            "VALUES (:version, CAST(:diffJson AS jsonb), :publishedBy)",
            nativeQuery = true)
    void insertVersion(@Param("version") int version,
                       @Param("diffJson") String diffJson,
                       @Param("publishedBy") Long publishedBy);
}