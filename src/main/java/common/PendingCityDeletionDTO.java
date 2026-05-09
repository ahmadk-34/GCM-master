package common;

import java.io.Serial;
import java.io.Serializable;

/** Pending approval to remove an entire city and its content. */
public class PendingCityDeletionDTO implements Serializable {
    @Serial private static final long serialVersionUID = 1L;

    private int id;
    private int cityId;
    private String cityName;
    private String requestedByName;
    private String createdAt;

    public PendingCityDeletionDTO() {}

    public PendingCityDeletionDTO(int id, int cityId, String cityName,
                                  String requestedByName, String createdAt) {
        this.id = id;
        this.cityId = cityId;
        this.cityName = cityName;
        this.requestedByName = requestedByName;
        this.createdAt = createdAt;
    }

    public int getId() { return id; }
    public int getCityId() { return cityId; }
    public String getCityName() { return cityName; }
    public String getRequestedByName() { return requestedByName; }
    public String getCreatedAt() { return createdAt; }
}
