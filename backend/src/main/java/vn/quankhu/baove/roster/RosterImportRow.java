package vn.quankhu.baove.roster;

import jakarta.persistence.*;
import java.time.LocalDate;

@Entity
@Table(name = "roster_import_rows")
public class RosterImportRow {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    public Long id;

    @Column(name = "import_id", nullable = false)
    public Long importId;

    @Column(name = "row_no", nullable = false)
    public int rowNo;

    @Column(name = "service_number")
    public String serviceNumber;

    @Column(name = "full_name")
    public String fullName;

    @Column(name = "birth_date_raw")
    public String birthDateRaw;

    @Column(name = "birth_date")
    public LocalDate birthDate;

    public String rank;
    public String position;

    @Column(name = "unit_code")
    public String unitCode;

    @Column(name = "unit_id")
    public Long unitId;

    public String phone;
    public String error;
}