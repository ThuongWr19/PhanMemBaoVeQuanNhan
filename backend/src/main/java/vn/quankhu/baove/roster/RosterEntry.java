package vn.quankhu.baove.roster;

import jakarta.persistence.*;
import java.time.Instant;
import java.time.LocalDate;

@Entity
@Table(name = "roster_entries")
public class RosterEntry {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    public Long id;

    @Column(name = "import_id")
    public Long importId;

    @Column(name = "service_number", nullable = false, unique = true)
    public String serviceNumber;

    @Column(name = "full_name", nullable = false)
    public String fullName;

    @Column(name = "birth_date")
    public LocalDate birthDate;

    public String rank;
    public String position;

    @Column(name = "unit_id")
    public Long unitId;

    @Column(name = "unit_code")
    public String unitCode;

    public String phone;

    @Column(nullable = false)
    public boolean active = true;

    @Column(name = "created_at", insertable = false, updatable = false)
    public Instant createdAt;

    @Column(name = "updated_at", insertable = false, updatable = false)
    public Instant updatedAt;
}