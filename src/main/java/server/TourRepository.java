package server;

import common.Tour;
import common.TourStop;
import jakarta.persistence.EntityManager;
import server.entity.*;

import java.util.ArrayList;
import java.util.List;

public class TourRepository {

    public List<Tour> getToursByCity(int cityId) {
        try (EntityManager em = JPAUtil.createEntityManager()) {
            List<TourEntity> tours = em.createQuery(
                    "SELECT t FROM TourEntity t WHERE t.city.id = :cityId ORDER BY t.id",
                    TourEntity.class
            ).setParameter("cityId", cityId).getResultList();

            return tours.stream().map(this::toDTO).toList();
        }
    }

    public int addTour(int cityId, String description, List<TourStop> stops) {
        EntityManager em = JPAUtil.createEntityManager();
        try {
            em.getTransaction().begin();
            CityEntity city = em.find(CityEntity.class, cityId);
            if (city == null) throw new IllegalArgumentException("City not found: " + cityId);

            TourEntity tour = new TourEntity();
            tour.setCity(city);
            tour.setDescription(description);
            em.persist(tour);

            if (stops != null) {
                for (TourStop s : stops) {
                    TourStopEntity stop = new TourStopEntity();
                    stop.setTour(tour);
                    PointOfInterestEntity poi = em.find(PointOfInterestEntity.class, s.getPoiId());
                    if (poi == null) throw new IllegalArgumentException("POI not found: " + s.getPoiId());
                    if (poi.getMap().getCity().getId() != cityId) {
                        throw new IllegalArgumentException(
                                "Tour stops must be places on maps of this city (POI " + s.getPoiId() + ")");
                    }
                    stop.setPoi(poi);
                    stop.setStopOrder(s.getStopOrder());
                    stop.setDurationMinutes(s.getDurationMinutes());
                    em.persist(stop);
                }
            }

            em.getTransaction().commit();
            return tour.getId();
        } catch (RuntimeException e) {
            if (em.getTransaction().isActive()) em.getTransaction().rollback();
            throw e;
        } finally {
            em.close();
        }
    }

    public void updateTour(int tourId, String description, List<TourStop> stops) {
        EntityManager em = JPAUtil.createEntityManager();
        try {
            em.getTransaction().begin();
            TourEntity tour = em.find(TourEntity.class, tourId);
            if (tour == null) throw new IllegalArgumentException("Tour not found: " + tourId);
            int cityId = tour.getCity().getId();

            tour.setDescription(description);

            // Remove existing stops
            tour.getStops().clear();
            em.flush();

            // Add new stops
            if (stops != null) {
                for (TourStop s : stops) {
                    TourStopEntity stop = new TourStopEntity();
                    stop.setTour(tour);
                    PointOfInterestEntity poi = em.find(PointOfInterestEntity.class, s.getPoiId());
                    if (poi == null) throw new IllegalArgumentException("POI not found: " + s.getPoiId());
                    if (poi.getMap().getCity().getId() != cityId) {
                        throw new IllegalArgumentException(
                                "Tour stops must be places on maps of this city (POI " + s.getPoiId() + ")");
                    }
                    stop.setPoi(poi);
                    stop.setStopOrder(s.getStopOrder());
                    stop.setDurationMinutes(s.getDurationMinutes());
                    tour.getStops().add(stop);
                }
            }

            em.getTransaction().commit();
        } catch (RuntimeException e) {
            if (em.getTransaction().isActive()) em.getTransaction().rollback();
            throw e;
        } finally {
            em.close();
        }
    }

    public void deleteTour(int tourId) {
        EntityManager em = JPAUtil.createEntityManager();
        try {
            em.getTransaction().begin();
            TourEntity tour = em.find(TourEntity.class, tourId);
            if (tour != null) em.remove(tour);
            em.getTransaction().commit();
        } catch (RuntimeException e) {
            if (em.getTransaction().isActive()) em.getTransaction().rollback();
            throw e;
        } finally {
            em.close();
        }
    }

    private Tour toDTO(TourEntity t) {
        List<TourStop> stops = new ArrayList<>();
        for (TourStopEntity s : t.getStops()) {
            stops.add(new TourStop(
                    s.getId(), t.getId(), s.getPoi().getId(),
                    s.getPoi().getName(), s.getStopOrder(), s.getDurationMinutes()
            ));
        }
        return new Tour(t.getId(), t.getCity().getId(), t.getDescription(), stops, t.getCoverImageData());
    }
}
