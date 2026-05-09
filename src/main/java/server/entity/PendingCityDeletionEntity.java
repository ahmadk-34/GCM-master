package server.entity;

import jakarta.persistence.*;

import java.time.LocalDateTime;

/**
 * Content staff requests whole-city removal; company or content manager approves before physical delete.
 */
@Entity
@Table(name = "pending_city_deletions")
public class PendingCityDeletionEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "city_id", nullable = false)
    private CityEntity city;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "requested_by")
    private UserEntity requestedBy;

    @Column(nullable = false)
    private String status = "PENDING";

    @Column(name = "created_at")
    private LocalDateTime createdAt;

    public PendingCityDeletionEntity() {}

    public Integer getId() { return id; }
    public CityEntity getCity() { return city; }
    public UserEntity getRequestedBy() { return requestedBy; }
    public String getStatus() { return status; }
    public LocalDateTime getCreatedAt() { return createdAt; }

    public void setId(Integer id) { this.id = id; }
    public void setCity(CityEntity city) { this.city = city; }
    public void setRequestedBy(UserEntity requestedBy) { this.requestedBy = requestedBy; }
    public void setStatus(String status) { this.status = status; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}
