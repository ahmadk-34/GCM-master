package server.entity;

import jakarta.persistence.*;

/**
 * One stop in a tour (ordered, with recommended visit duration).
 */
@Entity
@Table(name = "tour_stops")
public class TourStopEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "tour_id", nullable = false)
    private TourEntity tour;

    @ManyToOne(fetch = FetchType.EAGER, optional = false)
    @JoinColumn(name = "poi_id", nullable = false)
    private PointOfInterestEntity poi;

    @Column(name = "stop_order", nullable = false)
    private Integer stopOrder;

    @Column(name = "duration_minutes", nullable = false)
    private Integer durationMinutes;

    public TourStopEntity() {}

    public Integer getId()                       { return id; }
    public TourEntity getTour()                  { return tour; }
    public PointOfInterestEntity getPoi()        { return poi; }
    public Integer getStopOrder()                { return stopOrder; }
    public Integer getDurationMinutes()          { return durationMinutes; }

    public void setId(Integer id)                           { this.id = id; }
    public void setTour(TourEntity tour)                    { this.tour = tour; }
    public void setPoi(PointOfInterestEntity poi)           { this.poi = poi; }
    public void setStopOrder(Integer stopOrder)             { this.stopOrder = stopOrder; }
    public void setDurationMinutes(Integer durationMinutes) { this.durationMinutes = durationMinutes; }
}
