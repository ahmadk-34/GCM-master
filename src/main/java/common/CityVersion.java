package common;

import java.io.Serial;
import java.io.Serializable;

/**
 * DTO for city map collection version.
 */
public class CityVersion implements Serializable {
    @Serial private static final long serialVersionUID = 1L;

    private int id;
    private int cityId;
    private String cityName;
    private int versionNumber;
    private String status;       // "DRAFT", "PENDING", "APPROVED", "REJECTED"
    private Integer approvedBy;
    private String approvedDate;
    private String submittedDate;
    private String rejectionReason;

    public CityVersion() {}

    public CityVersion(int id, int cityId, String cityName, int versionNumber,
                       String status, Integer approvedBy, String approvedDate,
                       String submittedDate, String rejectionReason) {
        this.id = id;
        this.cityId = cityId;
        this.cityName = cityName;
        this.versionNumber = versionNumber;
        this.status = status;
        this.approvedBy = approvedBy;
        this.approvedDate = approvedDate;
        this.submittedDate = submittedDate;
        this.rejectionReason = rejectionReason;
    }

    public int getId()                  { return id; }
    public int getCityId()              { return cityId; }
    public String getCityName()         { return cityName; }
    public int getVersionNumber()       { return versionNumber; }
    public String getStatus()           { return status; }
    public Integer getApprovedBy()      { return approvedBy; }
    public String getApprovedDate()     { return approvedDate; }
    public String getSubmittedDate()    { return submittedDate; }
    public String getRejectionReason()  { return rejectionReason; }

    public void setId(int id)                          { this.id = id; }
    public void setCityId(int cityId)                  { this.cityId = cityId; }
    public void setCityName(String cityName)           { this.cityName = cityName; }
    public void setVersionNumber(int v)                { this.versionNumber = v; }
    public void setStatus(String status)               { this.status = status; }
    public void setApprovedBy(Integer approvedBy)      { this.approvedBy = approvedBy; }
    public void setApprovedDate(String d)              { this.approvedDate = d; }
    public void setSubmittedDate(String d)             { this.submittedDate = d; }
    public void setRejectionReason(String r)           { this.rejectionReason = r; }
}
