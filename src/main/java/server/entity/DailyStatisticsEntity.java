package server.entity;

import jakarta.persistence.*;
import java.time.LocalDate;

/**
 * Stores daily usage statistics per city.
 */
@Entity
@Table(name = "daily_statistics",
       uniqueConstraints = @UniqueConstraint(columnNames = {"stat_date", "city_id"}))
public class DailyStatisticsEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @Column(name = "stat_date", nullable = false)
    private LocalDate statDate;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "city_id", nullable = false)
    private CityEntity city;

    @Column(name = "purchase_count", nullable = false)
    private Integer purchaseCount = 0;

    @Column(name = "subscription_count", nullable = false)
    private Integer subscriptionCount = 0;

    @Column(name = "renewal_count", nullable = false)
    private Integer renewalCount = 0;

    @Column(name = "view_count", nullable = false)
    private Integer viewCount = 0;

    /** Map archive downloads completed under an active subscription (§8). */
    @Column(name = "download_count", nullable = false)
    private Integer downloadCount = 0;

    public DailyStatisticsEntity() {}

    // ── getters ──
    public Integer getId()              { return id; }
    public LocalDate getStatDate()      { return statDate; }
    public CityEntity getCity()         { return city; }
    public Integer getPurchaseCount()   { return purchaseCount; }
    public Integer getSubscriptionCount(){ return subscriptionCount; }
    public Integer getRenewalCount()    { return renewalCount; }
    public Integer getViewCount()       { return viewCount; }
    public Integer getDownloadCount()   { return downloadCount; }

    // ── setters ──
    public void setId(Integer id)                        { this.id = id; }
    public void setStatDate(LocalDate statDate)          { this.statDate = statDate; }
    public void setCity(CityEntity city)                 { this.city = city; }
    public void setPurchaseCount(Integer c)              { this.purchaseCount = c; }
    public void setSubscriptionCount(Integer c)          { this.subscriptionCount = c; }
    public void setRenewalCount(Integer c)               { this.renewalCount = c; }
    public void setViewCount(Integer c)                  { this.viewCount = c; }
    public void setDownloadCount(Integer c)              { this.downloadCount = c; }

    /** Increment helpers */
    public void incrementPurchases()     { this.purchaseCount++; }
    public void incrementSubscriptions() { this.subscriptionCount++; }
    public void incrementRenewals()      { this.renewalCount++; }
    public void incrementViews()         { this.viewCount++; }
    public void incrementDownloads()     { this.downloadCount++; }
}
