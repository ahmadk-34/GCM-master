package common;

import java.io.Serial;
import java.io.Serializable;

/**
 * DTO for city data transferred between client and server.
 */
public class City implements Serializable {
    @Serial private static final long serialVersionUID = 5L;

    private final int id;
    private final String name;
    private final String description;
    private final long mapCount;
    private final long poiCount;
    private final long tourCount;
    private double oneTimePrice;
    private double subscriptionPrice;
    private int version;
    private boolean approved;
    /** When true, customers cannot see or buy this city (company manager only). */
    private final boolean hiddenFromCustomers;
    private final byte[] heroImageData;
    /** True when staff submitted a request to delete the whole city (awaiting manager approval). */
    private final boolean pendingCityDeletionRequest;

    /** Full constructor (hero image from DB, optional) */
    public City(int id, String name, String description, long mapCount, long poiCount,
                long tourCount, double oneTimePrice, double subscriptionPrice,
                int version, boolean approved, boolean hiddenFromCustomers, byte[] heroImageData,
                boolean pendingCityDeletionRequest) {
        this.id = id;
        this.name = name;
        this.description = description;
        this.mapCount = mapCount;
        this.poiCount = poiCount;
        this.tourCount = tourCount;
        this.oneTimePrice = oneTimePrice;
        this.subscriptionPrice = subscriptionPrice;
        this.version = version;
        this.approved = approved;
        this.hiddenFromCustomers = hiddenFromCustomers;
        this.heroImageData = heroImageData;
        this.pendingCityDeletionRequest = pendingCityDeletionRequest;
    }

    public City(int id, String name, String description, long mapCount, long poiCount,
                long tourCount, double oneTimePrice, double subscriptionPrice,
                int version, boolean approved) {
        this(id, name, description, mapCount, poiCount, tourCount,
                oneTimePrice, subscriptionPrice, version, approved, false, null, false);
    }

    /** Backward-compatible constructor (used by existing JPQL projections) */
    public City(int id, String name, Number mapCount, double oneTimePrice) {
        this(id, name, "", mapCount == null ? 0L : mapCount.longValue(), 0, 0,
                oneTimePrice, 0.0, 1, true, false, null, false);
    }

    /** Constructor for catalog browsing */
    public City(int id, String name, String description, Number mapCount,
                Number poiCount, Number tourCount) {
        this(id, name, description,
                mapCount == null ? 0 : mapCount.longValue(),
                poiCount == null ? 0 : poiCount.longValue(),
                tourCount == null ? 0 : tourCount.longValue(),
                0.0, 0.0, 1, true, false, null, false);
    }

    // ── getters ──
    public int getId()                  { return id; }
    public String getName()             { return name; }
    public String getDescription()      { return description; }
    public long getMapCount()           { return mapCount; }
    public long getPoiCount()           { return poiCount; }
    public long getTourCount()          { return tourCount; }
    public double getOneTimePrice()     { return oneTimePrice; }
    public double getSubscriptionPrice(){ return subscriptionPrice; }
    public int getVersion()             { return version; }
    public boolean isApproved()         { return approved; }
    public boolean isHiddenFromCustomers() { return hiddenFromCustomers; }
    public byte[] getHeroImageData()    { return heroImageData; }
    public boolean isPendingCityDeletionRequest() { return pendingCityDeletionRequest; }

    public boolean hasHeroImage() {
        return heroImageData != null && heroImageData.length > 0;
    }

    // ── setters (mutable pricing) ──
    public void setOneTimePrice(double p)      { this.oneTimePrice = p; }
    public void setSubscriptionPrice(double p) { this.subscriptionPrice = p; }
    public void setVersion(int v)              { this.version = v; }
    public void setApproved(boolean a)         { this.approved = a; }

    @Override
    public String toString() {
        return name + " (v" + version + ") | maps=" + mapCount +
                " | POIs=" + poiCount + " | tours=" + tourCount;
    }
}
