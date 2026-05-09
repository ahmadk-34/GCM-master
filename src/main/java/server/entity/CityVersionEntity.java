package server.entity;

import jakarta.persistence.*;
import java.time.LocalDateTime;

/**
 * Tracks version approval workflow for a city's map collection.
 */
@Entity
@Table(name = "city_versions")
public class CityVersionEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "city_id", nullable = false)
    private CityEntity city;

    @Column(name = "version_number", nullable = false)
    private Integer versionNumber;

    @Column(nullable = false)
    private String status = "DRAFT";  // DRAFT, PENDING, APPROVED, REJECTED

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "approved_by")
    private UserEntity approvedBy;

    @Column(name = "approved_date")
    private LocalDateTime approvedDate;

    @Column(name = "submitted_date")
    private LocalDateTime submittedDate;

    @Column(name = "rejection_reason", columnDefinition = "TEXT")
    private String rejectionReason;

    public CityVersionEntity() {}

    // ── getters ──
    public Integer getId()                  { return id; }
    public CityEntity getCity()             { return city; }
    public Integer getVersionNumber()       { return versionNumber; }
    public String getStatus()               { return status; }
    public UserEntity getApprovedBy()       { return approvedBy; }
    public LocalDateTime getApprovedDate()  { return approvedDate; }
    public LocalDateTime getSubmittedDate() { return submittedDate; }
    public String getRejectionReason()      { return rejectionReason; }

    // ── setters ──
    public void setId(Integer id)                          { this.id = id; }
    public void setCity(CityEntity city)                   { this.city = city; }
    public void setVersionNumber(Integer v)                { this.versionNumber = v; }
    public void setStatus(String status)                   { this.status = status; }
    public void setApprovedBy(UserEntity approvedBy)       { this.approvedBy = approvedBy; }
    public void setApprovedDate(LocalDateTime d)           { this.approvedDate = d; }
    public void setSubmittedDate(LocalDateTime d)          { this.submittedDate = d; }
    public void setRejectionReason(String rejectionReason) { this.rejectionReason = rejectionReason; }
}
