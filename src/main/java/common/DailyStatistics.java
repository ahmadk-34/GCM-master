package common;

import java.io.Serial;
import java.io.Serializable;

/**
 * DTO for daily usage statistics.
 */
public class DailyStatistics implements Serializable {
    @Serial private static final long serialVersionUID = 1L;

    private int id;
    private String date;
    private int cityId;
    private String cityName;
    private int purchaseCount;
    private int subscriptionCount;
    private int renewalCount;
    private int viewCount;
    /** Subscriber map archive downloads counted server-side (§8). */
    private int downloadCount;

    public DailyStatistics() {}

    public DailyStatistics(int id, String date, int cityId, String cityName,
                           int purchaseCount, int subscriptionCount,
                           int renewalCount, int viewCount, int downloadCount) {
        this.id = id;
        this.date = date;
        this.cityId = cityId;
        this.cityName = cityName;
        this.purchaseCount = purchaseCount;
        this.subscriptionCount = subscriptionCount;
        this.renewalCount = renewalCount;
        this.viewCount = viewCount;
        this.downloadCount = downloadCount;
    }

    public int getId()                  { return id; }
    public String getDate()             { return date; }
    public int getCityId()              { return cityId; }
    public String getCityName()         { return cityName; }
    public int getPurchaseCount()       { return purchaseCount; }
    public int getSubscriptionCount()   { return subscriptionCount; }
    public int getRenewalCount()        { return renewalCount; }
    public int getViewCount()           { return viewCount; }
    public int getDownloadCount()       { return downloadCount; }

    public void setId(int id)                             { this.id = id; }
    public void setDate(String date)                      { this.date = date; }
    public void setCityId(int cityId)                     { this.cityId = cityId; }
    public void setCityName(String cityName)              { this.cityName = cityName; }
    public void setPurchaseCount(int c)                   { this.purchaseCount = c; }
    public void setSubscriptionCount(int c)               { this.subscriptionCount = c; }
    public void setRenewalCount(int c)                    { this.renewalCount = c; }
    public void setViewCount(int c)                       { this.viewCount = c; }
    public void setDownloadCount(int c)                   { this.downloadCount = c; }
}
