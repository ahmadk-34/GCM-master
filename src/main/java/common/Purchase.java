package common;

import java.io.Serial;
import java.io.Serializable;

/**
 * DTO for a customer purchase (one-time or subscription).
 */
public class Purchase implements Serializable {
    @Serial private static final long serialVersionUID = 3L;

    private int id;
    private int customerId;
    private int cityId;
    private String cityName;
    private String purchaseType;   // "ONE_TIME" or "SUBSCRIPTION"
    private String purchaseDate;
    private String expiryDate;     // null for one-time
    private int versionAtPurchase;
    private double pricePaid;
    private boolean active;
    /** ONE_TIME legacy flag; per-map download tracking is on the server */
    private boolean oneTimeDownloadConsumed;
    /** Whether the city is approved for customers (false = draft; hide from “My purchases” for customers). */
    private boolean cityApproved = true;
    /** SUBSCRIPTION: cancelled; no renewal, access until {@link #expiryDate}. */
    private boolean cancelled;

    public Purchase() {}

    public Purchase(int id, int customerId, int cityId, String cityName,
                    String purchaseType, String purchaseDate, String expiryDate,
                    int versionAtPurchase, double pricePaid, boolean active) {
        this(id, customerId, cityId, cityName, purchaseType, purchaseDate, expiryDate,
                versionAtPurchase, pricePaid, active, false, true, false);
    }

    public Purchase(int id, int customerId, int cityId, String cityName,
                    String purchaseType, String purchaseDate, String expiryDate,
                    int versionAtPurchase, double pricePaid, boolean active,
                    boolean oneTimeDownloadConsumed) {
        this(id, customerId, cityId, cityName, purchaseType, purchaseDate, expiryDate,
                versionAtPurchase, pricePaid, active, oneTimeDownloadConsumed, true, false);
    }

    public Purchase(int id, int customerId, int cityId, String cityName,
                    String purchaseType, String purchaseDate, String expiryDate,
                    int versionAtPurchase, double pricePaid, boolean active,
                    boolean oneTimeDownloadConsumed, boolean cityApproved) {
        this(id, customerId, cityId, cityName, purchaseType, purchaseDate, expiryDate,
                versionAtPurchase, pricePaid, active, oneTimeDownloadConsumed, cityApproved, false);
    }

    public Purchase(int id, int customerId, int cityId, String cityName,
                    String purchaseType, String purchaseDate, String expiryDate,
                    int versionAtPurchase, double pricePaid, boolean active,
                    boolean oneTimeDownloadConsumed, boolean cityApproved, boolean cancelled) {
        this.id = id;
        this.customerId = customerId;
        this.cityId = cityId;
        this.cityName = cityName;
        this.purchaseType = purchaseType;
        this.purchaseDate = purchaseDate;
        this.expiryDate = expiryDate;
        this.versionAtPurchase = versionAtPurchase;
        this.pricePaid = pricePaid;
        this.active = active;
        this.oneTimeDownloadConsumed = oneTimeDownloadConsumed;
        this.cityApproved = cityApproved;
        this.cancelled = cancelled;
    }

    public int getId()                  { return id; }
    public int getCustomerId()          { return customerId; }
    public int getCityId()              { return cityId; }
    public String getCityName()         { return cityName; }
    public String getPurchaseType()     { return purchaseType; }
    public String getPurchaseDate()     { return purchaseDate; }
    public String getExpiryDate()       { return expiryDate; }
    public int getVersionAtPurchase()   { return versionAtPurchase; }
    public double getPricePaid()        { return pricePaid; }
    public boolean isActive()           { return active; }
    public boolean isOneTimeDownloadConsumed() { return oneTimeDownloadConsumed; }
    public boolean isCityApproved()           { return cityApproved; }
    public boolean isCancelled()              { return cancelled; }

    public void setId(int id)                           { this.id = id; }
    public void setCustomerId(int customerId)           { this.customerId = customerId; }
    public void setCityId(int cityId)                   { this.cityId = cityId; }
    public void setCityName(String cityName)            { this.cityName = cityName; }
    public void setPurchaseType(String purchaseType)    { this.purchaseType = purchaseType; }
    public void setPurchaseDate(String purchaseDate)    { this.purchaseDate = purchaseDate; }
    public void setExpiryDate(String expiryDate)        { this.expiryDate = expiryDate; }
    public void setVersionAtPurchase(int v)             { this.versionAtPurchase = v; }
    public void setPricePaid(double pricePaid)          { this.pricePaid = pricePaid; }
    public void setActive(boolean active)               { this.active = active; }
    public void setOneTimeDownloadConsumed(boolean v)   { this.oneTimeDownloadConsumed = v; }
    public void setCityApproved(boolean cityApproved)   { this.cityApproved = cityApproved; }
    public void setCancelled(boolean cancelled)       { this.cancelled = cancelled; }

    @Override
    public String toString() {
        return cityName + " [" + purchaseType + "] " + purchaseDate;
    }
}
