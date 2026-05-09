package common;

import java.io.Serial;
import java.io.Serializable;

public class PointOfInterest implements Serializable {
    @Serial private static final long serialVersionUID = 2L;

    private int id;
    private int mapId;
    private String name;
    private double x;
    private double y;
    private int categoryId;
    private String categoryName;
    private String description;
    private String accessibility;
    private byte[] imageData;
    /** Non-null when this row shares content with {@link PoiPlaceSummary} / other maps */
    private Integer poiPlaceId;

    public PointOfInterest() {}

    public PointOfInterest(int id, int mapId, String name, double x, double y,
                           int categoryId, String categoryName,
                           String description, String accessibility) {
        this(id, mapId, name, x, y, categoryId, categoryName, description, accessibility, null);
    }

    public PointOfInterest(int id, int mapId, String name, double x, double y,
                           int categoryId, String categoryName,
                           String description, String accessibility, byte[] imageData) {
        this(id, mapId, name, x, y, categoryId, categoryName, description, accessibility, imageData, null);
    }

    public PointOfInterest(int id, int mapId, String name, double x, double y,
                           int categoryId, String categoryName,
                           String description, String accessibility, byte[] imageData,
                           Integer poiPlaceId) {
        this.id = id;
        this.mapId = mapId;
        this.name = name;
        this.x = x;
        this.y = y;
        this.categoryId = categoryId;
        this.categoryName = categoryName;
        this.description = description;
        this.accessibility = accessibility;
        this.imageData = imageData;
        this.poiPlaceId = poiPlaceId;
    }

    public int getId()                { return id; }
    public int getMapId()             { return mapId; }
    public String getName()           { return name; }
    public double getX()              { return x; }
    public double getY()              { return y; }
    public int getCategoryId()        { return categoryId; }
    public String getCategoryName()   { return categoryName; }
    public String getDescription()    { return description; }
    public String getAccessibility()  { return accessibility; }
    public byte[] getImageData()      { return imageData; }
    public Integer getPoiPlaceId()    { return poiPlaceId; }
    public boolean hasImage()         { return imageData != null && imageData.length > 0; }

    public void setId(int id)                       { this.id = id; }
    public void setMapId(int mapId)                 { this.mapId = mapId; }
    public void setName(String name)                { this.name = name; }
    public void setX(double x)                      { this.x = x; }
    public void setY(double y)                      { this.y = y; }
    public void setCategoryId(int categoryId)       { this.categoryId = categoryId; }
    public void setCategoryName(String categoryName){ this.categoryName = categoryName; }
    public void setDescription(String description)  { this.description = description; }
    public void setAccessibility(String accessibility) { this.accessibility = accessibility; }
    public void setImageData(byte[] imageData)      { this.imageData = imageData; }
    public void setPoiPlaceId(Integer poiPlaceId) { this.poiPlaceId = poiPlaceId; }

    @Override
    public String toString() { return name + " (" + categoryName + ")"; }
}
