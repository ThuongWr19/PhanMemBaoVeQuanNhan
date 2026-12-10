package vn.quankhu.baove.roster;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "roster_imports")
public class RosterImport {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    public Long id;

    @Column(name = "file_name", nullable = false)
    public String fileName;

    @Column(name = "imported_by", nullable = false)
    public Long importedBy;

    @Column(name = "unit_id")
    public Long unitId;

    @Column(name = "total_records", nullable = false)
    public int totalRecords = 0;

    @Column(name = "error_count", nullable = false)
    public int errorCount = 0;

    @Column(name = "new_count", nullable = false)
    public int newCount = 0;

    @Column(name = "removed_count", nullable = false)
    public int removedCount = 0;

    @Column(name = "changed_unit_count", nullable = false)
    public int changedUnitCount = 0;

    @Column(nullable = false, length = 20)
    public String status = "PENDING";

    @Column(columnDefinition = "text")
    public String note;

    @Column(name = "imported_at", insertable = false, updatable = false)
    public Instant importedAt;
}