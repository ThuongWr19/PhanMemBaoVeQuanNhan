package vn.quankhu.baove.officer;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface UnitOfficerAssignmentRepository extends JpaRepository<UnitOfficerAssignment, Long> {

    /** Tìm CB1 chính được gán cho đơn vị */
    Optional<UnitOfficerAssignment> findByUnitIdAndIsPrimaryTrue(Long unitId);

    /** Tìm tất cả các assignment của 1 đơn vị (chính + dự phòng) */
    List<UnitOfficerAssignment> findByUnitIdOrderByIsPrimaryDesc(Long unitId);

    /** Tìm tất cả assignment của 1 CB1 */
    List<UnitOfficerAssignment> findByOfficerId(Long officerId);

    /** Xóa assignment chính cũ của đơn vị (để thay thế) */
    @Modifying
    @Query("DELETE FROM UnitOfficerAssignment a WHERE a.unitId = :unitId AND a.isPrimary = true")
    int deletePrimaryByUnitId(@Param("unitId") Long unitId);

    /** Kiểm tra 1 officer có phải CB1 chính của đơn vị không */
    boolean existsByUnitIdAndOfficerIdAndIsPrimaryTrue(Long unitId, Long officerId);
}