package vn.quankhu.baove.appversion;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface AppVersionRepository extends JpaRepository<AppVersion, Long> {
    Optional<AppVersion> findTopByOrderByVersionCodeDesc();
    boolean existsByVersionCode(Integer versionCode);
    List<AppVersion> findAllByOrderByVersionCodeDesc();
}