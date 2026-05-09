package common;

import java.io.Serial;
import java.io.Serializable;

/**
 * DTO for map data transferred between client and server.
 */
public class CityMap implements Serializable {
    @Serial private static final long serialVersionUID = 4L;

    private final int id;
    private final int cityId;
    private final String description;
    private byte[] imageData;
    private final Double centerLatitude;
    private final Double centerLongitude;
    private final Integer mapZoom;
    private final boolean hiddenFromCustomers;
    private final boolean pendingDeletionRequest;

    public CityMap(int id, int cityId, String description) {
        this(id, cityId, description, null, null, null, null, false, false);
    }

    public CityMap(int id, int cityId, String description,
                   Double centerLatitude, Double centerLongitude, Integer mapZoom) {
        this(id, cityId, description, null, centerLatitude, centerLongitude, mapZoom, false, false);
    }

    public CityMap(int id, int cityId, String description, byte[] imageData) {
        this(id, cityId, description, imageData, null, null, null, false, false);
    }

    public CityMap(int id, int cityId, String description, byte[] imageData,
                   Double centerLatitude, Double centerLongitude, Integer mapZoom) {
        this(id, cityId, description, imageData, centerLatitude, centerLongitude, mapZoom, false, false);
    }

    public CityMap(int id, int cityId, String description,
                   Double centerLatitude, Double centerLongitude, Integer mapZoom,
                   boolean hiddenFromCustomers, boolean pendingDeletionRequest) {
        this(id, cityId, description, null, centerLatitude, centerLongitude, mapZoom, hiddenFromCustomers, pendingDeletionRequest);
    }

    public CityMap(int id, int cityId, String description, byte[] imageData,
                   Double centerLatitude, Double centerLongitude, Integer mapZoom,
                   boolean hiddenFromCustomers, boolean pendingDeletionRequest) {
        this.id = id;
        this.cityId = cityId;
        this.description = description;
        this.imageData = imageData;
        this.centerLatitude = centerLatitude;
        this.centerLongitude = centerLongitude;
        this.mapZoom = mapZoom;
        this.hiddenFromCustomers = hiddenFromCustomers;
        this.pendingDeletionRequest = pendingDeletionRequest;
    }

    public int getId()             { return id; }
    public int getCityId()         { return cityId; }
    public String getDescription() { return description; }
    public byte[] getImageData()   { return imageData; }
    public Double getCenterLatitude()  { return centerLatitude; }
    public Double getCenterLongitude() { return centerLongitude; }
    public Integer getMapZoom()      { return mapZoom; }
    public boolean isHiddenFromCustomers() { return hiddenFromCustomers; }
    public boolean isPendingDeletionRequest() { return pendingDeletionRequest; }

    /** Suitable for opening in OpenStreetMap or similar */
    public boolean hasGeo() {
        return centerLatitude != null && centerLongitude != null
                && !centerLatitude.isNaN() && !centerLongitude.isNaN();
    }

    public String openStreetMapUrl() {
        if (!hasGeo()) return null;
        int z = (mapZoom != null) ? mapZoom : 14;
        return String.format("https://www.openstreetmap.org/#map=%d/%s/%s",
                z,
                String.format("%.6f", centerLatitude),
                String.format("%.6f", centerLongitude));
    }

    public void setImageData(byte[] data) { this.imageData = data; }

    @Override
    public String toString() { return description; }
}
