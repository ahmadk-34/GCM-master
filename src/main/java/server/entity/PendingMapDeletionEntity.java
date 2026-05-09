package server.entity;

import jakarta.persistence.*;

import java.time.LocalDateTime;

/**
 * Content staff requests map removal; company or content manager approves before physical delete.
 */
@Entity
@Table(name = "pending_map_deletions")
public class PendingMapDeletionEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "map_id", nullable = false)
    private MapEntity map;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "requested_by")
    private UserEntity requestedBy;

    @Column(nullable = false)
    private String status = "PENDING";

    @Column(name = "created_at")
    private LocalDateTime createdAt;

    public PendingMapDeletionEntity() {}

    public Integer getId() { return id; }
    public MapEntity getMap() { return map; }
    public UserEntity getRequestedBy() { return requestedBy; }
    public String getStatus() { return status; }
    public LocalDateTime getCreatedAt() { return createdAt; }

    public void setId(Integer id) { this.id = id; }
    public void setMap(MapEntity map) { this.map = map; }
    public void setRequestedBy(UserEntity requestedBy) { this.requestedBy = requestedBy; }
    public void setStatus(String status) { this.status = status; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}
