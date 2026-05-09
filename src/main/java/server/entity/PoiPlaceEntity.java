package server.entity;

import jakarta.persistence.*;

/**
 * Shared POI identity for the same logical place shown on multiple maps in a city.
 */
@Entity
@Table(name = "poi_places")
public class PoiPlaceEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "city_id", nullable = false)
    private CityEntity city;

    @ManyToOne(fetch = FetchType.EAGER, optional = false)
    @JoinColumn(name = "category_id", nullable = false)
    private CategoryEntity category;

    @Column(nullable = false)
    private String name;

    @Column(columnDefinition = "TEXT")
    private String description;

    @Column(columnDefinition = "TEXT")
    private String accessibility;

    @Lob
    @Column(name = "image_data", columnDefinition = "LONGBLOB")
    private byte[] imageData;

    public PoiPlaceEntity() {}

    public Integer getId()               { return id; }
    public CityEntity getCity()          { return city; }
    public CategoryEntity getCategory() { return category; }
    public String getName()              { return name; }
    public String getDescription()      { return description; }
    public String getAccessibility()     { return accessibility; }
    public byte[] getImageData()        { return imageData; }

    public void setId(Integer id)                       { this.id = id; }
    public void setCity(CityEntity city)              { this.city = city; }
    public void setCategory(CategoryEntity category)  { this.category = category; }
    public void setName(String name)                  { this.name = name; }
    public void setDescription(String description)  { this.description = description; }
    public void setAccessibility(String accessibility) { this.accessibility = accessibility; }
    public void setImageData(byte[] imageData)        { this.imageData = imageData; }
}
