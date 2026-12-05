package vn.quankhu.baove.unit;

import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import jakarta.persistence.*;

@Entity 
@Table(name = "units")
public class Unit {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 50)
    private String code;

    @Column(nullable = false)
    private String name;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.NAMED_ENUM)
    @Column(nullable = false, columnDefinition = "unit_level")
    private UnitLevel level;

    @Column(name = "parent_id")
    private Long parentId;

    @Column(length = 500)
    private String path;

    @Column(nullable = false)
    private boolean active = true;

    public Long getId() { return id; }
    public String getCode() { return code; }
    public String getName() { return name; }
    public UnitLevel getLevel() { return level; }
    public Long getParentId() { return parentId; }
    public String getPath() { return path; }
    public boolean isActive() { return active; }
}
