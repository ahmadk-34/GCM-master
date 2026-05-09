package common;

import java.io.Serial;
import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;

/**
 * DTO for a recommended tour in a city.
 */
public class Tour implements Serializable {
    @Serial private static final long serialVersionUID = 2L;

    private int id;
    private int cityId;
    private String description;
    private List<TourStop> stops = new ArrayList<>();
    /** Optional raster for tour card header (seeded from city area). */
    private byte[] coverImageData;

    public Tour() {}

    public Tour(int id, int cityId, String description) {
        this.id = id;
        this.cityId = cityId;
        this.description = description;
    }

    public Tour(int id, int cityId, String description, List<TourStop> stops) {
        this(id, cityId, description);
        this.stops = stops != null ? stops : new ArrayList<>();
    }

    public Tour(int id, int cityId, String description, List<TourStop> stops, byte[] coverImageData) {
        this(id, cityId, description, stops);
        this.coverImageData = coverImageData;
    }

    public int getId()                  { return id; }
    public int getCityId()              { return cityId; }
    public String getDescription()      { return description; }
    public List<TourStop> getStops()    { return stops; }
    public byte[] getCoverImageData()   { return coverImageData; }

    public boolean hasCoverImage() {
        return coverImageData != null && coverImageData.length > 0;
    }

    public void setId(int id)                       { this.id = id; }
    public void setCityId(int cityId)               { this.cityId = cityId; }
    public void setDescription(String description)  { this.description = description; }
    public void setStops(List<TourStop> stops)      { this.stops = stops; }
    public void setCoverImageData(byte[] coverImageData) { this.coverImageData = coverImageData; }

    @Override
    public String toString() { return description + " (" + stops.size() + " stops)"; }
}
