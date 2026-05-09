package server.entity;

import jakarta.persistence.*;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "maps")
public class MapEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "city_id", nullable = false)
    private CityEntity city;

    @Column(nullable = false, length = 500)
    private String description;

    @Lob
    @Column(name = "image_data", columnDefinition = "LONGBLOB")
    private byte[] imageData;

    /** WGS84 — optional; used for OSM links and fetching real map tiles */
    @Column(name = "center_lat")
    private Double centerLatitude;

    @Column(name = "center_lon")
    private Double centerLongitude;

    /** Typical range 10–16 */
    @Column(name = "map_zoom")
    private Integer mapZoom;

    /** Company manager: hide this map from customers who purchased the city (staff still see it). */
    @Column(name = "hidden_from_customers", nullable = false)
    private Boolean hiddenFromCustomers = false;

    @OneToMany(mappedBy = "map", fetch = FetchType.LAZY, cascade = CascadeType.ALL)
    private List<PointOfInterestEntity> pointsOfInterest = new ArrayList<>();

    public MapEntity() {}

    // ── getters ──
    public Integer getId()                                 { return id; }
    public CityEntity getCity()                            { return city; }
    public String getDescription()                         { return description; }
    public byte[] getImageData()                           { return imageData; }
    public Double getCenterLatitude()                     { return centerLatitude; }
    public Double getCenterLongitude()                    { return centerLongitude; }
    public Integer getMapZoom()                           { return mapZoom; }
    public Boolean getHiddenFromCustomers()               { return hiddenFromCustomers; }
    public List<PointOfInterestEntity> getPointsOfInterest() { return pointsOfInterest; }

    // ── setters ──
    public void setId(Integer id)                { this.id = id; }
    public void setCity(CityEntity city)         { this.city = city; }
    public void setDescription(String desc)      { this.description = desc; }
    public void setImageData(byte[] imageData)   { this.imageData = imageData; }
    public void setCenterLatitude(Double v)      { this.centerLatitude = v; }
    public void setCenterLongitude(Double v)     { this.centerLongitude = v; }
    public void setMapZoom(Integer v)             { this.mapZoom = v; }
    public void setHiddenFromCustomers(Boolean v) { this.hiddenFromCustomers = v; }
}
