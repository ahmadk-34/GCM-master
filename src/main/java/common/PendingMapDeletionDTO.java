package common;

import java.io.Serial;
import java.io.Serializable;

/** Pending approval to remove a map sheet from a city. */
public class PendingMapDeletionDTO implements Serializable {
    @Serial private static final long serialVersionUID = 1L;

    private int id;
    private int mapId;
    private int cityId;
    private String cityName;
    private String mapDescription;
    private String requestedByName;
    private String createdAt;

    public PendingMapDeletionDTO() {}

    public PendingMapDeletionDTO(int id, int mapId, int cityId, String cityName,
                                   String mapDescription, String requestedByName, String createdAt) {
        this.id = id;
        this.mapId = mapId;
        this.cityId = cityId;
        this.cityName = cityName;
        this.mapDescription = mapDescription;
        this.requestedByName = requestedByName;
        this.createdAt = createdAt;
    }

    public int getId() { return id; }
    public int getMapId() { return mapId; }
    public int getCityId() { return cityId; }
    public String getCityName() { return cityName; }
    public String getMapDescription() { return mapDescription; }
    public String getRequestedByName() { return requestedByName; }
    public String getCreatedAt() { return createdAt; }
}
