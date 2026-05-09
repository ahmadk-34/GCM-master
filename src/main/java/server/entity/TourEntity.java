package server.entity;

import jakarta.persistence.*;
import java.util.ArrayList;
import java.util.List;

/**
 * A recommended tour in a city.
 * Tours can include stops from different maps of the same city.
 */
@Entity
@Table(name = "tours")
public class TourEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "city_id", nullable = false)
    private CityEntity city;

    @Column(name = "description", columnDefinition = "TEXT")
    private String description;

    /** Optional cover thumbnail (e.g. OSM raster) for city page tour cards. */
    @Lob
    @Column(name = "cover_image", columnDefinition = "LONGBLOB")
    private byte[] coverImageData;

    @OneToMany(mappedBy = "tour", fetch = FetchType.EAGER,
               cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("stopOrder ASC")
    private List<TourStopEntity> stops = new ArrayList<>();

    public TourEntity() {}

    public Integer getId()               { return id; }
    public CityEntity getCity()          { return city; }
    public String getDescription()       { return description; }
    public byte[] getCoverImageData()    { return coverImageData; }
    public List<TourStopEntity> getStops(){ return stops; }

    public void setId(Integer id)                    { this.id = id; }
    public void setCity(CityEntity city)             { this.city = city; }
    public void setDescription(String description)   { this.description = description; }
    public void setCoverImageData(byte[] coverImageData) { this.coverImageData = coverImageData; }
    public void setStops(List<TourStopEntity> stops) { this.stops = stops; }
}
