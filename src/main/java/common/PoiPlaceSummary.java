package common;

import java.io.Serial;
import java.io.Serializable;

/** Lightweight DTO for choosing an existing POI identity to place on another map. */
public class PoiPlaceSummary implements Serializable {
    @Serial private static final long serialVersionUID = 1L;

    private int id;
    private String name;
    private String categoryName;

    public PoiPlaceSummary() {}

    public PoiPlaceSummary(int id, String name, String categoryName) {
        this.id = id;
        this.name = name;
        this.categoryName = categoryName;
    }

    public int getId()                  { return id; }
    public String getName()             { return name; }
    public String getCategoryName()    { return categoryName; }

    public void setId(int id)                       { this.id = id; }
    public void setName(String name)                { this.name = name; }
    public void setCategoryName(String categoryName) { this.categoryName = categoryName; }

    @Override
    public String toString() {
        return name + " (" + categoryName + ')';
    }
}
