package server.entity;

import jakarta.persistence.*;

/**
 * A point of interest located on a specific map.
 * A POI can appear on multiple maps of the same city via the many-to-one relation.
 */
@Entity
@Table(name = "points_of_interest")
public class PointOfInterestEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "map_id", nullable = false)
    private MapEntity map;

    /** When set, name/description/image come from this shared place (multi-map POI). */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "poi_place_id")
    private PoiPlaceEntity place;

    @Column(nullable = false)
    private String name;

    @Column(nullable = false)
    private Double x;   // x-coordinate on map

    @Column(nullable = false)
    private Double y;   // y-coordinate on map

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "category_id", nullable = false)
    private CategoryEntity category;

    @Column(columnDefinition = "TEXT")
    private String description;

    @Column(columnDefinition = "TEXT")
    private String accessibility;

    @Lob
    @Column(name = "image_data", columnDefinition = "LONGBLOB")
    private byte[] imageData;

    public PointOfInterestEntity() {}

    // ── getters ──
    public Integer getId()              { return id; }
    public MapEntity getMap()           { return map; }
    public PoiPlaceEntity getPlace()    { return place; }
    public String getName()             { return name; }
    public Double getX()                { return x; }
    public Double getY()                { return y; }
    public CategoryEntity getCategory() { return category; }
    public String getDescription()      { return description; }
    public String getAccessibility()    { return accessibility; }
    public byte[] getImageData()        { return imageData; }

    // ── setters ──
    public void setId(Integer id)                     { this.id = id; }
    public void setMap(MapEntity map)                 { this.map = map; }
    public void setPlace(PoiPlaceEntity place)        { this.place = place; }
    public void setName(String name)                  { this.name = name; }
    public void setX(Double x)                        { this.x = x; }
    public void setY(Double y)                        { this.y = y; }
    public void setCategory(CategoryEntity category)  { this.category = category; }
    public void setDescription(String description)    { this.description = description; }
    public void setAccessibility(String accessibility){ this.accessibility = accessibility; }
    public void setImageData(byte[] imageData)        { this.imageData = imageData; }
}
