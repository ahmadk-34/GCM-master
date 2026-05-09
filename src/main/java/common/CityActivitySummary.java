package common;

import java.io.Serial;
import java.io.Serializable;

/**
 * Per-city aggregates for activity reports (§8 — multi-city / comparison views).
 */
public class CityActivitySummary implements Serializable {
    @Serial private static final long serialVersionUID = 1L;

    private int cityId;
    private String cityName;
    private int mapCount;
    private int oneTimePurchases;
    private int subscriptions;
    private int renewals;
    private int views;
    /** Map archive downloads attributed to an active subscription (§8). */
    private int subscriberMapDownloads;

    public CityActivitySummary() {}

    public CityActivitySummary(int cityId, String cityName, int mapCount,
                               int oneTimePurchases, int subscriptions, int renewals,
                               int views, int subscriberMapDownloads) {
        this.cityId = cityId;
        this.cityName = cityName;
        this.mapCount = mapCount;
        this.oneTimePurchases = oneTimePurchases;
        this.subscriptions = subscriptions;
        this.renewals = renewals;
        this.views = views;
        this.subscriberMapDownloads = subscriberMapDownloads;
    }

    public int getCityId()                  { return cityId; }
    public String getCityName()              { return cityName; }
    public int getMapCount()                 { return mapCount; }
    public int getOneTimePurchases()         { return oneTimePurchases; }
    public int getSubscriptions()          { return subscriptions; }
    public int getRenewals()                 { return renewals; }
    public int getViews()                    { return views; }
    public int getSubscriberMapDownloads()   { return subscriberMapDownloads; }

    public void setCityId(int cityId)                        { this.cityId = cityId; }
    public void setCityName(String cityName)                 { this.cityName = cityName; }
    public void setMapCount(int mapCount)                    { this.mapCount = mapCount; }
    public void setOneTimePurchases(int c)                    { this.oneTimePurchases = c; }
    public void setSubscriptions(int c)                      { this.subscriptions = c; }
    public void setRenewals(int c)                           { this.renewals = c; }
    public void setViews(int c)                              { this.views = c; }
    public void setSubscriberMapDownloads(int c)             { this.subscriberMapDownloads = c; }
}
