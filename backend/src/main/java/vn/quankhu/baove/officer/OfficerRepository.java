package vn.quankhu.baove.officer;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

public interface OfficerRepository extends JpaRepository<Officer, Long> {

    Optional<Officer> findByUsername(String username);

    Optional<Officer> findFirstByRoleAndUnitId(vn.quankhu.baove.officer.UserRole role, Long unitId);

    /** Dùng cho quản lý tài khoản: kiểm tra username trùng khi tạo mới. */
    boolean existsByUsername(String username);

     Optional<Officer> findFirstByRoleAndUnitIdOrderByIdAsc(UserRole role, Long unitId);
}