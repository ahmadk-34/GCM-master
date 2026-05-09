package common;

import java.io.Serial;
import java.io.Serializable;

/**
 * DTO for user notifications (subscription expiry, new version, etc.).
 */
public class Notification implements Serializable {
    @Serial private static final long serialVersionUID = 1L;

    private int id;
    private int userId;
    private String message;
    private String type;     // "EXPIRY_REMINDER", "NEW_VERSION", "PRICE_CHANGE", "GENERAL", ...
    private boolean read;
    private String createdAt;
    /** Deep-link target, e.g. refType VERSION + refId = city_versions.id */
    private String refType;
    private Integer refId;

    public Notification() {}

    public Notification(int id, int userId, String message, String type,
                        boolean read, String createdAt) {
        this(id, userId, message, type, read, createdAt, null, null);
    }

    public Notification(int id, int userId, String message, String type,
                        boolean read, String createdAt, String refType, Integer refId) {
        this.id = id;
        this.userId = userId;
        this.message = message;
        this.type = type;
        this.read = read;
        this.createdAt = createdAt;
        this.refType = refType;
        this.refId = refId;
    }

    public int getId()          { return id; }
    public int getUserId()      { return userId; }
    public String getMessage()  { return message; }
    public String getType()     { return type; }
    public boolean isRead()     { return read; }
    public String getCreatedAt(){ return createdAt; }
    public String getRefType()  { return refType; }
    public Integer getRefId()    { return refId; }

    public void setId(int id)                  { this.id = id; }
    public void setUserId(int userId)          { this.userId = userId; }
    public void setMessage(String message)     { this.message = message; }
    public void setType(String type)           { this.type = type; }
    public void setRead(boolean read)          { this.read = read; }
    public void setCreatedAt(String createdAt) { this.createdAt = createdAt; }
    public void setRefType(String refType)     { this.refType = refType; }
    public void setRefId(Integer refId)        { this.refId = refId; }
}
