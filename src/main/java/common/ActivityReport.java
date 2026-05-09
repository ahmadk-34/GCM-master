package common;

import java.io.Serial;
import java.io.Serializable;
import java.util.List;

/**
 * DTO for activity reports (used in manager dashboards / histograms).
 */
public class ActivityReport implements Serializable {
    @Serial private static final long serialVersionUID = 1L;

    private Integer cityId;      // null = all cities
    private String cityName;
    private String fromDate;
    private String toDate;
    private int totalMaps;
    private int totalOneTimePurchases;
    private int totalSubscriptions;
    private int totalRenewals;
    private int totalViews;
    private int totalDownloads;
    private List<DailyStatistics> dailyBreakdown;
    /** Populated for “all cities” reports — §8 per-city breakdown. */
    private List<CityActivitySummary> citySummaries;

    public ActivityReport() {}

    public Integer getCityId()                     { return cityId; }
    public String getCityName()                    { return cityName; }
    public String getFromDate()                    { return fromDate; }
    public String getToDate()                      { return toDate; }
    public int getTotalMaps()                      { return totalMaps; }
    public int getTotalOneTimePurchases()           { return totalOneTimePurchases; }
    public int getTotalSubscriptions()              { return totalSubscriptions; }
    public int getTotalRenewals()                   { return totalRenewals; }
    public int getTotalViews()                      { return totalViews; }
    public int getTotalDownloads()                  { return totalDownloads; }
    public List<DailyStatistics> getDailyBreakdown(){ return dailyBreakdown; }
    public List<CityActivitySummary> getCitySummaries()          { return citySummaries; }

    public void setCityId(Integer cityId)                       { this.cityId = cityId; }
    public void setCityName(String cityName)                    { this.cityName = cityName; }
    public void setFromDate(String fromDate)                    { this.fromDate = fromDate; }
    public void setToDate(String toDate)                        { this.toDate = toDate; }
    public void setTotalMaps(int totalMaps)                     { this.totalMaps = totalMaps; }
    public void setTotalOneTimePurchases(int c)                 { this.totalOneTimePurchases = c; }
    public void setTotalSubscriptions(int c)                    { this.totalSubscriptions = c; }
    public void setTotalRenewals(int c)                         { this.totalRenewals = c; }
    public void setTotalViews(int c)                            { this.totalViews = c; }
    public void setTotalDownloads(int c)                        { this.totalDownloads = c; }
    public void setDailyBreakdown(List<DailyStatistics> d)      { this.dailyBreakdown = d; }
    public void setCitySummaries(List<CityActivitySummary> c)   { this.citySummaries = c; }
}
