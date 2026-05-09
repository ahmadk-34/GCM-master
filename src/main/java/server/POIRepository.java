package server;

import common.PoiPlaceSummary;
import common.PointOfInterest;
import jakarta.persistence.EntityManager;
import server.entity.CategoryEntity;
import server.entity.MapEntity;
import server.entity.PoiPlaceEntity;
import server.entity.PointOfInterestEntity;

import java.util.List;
import java.util.Objects;

public class POIRepository {

    public List<PointOfInterest> getByMap(int mapId) {
        try (EntityManager em = JPAUtil.createEntityManager()) {
            List<PointOfInterestEntity> entities = em.createQuery(
                    "SELECT p FROM PointOfInterestEntity p LEFT JOIN FETCH p.place pl "
                            + "JOIN FETCH p.category WHERE p.map.id = :mapId ORDER BY p.name",
                    PointOfInterestEntity.class
            ).setParameter("mapId", mapId).getResultList();
            return entities.stream().map(this::toDTO).toList();
        }
    }

    public List<PointOfInterest> getByCity(int cityId) {
        try (EntityManager em = JPAUtil.createEntityManager()) {
            List<PointOfInterestEntity> entities = em.createQuery(
                    "SELECT p FROM PointOfInterestEntity p LEFT JOIN FETCH p.place "
                            + "JOIN FETCH p.category WHERE p.map.city.id = :cityId ORDER BY p.name",
                    PointOfInterestEntity.class
            ).setParameter("cityId", cityId).getResultList();
            return entities.stream().map(this::toDTO).toList();
        }
    }

    public List<PoiPlaceSummary> getPlacesByCity(int cityId) {
        try (EntityManager em = JPAUtil.createEntityManager()) {
            List<PoiPlaceEntity> list = em.createQuery(
                    "SELECT pl FROM PoiPlaceEntity pl JOIN FETCH pl.category c WHERE pl.city.id = :cityId ORDER BY pl.name",
                    PoiPlaceEntity.class
            ).setParameter("cityId", cityId).getResultList();
            return list.stream().map(pl -> new PoiPlaceSummary(
                    pl.getId(), pl.getName(), pl.getCategory().getName()
            )).toList();
        }
    }

    public int addPoi(int mapId, String name, double x, double y,
                      int categoryId, String description, String accessibility, byte[] imageData) {
        EntityManager em = JPAUtil.createEntityManager();
        try {
            em.getTransaction().begin();
            MapEntity map = em.find(MapEntity.class, mapId);
            if (map == null) throw new IllegalArgumentException("Map not found: " + mapId);
            CategoryEntity cat = em.find(CategoryEntity.class, categoryId);
            if (cat == null) throw new IllegalArgumentException("Category not found: " + categoryId);

            PoiPlaceEntity place = new PoiPlaceEntity();
            place.setCity(map.getCity());
            place.setCategory(cat);
            place.setName(name);
            place.setDescription(description);
            place.setAccessibility(accessibility);
            place.setImageData(imageData);
            em.persist(place);

            PointOfInterestEntity poi = new PointOfInterestEntity();
            poi.setMap(map);
            poi.setPlace(place);
            poi.setName(name);
            poi.setX(x);
            poi.setY(y);
            poi.setCategory(cat);
            poi.setDescription(description);
            poi.setAccessibility(accessibility);
            poi.setImageData(imageData);
            em.persist(poi);
            em.getTransaction().commit();
            return poi.getId();
        } catch (RuntimeException e) {
            if (em.getTransaction().isActive()) em.getTransaction().rollback();
            throw e;
        } finally {
            em.close();
        }
    }

    /**
     * Place an existing {@link PoiPlaceEntity} on another map of the same city (same POI on multiple maps).
     */
    public int addPoiPlacement(int poiPlaceId, int mapId, double x, double y) {
        EntityManager em = JPAUtil.createEntityManager();
        try {
            em.getTransaction().begin();
            PoiPlaceEntity place = em.find(PoiPlaceEntity.class, poiPlaceId);
            if (place == null) throw new IllegalArgumentException("POI place not found: " + poiPlaceId);
            MapEntity map = em.find(MapEntity.class, mapId);
            if (map == null) throw new IllegalArgumentException("Map not found: " + mapId);
            if (!Objects.equals(place.getCity().getId(), map.getCity().getId())) {
                throw new IllegalArgumentException("Map must belong to the same city as the POI");
            }
            Long exists = em.createQuery(
                    "SELECT COUNT(p) FROM PointOfInterestEntity p WHERE p.place.id = :pid AND p.map.id = :mid",
                    Long.class
            ).setParameter("pid", poiPlaceId).setParameter("mid", mapId).getSingleResult();
            if (exists != null && exists > 0) {
                throw new IllegalArgumentException("This POI is already on this map");
            }

            CategoryEntity cat = place.getCategory();
            PointOfInterestEntity poi = new PointOfInterestEntity();
            poi.setMap(map);
            poi.setPlace(place);
            poi.setName(place.getName());
            poi.setX(x);
            poi.setY(y);
            poi.setCategory(cat);
            poi.setDescription(place.getDescription());
            poi.setAccessibility(place.getAccessibility());
            poi.setImageData(place.getImageData());
            em.persist(poi);
            em.getTransaction().commit();
            return poi.getId();
        } catch (RuntimeException e) {
            if (em.getTransaction().isActive()) em.getTransaction().rollback();
            throw e;
        } finally {
            em.close();
        }
    }

    public void updatePoi(int poiId, String name, double x, double y,
                          int categoryId, String description, String accessibility, byte[] imageData) {
        EntityManager em = JPAUtil.createEntityManager();
        try {
            em.getTransaction().begin();
            PointOfInterestEntity poi = em.find(PointOfInterestEntity.class, poiId);
            if (poi == null) throw new IllegalArgumentException("POI not found: " + poiId);
            CategoryEntity cat = em.find(CategoryEntity.class, categoryId);
            if (cat == null) throw new IllegalArgumentException("Category not found: " + categoryId);

            poi.setX(x);
            poi.setY(y);

            if (poi.getPlace() != null) {
                PoiPlaceEntity pl = poi.getPlace();
                pl.setName(name);
                pl.setCategory(cat);
                pl.setDescription(description);
                pl.setAccessibility(accessibility);
                if (imageData != null) pl.setImageData(imageData);
                syncDenormFromPlace(em, pl);
            } else {
                poi.setName(name);
                poi.setCategory(cat);
                poi.setDescription(description);
                poi.setAccessibility(accessibility);
                if (imageData != null) poi.setImageData(imageData);
            }
            em.getTransaction().commit();
        } catch (RuntimeException e) {
            if (em.getTransaction().isActive()) em.getTransaction().rollback();
            throw e;
        } finally {
            em.close();
        }
    }

    private void syncDenormFromPlace(EntityManager em, PoiPlaceEntity pl) {
        List<PointOfInterestEntity> siblings = em.createQuery(
                "SELECT p FROM PointOfInterestEntity p WHERE p.place.id = :pid",
                PointOfInterestEntity.class
        ).setParameter("pid", pl.getId()).getResultList();
        for (PointOfInterestEntity s : siblings) {
            s.setName(pl.getName());
            s.setCategory(pl.getCategory());
            s.setDescription(pl.getDescription());
            s.setAccessibility(pl.getAccessibility());
            s.setImageData(pl.getImageData());
        }
    }

    public void deletePoi(int poiId) {
        EntityManager em = JPAUtil.createEntityManager();
        try {
            em.getTransaction().begin();
            PointOfInterestEntity poi = em.find(PointOfInterestEntity.class, poiId);
            if (poi != null) {
                Integer placeId = poi.getPlace() != null ? poi.getPlace().getId() : null;
                em.remove(poi);
                em.flush();
                if (placeId != null) {
                    Long rem = em.createQuery(
                            "SELECT COUNT(p) FROM PointOfInterestEntity p WHERE p.place.id = :pid",
                            Long.class
                    ).setParameter("pid", placeId).getSingleResult();
                    if (rem == null || rem == 0) {
                        PoiPlaceEntity orphan = em.find(PoiPlaceEntity.class, placeId);
                        if (orphan != null) em.remove(orphan);
                    }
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

    private PointOfInterest toDTO(PointOfInterestEntity p) {
        PoiPlaceEntity pl = p.getPlace();
        if (pl != null) {
            return new PointOfInterest(
                    p.getId(), p.getMap().getId(), pl.getName(),
                    p.getX(), p.getY(),
                    pl.getCategory().getId(), pl.getCategory().getName(),
                    pl.getDescription(), pl.getAccessibility(),
                    pl.getImageData(),
                    pl.getId()
            );
        }
        return new PointOfInterest(
                p.getId(), p.getMap().getId(), p.getName(),
                p.getX(), p.getY(),
                p.getCategory().getId(), p.getCategory().getName(),
                p.getDescription(), p.getAccessibility(),
                p.getImageData(),
                null
        );
    }
}
