package server.entity;

import jakarta.persistence.*;
import java.time.LocalDate;

/**
 * Record of a customer's purchase (one-time or subscription).
 */
@Entity
@Table(name = "purchases")
public class PurchaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "customer_id", nullable = false)
    private CustomerEntity customer;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "city_id", nullable = false)
    private CityEntity city;

    @Column(name = "purchase_type", nullable = false)
    private String purchaseType;   // "ONE_TIME" or "SUBSCRIPTION"

    @Column(name = "purchase_date", nullable = false)
    private LocalDate purchaseDate = LocalDate.now();

    @Column(name = "expiry_date")
    private LocalDate expiryDate;  // null for one-time

    @Column(name = "version_at_purchase", nullable = false)
    private Integer versionAtPurchase;

    @Column(name = "price_paid", nullable = false)
    private Double pricePaid;

    @Column(nullable = false)
    private Boolean active = true;

    /** ONE_TIME only: legacy city flag; per-map tracking uses {@code OneTimeMapDownloadEntity} */
    @Column(name = "one_time_download_used", nullable = false)
    private Boolean oneTimeDownloadUsed = false;

    /** SUBSCRIPTION: 3-day expiry reminder notification sent once (in-app banner) */
    @Column(name = "expiry_reminder_sent", nullable = false)
    private Boolean expiryReminderSent = false;

    /** SUBSCRIPTION: customer cancelled auto-renewal; access stays active until {@link #expiryDate}. */
    @Column(name = "cancelled", nullable = false)
    private Boolean cancelled = false;

    public PurchaseEntity() {}

    // ── getters ──
    public Integer getId()                  { return id; }
    public CustomerEntity getCustomer()     { return customer; }
    public CityEntity getCity()             { return city; }
    public String getPurchaseType()         { return purchaseType; }
    public LocalDate getPurchaseDate()      { return purchaseDate; }
    public LocalDate getExpiryDate()        { return expiryDate; }
    public Integer getVersionAtPurchase()   { return versionAtPurchase; }
    public Double getPricePaid()            { return pricePaid; }
    public Boolean getActive()              { return active; }
    public Boolean getOneTimeDownloadUsed() { return oneTimeDownloadUsed; }
    public Boolean getExpiryReminderSent() { return expiryReminderSent; }
    public Boolean getCancelled()             { return cancelled; }

    // ── setters ──
    public void setId(Integer id)                         { this.id = id; }
    public void setCustomer(CustomerEntity customer)      { this.customer = customer; }
    public void setCity(CityEntity city)                  { this.city = city; }
    public void setPurchaseType(String purchaseType)      { this.purchaseType = purchaseType; }
    public void setPurchaseDate(LocalDate purchaseDate)   { this.purchaseDate = purchaseDate; }
    public void setExpiryDate(LocalDate expiryDate)       { this.expiryDate = expiryDate; }
    public void setVersionAtPurchase(Integer v)           { this.versionAtPurchase = v; }
    public void setPricePaid(Double pricePaid)            { this.pricePaid = pricePaid; }
    public void setActive(Boolean active)                 { this.active = active; }
    public void setOneTimeDownloadUsed(Boolean u)         { this.oneTimeDownloadUsed = u; }
    public void setExpiryReminderSent(Boolean expiryReminderSent) { this.expiryReminderSent = expiryReminderSent; }
    public void setCancelled(Boolean cancelled)                     { this.cancelled = cancelled; }
}
