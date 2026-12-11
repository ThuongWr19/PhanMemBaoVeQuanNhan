package vn.quankhu.baove.soldier;

import jakarta.persistence.*;
import java.time.Instant;
import java.time.LocalDate;

@Entity
@Table(name = "soldiers")
public class Soldier {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "full_name", nullable = false)
    private String fullName;

    @Column(name = "service_number", nullable = false, unique = true, length = 50)
    private String serviceNumber;

    @Column(name = "birth_date")
    private LocalDate birthDate;

    private String rank;
    private String position;

    @Column(name = "unit_id", nullable = false)
    private Long unitId;

    private String phone;

    @Column(nullable = false)
    private boolean active = true;

    @Column(name = "created_at", insertable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", insertable = false, updatable = false)
    private Instant updatedAt;

    // getters
    public Long       getId()              { return id; }
    public String     getFullName()        { return fullName; }
    public String     getServiceNumber()   { return serviceNumber; }
    public LocalDate  getBirthDate()       { return birthDate; }
    public String     getRank()            { return rank; }
    public String     getPosition()        { return position; }
    public Long       getUnitId()          { return unitId; }
    public String     getPhone()           { return phone; }
    public boolean    isActive()           { return active; }
    public Instant    getCreatedAt()       { return createdAt; }
    public Instant    getUpdatedAt()       { return updatedAt; }

    // setters
    public void setId(Long id) { this.id = id; }
    public void setFullName(String fullName)          { this.fullName = fullName; }
    public void setServiceNumber(String serviceNumber){ this.serviceNumber = serviceNumber; }
    public void setBirthDate(LocalDate birthDate)     { this.birthDate = birthDate; }
    public void setRank(String rank)                  { this.rank = rank; }
    public void setPosition(String position)          { this.position = position; }
    public void setUnitId(Long unitId)                { this.unitId = unitId; }
    public void setPhone(String phone)                { this.phone = phone; }
    public void setActive(boolean active)             { this.active = active; }
}