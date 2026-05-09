package server.entity;

import jakarta.persistence.*;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "cities")
public class CityEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @Column(nullable = false)
    private String name;

    @Column(columnDefinition = "TEXT")
    private String description;

    @Column(name = "one_time_price", nullable = false)
    private Double oneTimePrice;

    @Column(name = "subscription_price", nullable = false)
    private Double subscriptionPrice = 0.0;

    @Column(nullable = false)
    private Integer version = 1;

    @Column(name = "is_approved", nullable = false)
    private Boolean isApproved = false;

    /** Company manager: hide entire city from customer catalog and purchase (editors still see it). */
    @Column(name = "hidden_from_customers", nullable = false)
    private Boolean hiddenFromCustomers = false;

    /** Snapshot after last approved version — used to summarize changes for the next pending review. */
    @Column(name = "published_map_count")
    private Integer publishedMapCount;
    @Column(name = "published_poi_count")
    private Integer publishedPoiCount;
    @Column(name = "published_tour_count")
    private Integer publishedTourCount;
    @Column(name = "published_description_length")
    private Integer publishedDescriptionLength;

    @Column(name = "price_approved", nullable = false)
    private Boolean priceApproved = false;

    @Column(name = "pending_one_time_price")
    private Double pendingOneTimePrice;

    @Column(name = "pending_subscription_price")
    private Double pendingSubscriptionPrice;

    @Lob
    @Column(name = "hero_image", columnDefinition = "LONGBLOB")
    private byte[] heroImageData;

    @OneToMany(mappedBy = "city", fetch = FetchType.LAZY, cascade = CascadeType.ALL)
    private List<MapEntity> maps = new ArrayList<>();

    @OneToMany(mappedBy = "city", fetch = FetchType.LAZY, cascade = CascadeType.ALL)
    private List<TourEntity> tours = new ArrayList<>();

    public CityEntity() {}

    // ── getters ──
    public Integer getId()                      { return id; }
    public String getName()                     { return name; }
    public String getDescription()              { return description; }
    public Double getOneTimePrice()             { return oneTimePrice; }
    public Double getSubscriptionPrice()        { return subscriptionPrice; }
    public Integer getVersion()                 { return version; }
    public Boolean getIsApproved()              { return isApproved; }
    public Boolean getHiddenFromCustomers()     { return hiddenFromCustomers; }
    public Integer getPublishedMapCount()       { return publishedMapCount; }
    public Integer getPublishedPoiCount()       { return publishedPoiCount; }
    public Integer getPublishedTourCount()      { return publishedTourCount; }
    public Integer getPublishedDescriptionLength() { return publishedDescriptionLength; }
    public Boolean getPriceApproved()           { return priceApproved; }
    public Double getPendingOneTimePrice()      { return pendingOneTimePrice; }
    public Double getPendingSubscriptionPrice() { return pendingSubscriptionPrice; }
    public byte[] getHeroImageData()            { return heroImageData; }
    public List<MapEntity> getMaps()            { return maps; }
    public List<TourEntity> getTours()          { return tours; }

    // ── setters ──
    public void setId(Integer id)                                  { this.id = id; }
    public void setName(String name)                               { this.name = name; }
    public void setDescription(String description)                 { this.description = description; }
    public void setOneTimePrice(Double p)                          { this.oneTimePrice = p; }
    public void setSubscriptionPrice(Double p)                     { this.subscriptionPrice = p; }
    public void setVersion(Integer v)                              { this.version = v; }
    public void setIsApproved(Boolean a)                           { this.isApproved = a; }
    public void setHiddenFromCustomers(Boolean h)                  { this.hiddenFromCustomers = h; }
    public void setPublishedMapCount(Integer n)                    { this.publishedMapCount = n; }
    public void setPublishedPoiCount(Integer n)                    { this.publishedPoiCount = n; }
    public void setPublishedTourCount(Integer n)                   { this.publishedTourCount = n; }
    public void setPublishedDescriptionLength(Integer n)           { this.publishedDescriptionLength = n; }
    public void setPriceApproved(Boolean pa)                       { this.priceApproved = pa; }
    public void setPendingOneTimePrice(Double p)                   { this.pendingOneTimePrice = p; }
    public void setPendingSubscriptionPrice(Double p)              { this.pendingSubscriptionPrice = p; }
    public void setHeroImageData(byte[] heroImageData)             { this.heroImageData = heroImageData; }
}
