package common;

import java.io.Serial;
import java.io.Serializable;

/**
 * DTO for one stop in a tour (ordered, with duration).
 */
public class TourStop implements Serializable {
    @Serial private static final long serialVersionUID = 1L;

    private int id;
    private int tourId;
    private int poiId;
    private String poiName;      // denormalized for display
    private int stopOrder;
    private int durationMinutes; // recommended visit duration

    public TourStop() {}

    public TourStop(int id, int tourId, int poiId, String poiName,
                    int stopOrder, int durationMinutes) {
        this.id = id;
        this.tourId = tourId;
        this.poiId = poiId;
        this.poiName = poiName;
        this.stopOrder = stopOrder;
        this.durationMinutes = durationMinutes;
    }

    public int getId()              { return id; }
    public int getTourId()          { return tourId; }
    public int getPoiId()           { return poiId; }
    public String getPoiName()      { return poiName; }
    public int getStopOrder()       { return stopOrder; }
    public int getDurationMinutes() { return durationMinutes; }

    public void setId(int id)                          { this.id = id; }
    public void setTourId(int tourId)                  { this.tourId = tourId; }
    public void setPoiId(int poiId)                    { this.poiId = poiId; }
    public void setPoiName(String poiName)             { this.poiName = poiName; }
    public void setStopOrder(int stopOrder)            { this.stopOrder = stopOrder; }
    public void setDurationMinutes(int d)              { this.durationMinutes = d; }

    @Override
    public String toString() { return stopOrder + ". " + poiName + " (" + durationMinutes + " min)"; }
}
