package server.entity;

import jakarta.persistence.*;
import java.time.LocalDateTime;

/**
 * Notification sent to a user (subscription expiry, new version, etc.).
 */
@Entity
@Table(name = "notifications")
public class NotificationEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private UserEntity user;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String message;

    @Column(nullable = false)
    private String type;   // EXPIRY_REMINDER, NEW_VERSION, PRICE_CHANGE, GENERAL, PENDING_VERSION_APPROVAL, PENDING_PRICE_APPROVAL

    /** Optional deep-link: e.g. VERSION + version row id, or CITY + city id */
    @Column(name = "ref_type", length = 32)
    private String refType;

    @Column(name = "ref_id")
    private Integer refId;

    @Column(name = "is_read", nullable = false)
    private Boolean isRead = false;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt = LocalDateTime.now();

    public NotificationEntity() {}

    // ── getters ──
    public Integer getId()            { return id; }
    public UserEntity getUser()       { return user; }
    public String getMessage()        { return message; }
    public String getType()           { return type; }
    public String getRefType()        { return refType; }
    public Integer getRefId()         { return refId; }
    public Boolean getIsRead()        { return isRead; }
    public LocalDateTime getCreatedAt(){ return createdAt; }

    // ── setters ──
    public void setId(Integer id)                    { this.id = id; }
    public void setUser(UserEntity user)             { this.user = user; }
    public void setMessage(String message)           { this.message = message; }
    public void setType(String type)                 { this.type = type; }
    public void setRefType(String refType)           { this.refType = refType; }
    public void setRefId(Integer refId)              { this.refId = refId; }
    public void setIsRead(Boolean isRead)            { this.isRead = isRead; }
    public void setCreatedAt(LocalDateTime createdAt){ this.createdAt = createdAt; }
}
