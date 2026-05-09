package server;

import common.City;
import common.CityMap;
import jakarta.persistence.EntityManager;
import jakarta.persistence.TypedQuery;
import server.entity.CityEntity;
import server.entity.MapEntity;
import common.PendingCityDeletionDTO;
import common.PendingMapDeletionDTO;
import server.entity.PendingCityDeletionEntity;
import server.entity.PendingMapDeletionEntity;
import server.entity.UserEntity;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * JPA persistence for cities, maps, and related DTO assembly: listing cities, loading by id, creating/updating cities,
 * map CRUD, pending deletion flags, and customer visibility toggles. Returns {@link City} / {@link CityMap} DTOs for the wire.
 */
public class CityRepository {

    public List<City> getAllCities() {
        try (EntityManager em = JPAUtil.createEntityManager()) {
            // Build full City DTOs with counts
            @SuppressWarnings("unchecked")
            List<Object[]> rows = em.createQuery(
                    "SELECT c.id, c.name, c.description, " +
                            "(SELECT COUNT(m) FROM MapEntity m WHERE m.city = c), " +
                            "(SELECT COUNT(p) FROM PointOfInterestEntity p WHERE p.map.city = c), " +
                            "(SELECT COUNT(t) FROM TourEntity t WHERE t.city = c), " +
                            "c.oneTimePrice, c.subscriptionPrice, c.version, c.isApproved, c.heroImageData, " +
                            "c.hiddenFromCustomers " +
                            "FROM CityEntity c ORDER BY c.name"
            ).getResultList();

            Set<Integer> pendingCityDel = pendingCityDeletionIds(em);
            // SELECT order: ... version, isApproved, heroImageData, hiddenFromCustomers
            return rows.stream().map(r -> new City(
                    (int) r[0], (String) r[1], (String) r[2],
                    ((Number) r[3]).longValue(), ((Number) r[4]).longValue(), ((Number) r[5]).longValue(),
                    ((Number) r[6]).doubleValue(), ((Number) r[7]).doubleValue(),
                    (int) r[8], Boolean.TRUE.equals(r[9]), Boolean.TRUE.equals(r[11]), (byte[]) r[10],
                    pendingCityDel.contains((int) r[0])
            )).toList();
        }
    }

    /**
     * Public catalog for customers: only cities that have been approved (published).
     * Optional company-manager flag hides a whole city. Map sheets respect per-map hide when counting.
     */
    public List<City> getCatalog() {
        try (EntityManager em = JPAUtil.createEntityManager()) {
            List<CityEntity> entities = em.createQuery(
                    "SELECT c FROM CityEntity c WHERE c.isApproved = true "
                            + "AND (c.hiddenFromCustomers = false OR c.hiddenFromCustomers IS NULL) "
                            + "ORDER BY c.name",
                    CityEntity.class
            ).getResultList();
            Set<Integer> pendingCityDel = pendingCityDeletionIds(em);
            List<City> out = new ArrayList<>(entities.size());
            for (CityEntity c : entities) {
                int id = c.getId();
                if (pendingCityDel.contains(id)) {
                    continue;
                }
                long mapCount = countMapsVisibleToCustomers(em, id);
                long poiCount = countPoisOnCustomerVisibleMaps(em, id);
                long tourCount = countToursForCity(em, id);
                out.add(new City(
                        id,
                        c.getName(),
                        c.getDescription(),
                        mapCount,
                        poiCount,
                        tourCount,
                        c.getOneTimePrice(),
                        c.getSubscriptionPrice(),
                        c.getVersion(),
                        Boolean.TRUE.equals(c.getIsApproved()),
                        Boolean.TRUE.equals(c.getHiddenFromCustomers()),
                        c.getHeroImageData(),
                        false));
            }
            return out;
        }
    }

    private Set<Integer> pendingCityDeletionIds(EntityManager em) {
        List<Integer> ids = em.createQuery(
                        "SELECT DISTINCT p.city.id FROM PendingCityDeletionEntity p WHERE p.status = 'PENDING'",
                        Integer.class)
                .getResultList();
        return new HashSet<>(ids);
    }

    private static long longOrZero(Long n) {
        return n == null ? 0L : n;
    }

    private long countMapsVisibleToCustomers(EntityManager em, int cityId) {
        Long n = em.createQuery(
                        "SELECT COUNT(m) FROM MapEntity m WHERE m.city.id = :cid "
                                + "AND (m.hiddenFromCustomers = false OR m.hiddenFromCustomers IS NULL)",
                        Long.class)
                .setParameter("cid", cityId)
                .getSingleResult();
        return longOrZero(n);
    }

    private long countPoisOnCustomerVisibleMaps(EntityManager em, int cityId) {
        Long n = em.createQuery(
                        "SELECT COUNT(p) FROM PointOfInterestEntity p WHERE p.map.city.id = :cid "
                                + "AND (p.map.hiddenFromCustomers = false OR p.map.hiddenFromCustomers IS NULL)",
                        Long.class)
                .setParameter("cid", cityId)
                .getSingleResult();
        return longOrZero(n);
    }

    private long countToursForCity(EntityManager em, int cityId) {
        Long n = em.createQuery(
                        "SELECT COUNT(t) FROM TourEntity t WHERE t.city.id = :cid",
                        Long.class)
                .setParameter("cid", cityId)
                .getSingleResult();
        return longOrZero(n);
    }

    public List<CityMap> getMapsByCity(int cityId) {
        try (EntityManager em = JPAUtil.createEntityManager()) {
            List<MapEntity> list = em.createQuery(
                            "SELECT m FROM MapEntity m WHERE m.city.id = :cityId ORDER BY m.id",
                            MapEntity.class)
                    .setParameter("cityId", cityId)
                    .getResultList();
            Set<Integer> pending = pendingDeletionMapIds(em, list.stream().map(MapEntity::getId).toList());
            // Do not put image BLOBs in the list payload — cities with several large maps would make this
            // response huge (slow TCP, heap pressure, failures after ADD_MAP refresh). Thumbnails use
            // UIImages fallback in CityView; full raster is loaded via VIEW_MAP / MapEditor / MapViewer.
            return list.stream()
                    .map(m -> new CityMap(m.getId(), m.getCity().getId(), m.getDescription(), null,
                            m.getCenterLatitude(), m.getCenterLongitude(), m.getMapZoom(),
                            Boolean.TRUE.equals(m.getHiddenFromCustomers()),
                            pending.contains(m.getId())))
                    .toList();
        }
    }

    private Set<Integer> pendingDeletionMapIds(EntityManager em, List<Integer> mapIds) {
        Set<Integer> pending = new HashSet<>();
        if (mapIds == null || mapIds.isEmpty()) return pending;
        List<Integer> found = em.createQuery(
                        "SELECT p.map.id FROM PendingMapDeletionEntity p WHERE p.map.id IN :ids AND p.status = 'PENDING'",
                        Integer.class)
                .setParameter("ids", mapIds)
                .getResultList();
        pending.addAll(found);
        return pending;
    }

    public CityMap getMapWithImage(int mapId) {
        try (EntityManager em = JPAUtil.createEntityManager()) {
            MapEntity m = em.find(MapEntity.class, mapId);
            if (m == null) return null;
            boolean pend = !em.createQuery(
                            "SELECT COUNT(p) FROM PendingMapDeletionEntity p WHERE p.map.id = :mid AND p.status = 'PENDING'",
                            Long.class)
                    .setParameter("mid", mapId)
                    .getSingleResult().equals(0L);
            return new CityMap(m.getId(), m.getCity().getId(), m.getDescription(), m.getImageData(),
                    m.getCenterLatitude(), m.getCenterLongitude(), m.getMapZoom(),
                    Boolean.TRUE.equals(m.getHiddenFromCustomers()), pend);
        }
    }

    /** Resolve city id for access checks (no image load). */
    public Integer getCityIdForMap(int mapId) {
        try (EntityManager em = JPAUtil.createEntityManager()) {
            MapEntity m = em.find(MapEntity.class, mapId);
            return m == null ? null : m.getCity().getId();
        }
    }

    /** Exact name match (case-sensitive), for idempotent server seeding. */
    public Integer findIdByName(String name) {
        if (name == null || name.isBlank()) return null;
        try (EntityManager em = JPAUtil.createEntityManager()) {
            return em.createQuery(
                            "SELECT c.id FROM CityEntity c WHERE c.name = :n", Integer.class)
                    .setParameter("n", name.trim())
                    .setMaxResults(1)
                    .getResultStream().findFirst().orElse(null);
        }
    }

    public CityEntity findCityEntity(int cityId) {
        try (EntityManager em = JPAUtil.createEntityManager()) {
            return em.find(CityEntity.class, cityId);
        }
    }

    /** Single city with the same projection as {@link #getAllCities()} (for navigation after create). */
    public City getCityById(int cityId) {
        try (EntityManager em = JPAUtil.createEntityManager()) {
            @SuppressWarnings("unchecked")
            List<Object[]> rows = em.createQuery(
                    "SELECT c.id, c.name, c.description, " +
                            "(SELECT COUNT(m) FROM MapEntity m WHERE m.city = c), " +
                            "(SELECT COUNT(p) FROM PointOfInterestEntity p WHERE p.map.city = c), " +
                            "(SELECT COUNT(t) FROM TourEntity t WHERE t.city = c), " +
                            "c.oneTimePrice, c.subscriptionPrice, c.version, c.isApproved, c.heroImageData, " +
                            "c.hiddenFromCustomers " +
                            "FROM CityEntity c WHERE c.id = :id"
            ).setParameter("id", cityId).setMaxResults(1).getResultList();
            if (rows.isEmpty()) return null;
            Object[] r = rows.get(0);
            Set<Integer> pendingCityDel = pendingCityDeletionIds(em);
            int cid = (int) r[0];
            // SELECT order: ... version, isApproved, heroImageData, hiddenFromCustomers
            return new City(
                    cid, (String) r[1], (String) r[2],
                    ((Number) r[3]).longValue(), ((Number) r[4]).longValue(), ((Number) r[5]).longValue(),
                    ((Number) r[6]).doubleValue(), ((Number) r[7]).doubleValue(),
                    (int) r[8], Boolean.TRUE.equals(r[9]), Boolean.TRUE.equals(r[11]), (byte[]) r[10],
                    pendingCityDel.contains(cid)
            );
        }
    }

    /**
     * Creates a draft city (not in public catalog until version approval).
     * List prices are set from the form so editors see them immediately; use {@link #setPendingPrices} later to
     * request company-manager approval for price changes.
     */
    public int createCity(String name, String description, double oneTimePrice, double subscriptionPrice,
                          byte[] heroImageData) {
        return createCity(name, description, oneTimePrice, subscriptionPrice, heroImageData,
                null, null, null, null, null);
    }

    /**
     * Creates a draft city and optionally the first map in one transaction (lecturer checklist §3.1).
     */
    public int createCity(String name, String description, double oneTimePrice, double subscriptionPrice,
                          byte[] heroImageData,
                          String firstMapDescription, byte[] firstMapImageData,
                          Double firstMapCenterLat, Double firstMapCenterLon, Integer firstMapZoom) {
        EntityManager em = JPAUtil.createEntityManager();
        try {
            em.getTransaction().begin();
            CityEntity city = new CityEntity();
            city.setName(name);
            city.setDescription(description);
            city.setOneTimePrice(Math.max(0, oneTimePrice));
            city.setSubscriptionPrice(Math.max(0, subscriptionPrice));
            city.setVersion(1);
            city.setIsApproved(false);
            city.setPriceApproved(true);
            city.setPendingOneTimePrice(null);
            city.setPendingSubscriptionPrice(null);
            if (heroImageData != null && heroImageData.length > 0) {
                city.setHeroImageData(heroImageData);
            }
            em.persist(city);
            em.flush();

            if (firstMapDescription != null && !firstMapDescription.isBlank()
                    && firstMapImageData != null && firstMapImageData.length > 0) {
                String mapDesc = firstMapDescription.trim();
                if (mapDesc.length() > 500) {
                    mapDesc = mapDesc.substring(0, 500);
                }
                MapEntity map = new MapEntity();
                map.setCity(city);
                map.setDescription(mapDesc);
                map.setImageData(firstMapImageData);
                map.setCenterLatitude(firstMapCenterLat);
                map.setCenterLongitude(firstMapCenterLon);
                map.setMapZoom(firstMapZoom);
                map.setHiddenFromCustomers(false);
                em.persist(map);
            }

            em.getTransaction().commit();
            return city.getId();
        } catch (RuntimeException e) {
            if (em.getTransaction().isActive()) em.getTransaction().rollback();
            throw e;
        } finally {
            em.close();
        }
    }

    public void updateCity(int cityId, String name, String description) {
        EntityManager em = JPAUtil.createEntityManager();
        try {
            em.getTransaction().begin();
            CityEntity city = em.find(CityEntity.class, cityId);
            if (city == null) throw new IllegalArgumentException("City not found: " + cityId);
            if (name != null) city.setName(name);
            if (description != null) city.setDescription(description);
            em.getTransaction().commit();
        } catch (RuntimeException e) {
            if (em.getTransaction().isActive()) em.getTransaction().rollback();
            throw e;
        } finally {
            em.close();
        }
    }

    public void updateCityOneTimePrice(int cityId, double newPrice) {
        EntityManager em = JPAUtil.createEntityManager();
        try {
            em.getTransaction().begin();
            CityEntity city = em.find(CityEntity.class, cityId);
            if (city == null) throw new IllegalArgumentException("City not found: " + cityId);
            city.setOneTimePrice(newPrice);
            em.getTransaction().commit();
        } catch (RuntimeException e) {
            if (em.getTransaction().isActive()) em.getTransaction().rollback();
            throw e;
        } finally {
            em.close();
        }
    }

    public int addMap(int cityId, String description, byte[] imageData) {
        return addMap(cityId, description, imageData, null, null, null);
    }

    public int addMap(int cityId, String description, byte[] imageData,
                      Double centerLatitude, Double centerLongitude, Integer mapZoom) {
        EntityManager em = JPAUtil.createEntityManager();
        try {
            em.getTransaction().begin();
            CityEntity city = em.find(CityEntity.class, cityId);
            if (city == null) throw new IllegalArgumentException("City not found: " + cityId);
            MapEntity map = new MapEntity();
            map.setCity(city);
            map.setDescription(description);
            map.setImageData(imageData);
            map.setCenterLatitude(centerLatitude);
            map.setCenterLongitude(centerLongitude);
            map.setMapZoom(mapZoom);
            em.persist(map);
            em.getTransaction().commit();
            return map.getId();
        } catch (RuntimeException e) {
            if (em.getTransaction().isActive()) em.getTransaction().rollback();
            throw e;
        } finally {
            em.close();
        }
    }

    public void updateMap(int mapId, String description, byte[] imageData) {
        EntityManager em = JPAUtil.createEntityManager();
        try {
            em.getTransaction().begin();
            MapEntity map = em.find(MapEntity.class, mapId);
            if (map == null) throw new IllegalArgumentException("Map not found: " + mapId);
            if (description != null) map.setDescription(description);
            if (imageData != null) map.setImageData(imageData);
            em.getTransaction().commit();
        } catch (RuntimeException e) {
            if (em.getTransaction().isActive()) em.getTransaction().rollback();
            throw e;
        } finally {
            em.close();
        }
    }

    /** Set pending prices (content manager) — need company manager approval */
    public void setPendingPrices(int cityId, double oneTimePrice, double subscriptionPrice) {
        EntityManager em = JPAUtil.createEntityManager();
        try {
            em.getTransaction().begin();
            CityEntity city = em.find(CityEntity.class, cityId);
            if (city == null) throw new IllegalArgumentException("City not found: " + cityId);
            city.setPendingOneTimePrice(oneTimePrice);
            city.setPendingSubscriptionPrice(subscriptionPrice);
            city.setPriceApproved(false);
            em.getTransaction().commit();
        } catch (RuntimeException e) {
            if (em.getTransaction().isActive()) em.getTransaction().rollback();
            throw e;
        } finally {
            em.close();
        }
    }

    /** Company manager approves pending prices */
    public void approvePrice(int cityId) {
        EntityManager em = JPAUtil.createEntityManager();
        try {
            em.getTransaction().begin();
            CityEntity city = em.find(CityEntity.class, cityId);
            if (city == null) throw new IllegalArgumentException("City not found: " + cityId);
            if (city.getPendingOneTimePrice() != null)
                city.setOneTimePrice(city.getPendingOneTimePrice());
            if (city.getPendingSubscriptionPrice() != null)
                city.setSubscriptionPrice(city.getPendingSubscriptionPrice());
            city.setPendingOneTimePrice(null);
            city.setPendingSubscriptionPrice(null);
            city.setPriceApproved(true);
            em.getTransaction().commit();
        } catch (RuntimeException e) {
            if (em.getTransaction().isActive()) em.getTransaction().rollback();
            throw e;
        } finally {
            em.close();
        }
    }

    /** Company manager rejects pending price change: live prices unchanged, pending cleared. */
    public void rejectPendingPrice(int cityId) {
        EntityManager em = JPAUtil.createEntityManager();
        try {
            em.getTransaction().begin();
            CityEntity city = em.find(CityEntity.class, cityId);
            if (city == null) throw new IllegalArgumentException("City not found: " + cityId);
            city.setPendingOneTimePrice(null);
            city.setPendingSubscriptionPrice(null);
            city.setPriceApproved(true);
            em.getTransaction().commit();
        } catch (RuntimeException e) {
            if (em.getTransaction().isActive()) em.getTransaction().rollback();
            throw e;
        } finally {
            em.close();
        }
    }

    /** Cities with pending price approval */
    public List<City> getCitiesWithPendingPrices() {
        try (EntityManager em = JPAUtil.createEntityManager()) {
            @SuppressWarnings("unchecked")
            List<Object[]> rows = em.createQuery(
                    "SELECT c.id, c.name, c.description, " +
                            "0L, 0L, 0L, " +
                            "COALESCE(c.pendingOneTimePrice, c.oneTimePrice), " +
                            "COALESCE(c.pendingSubscriptionPrice, c.subscriptionPrice), " +
                            "c.version, c.isApproved " +
                            "FROM CityEntity c WHERE c.priceApproved = false " +
                            "AND (c.pendingOneTimePrice IS NOT NULL OR c.pendingSubscriptionPrice IS NOT NULL) " +
                            "ORDER BY c.name"
            ).getResultList();

            return rows.stream().map(r -> new City(
                    (int) r[0], (String) r[1], (String) r[2],
                    ((Number) r[3]).longValue(), ((Number) r[4]).longValue(), ((Number) r[5]).longValue(),
                    ((Number) r[6]).doubleValue(), ((Number) r[7]).doubleValue(),
                    (int) r[8], (boolean) r[9]
            )).toList();
        }
    }

    public void setCityHiddenFromCustomers(int cityId, boolean hidden) {
        EntityManager em = JPAUtil.createEntityManager();
        try {
            em.getTransaction().begin();
            CityEntity c = em.find(CityEntity.class, cityId);
            if (c == null) throw new IllegalArgumentException("City not found: " + cityId);
            c.setHiddenFromCustomers(hidden);
            em.getTransaction().commit();
        } catch (RuntimeException e) {
            if (em.getTransaction().isActive()) em.getTransaction().rollback();
            throw e;
        } finally {
            em.close();
        }
    }

    public void setMapHiddenFromCustomers(int mapId, boolean hidden) {
        EntityManager em = JPAUtil.createEntityManager();
        try {
            em.getTransaction().begin();
            MapEntity m = em.find(MapEntity.class, mapId);
            if (m == null) throw new IllegalArgumentException("Map not found: " + mapId);
            m.setHiddenFromCustomers(hidden);
            em.getTransaction().commit();
        } catch (RuntimeException e) {
            if (em.getTransaction().isActive()) em.getTransaction().rollback();
            throw e;
        } finally {
            em.close();
        }
    }

    public int requestMapDeletion(int mapId, int requestedByUserId) {
        EntityManager em = JPAUtil.createEntityManager();
        try {
            em.getTransaction().begin();
            MapEntity map = em.find(MapEntity.class, mapId);
            if (map == null) throw new IllegalArgumentException("Map not found: " + mapId);
            Long n = em.createQuery(
                            "SELECT COUNT(p) FROM PendingMapDeletionEntity p WHERE p.map.id = :mid AND p.status = 'PENDING'",
                            Long.class)
                    .setParameter("mid", mapId)
                    .getSingleResult();
            if (n != null && n > 0) {
                throw new IllegalStateException("A deletion request is already pending for this map.");
            }
            UserEntity u = em.find(UserEntity.class, requestedByUserId);
            PendingMapDeletionEntity row = new PendingMapDeletionEntity();
            row.setMap(map);
            row.setRequestedBy(u);
            row.setStatus("PENDING");
            row.setCreatedAt(java.time.LocalDateTime.now());
            em.persist(row);
            em.getTransaction().commit();
            return row.getId();
        } catch (RuntimeException e) {
            if (em.getTransaction().isActive()) em.getTransaction().rollback();
            throw e;
        } finally {
            em.close();
        }
    }

    public List<PendingMapDeletionDTO> getPendingMapDeletions() {
        try (EntityManager em = JPAUtil.createEntityManager()) {
            List<PendingMapDeletionEntity> list = em.createQuery(
                            "SELECT p FROM PendingMapDeletionEntity p JOIN FETCH p.map m JOIN FETCH m.city "
                                    + "WHERE p.status = 'PENDING' ORDER BY p.createdAt",
                            PendingMapDeletionEntity.class)
                    .getResultList();
            return list.stream().map(p -> {
                MapEntity m = p.getMap();
                String reqName = p.getRequestedBy() != null ? p.getRequestedBy().getUsername() : "—";
                return new PendingMapDeletionDTO(
                        p.getId(),
                        m.getId(),
                        m.getCity().getId(),
                        m.getCity().getName(),
                        m.getDescription(),
                        reqName,
                        p.getCreatedAt() != null ? p.getCreatedAt().toString() : "");
            }).toList();
        }
    }

    public void approveMapDeletion(int pendingId) {
        EntityManager em = JPAUtil.createEntityManager();
        try {
            em.getTransaction().begin();
            PendingMapDeletionEntity p = em.find(PendingMapDeletionEntity.class, pendingId);
            if (p == null) throw new IllegalArgumentException("Request not found: " + pendingId);
            if (!"PENDING".equals(p.getStatus())) {
                throw new IllegalStateException("Request is not pending.");
            }
            int mapId = p.getMap().getId();
            deleteMapPhysical(em, mapId);
            em.getTransaction().commit();
        } catch (RuntimeException e) {
            if (em.getTransaction().isActive()) em.getTransaction().rollback();
            throw e;
        } finally {
            em.close();
        }
    }

    public void rejectMapDeletion(int pendingId) {
        EntityManager em = JPAUtil.createEntityManager();
        try {
            em.getTransaction().begin();
            PendingMapDeletionEntity p = em.find(PendingMapDeletionEntity.class, pendingId);
            if (p == null) throw new IllegalArgumentException("Request not found: " + pendingId);
            p.setStatus("REJECTED");
            em.getTransaction().commit();
        } catch (RuntimeException e) {
            if (em.getTransaction().isActive()) em.getTransaction().rollback();
            throw e;
        } finally {
            em.close();
        }
    }

    public boolean cityHasPendingDeletion(int cityId) {
        try (EntityManager em = JPAUtil.createEntityManager()) {
            Long n = em.createQuery(
                            "SELECT COUNT(p) FROM PendingCityDeletionEntity p WHERE p.city.id = :cid AND p.status = 'PENDING'",
                            Long.class)
                    .setParameter("cid", cityId)
                    .getSingleResult();
            return n != null && n > 0;
        }
    }

    public int requestCityDeletion(int cityId, int requestedByUserId) {
        EntityManager em = JPAUtil.createEntityManager();
        try {
            em.getTransaction().begin();
            CityEntity city = em.find(CityEntity.class, cityId);
            if (city == null) {
                throw new IllegalArgumentException("City not found: " + cityId);
            }
            Long n = em.createQuery(
                            "SELECT COUNT(p) FROM PendingCityDeletionEntity p WHERE p.city.id = :cid AND p.status = 'PENDING'",
                            Long.class)
                    .setParameter("cid", cityId)
                    .getSingleResult();
            if (n != null && n > 0) {
                throw new IllegalStateException("A deletion request is already pending for this city.");
            }
            UserEntity u = em.find(UserEntity.class, requestedByUserId);
            PendingCityDeletionEntity row = new PendingCityDeletionEntity();
            row.setCity(city);
            row.setRequestedBy(u);
            row.setStatus("PENDING");
            row.setCreatedAt(java.time.LocalDateTime.now());
            em.persist(row);
            em.getTransaction().commit();
            return row.getId();
        } catch (RuntimeException e) {
            if (em.getTransaction().isActive()) {
                em.getTransaction().rollback();
            }
            throw e;
        } finally {
            em.close();
        }
    }

    public List<PendingCityDeletionDTO> getPendingCityDeletions() {
        try (EntityManager em = JPAUtil.createEntityManager()) {
            List<PendingCityDeletionEntity> list = em.createQuery(
                            "SELECT p FROM PendingCityDeletionEntity p JOIN FETCH p.city c "
                                    + "WHERE p.status = 'PENDING' ORDER BY p.createdAt",
                            PendingCityDeletionEntity.class)
                    .getResultList();
            return list.stream().map(p -> {
                CityEntity c = p.getCity();
                String reqName = p.getRequestedBy() != null ? p.getRequestedBy().getUsername() : "—";
                return new PendingCityDeletionDTO(
                        p.getId(),
                        c.getId(),
                        c.getName(),
                        reqName,
                        p.getCreatedAt() != null ? p.getCreatedAt().toString() : "");
            }).toList();
        }
    }

    public void approveCityDeletion(int pendingId) {
        EntityManager em = JPAUtil.createEntityManager();
        try {
            em.getTransaction().begin();
            PendingCityDeletionEntity p = em.find(PendingCityDeletionEntity.class, pendingId);
            if (p == null) {
                throw new IllegalArgumentException("Request not found: " + pendingId);
            }
            if (!"PENDING".equals(p.getStatus())) {
                throw new IllegalStateException("Request is not pending.");
            }
            int cityId = p.getCity().getId();
            deleteCityPhysical(em, cityId);
            em.getTransaction().commit();
        } catch (RuntimeException e) {
            if (em.getTransaction().isActive()) {
                em.getTransaction().rollback();
            }
            throw e;
        } finally {
            em.close();
        }
    }

    public void rejectCityDeletion(int pendingId) {
        EntityManager em = JPAUtil.createEntityManager();
        try {
            em.getTransaction().begin();
            PendingCityDeletionEntity p = em.find(PendingCityDeletionEntity.class, pendingId);
            if (p == null) {
                throw new IllegalArgumentException("Request not found: " + pendingId);
            }
            p.setStatus("REJECTED");
            em.getTransaction().commit();
        } catch (RuntimeException e) {
            if (em.getTransaction().isActive()) {
                em.getTransaction().rollback();
            }
            throw e;
        } finally {
            em.close();
        }
    }

    /**
     * Removes a city and dependent rows (maps, POIs, tours, purchases, etc.). Caller must run in a transaction.
     */
    private void deleteCityPhysical(EntityManager em, int cityId) {
        em.createQuery("DELETE FROM OneTimeMapDownloadEntity o WHERE o.purchase.city.id = :cid")
                .setParameter("cid", cityId)
                .executeUpdate();
        em.createQuery("DELETE FROM PurchaseEntity p WHERE p.city.id = :cid")
                .setParameter("cid", cityId)
                .executeUpdate();
        em.createQuery("DELETE FROM TourStopEntity ts WHERE ts.tour.city.id = :cid")
                .setParameter("cid", cityId)
                .executeUpdate();
        em.createQuery("DELETE FROM TourEntity t WHERE t.city.id = :cid")
                .setParameter("cid", cityId)
                .executeUpdate();

        List<Integer> mapIds = em.createQuery(
                        "SELECT m.id FROM MapEntity m WHERE m.city.id = :cid", Integer.class)
                .setParameter("cid", cityId)
                .getResultList();
        if (!mapIds.isEmpty()) {
            em.createQuery("DELETE FROM NotificationEntity n WHERE n.refType = 'MAP' AND n.refId IN :mids")
                    .setParameter("mids", mapIds)
                    .executeUpdate();
        }
        for (Integer mid : mapIds) {
            deleteMapPhysical(em, mid);
        }

        em.createQuery("DELETE FROM PoiPlaceEntity pp WHERE pp.city.id = :cid")
                .setParameter("cid", cityId)
                .executeUpdate();
        em.createQuery("DELETE FROM CityVersionEntity v WHERE v.city.id = :cid")
                .setParameter("cid", cityId)
                .executeUpdate();
        em.createQuery("DELETE FROM PendingCityDeletionEntity p WHERE p.city.id = :cid")
                .setParameter("cid", cityId)
                .executeUpdate();
        em.createQuery("DELETE FROM DailyStatisticsEntity d WHERE d.city.id = :cid")
                .setParameter("cid", cityId)
                .executeUpdate();
        em.createQuery("DELETE FROM NotificationEntity n WHERE n.refType = 'CITY' AND n.refId = :rid")
                .setParameter("rid", cityId)
                .executeUpdate();

        CityEntity city = em.find(CityEntity.class, cityId);
        if (city != null) {
            em.remove(city);
        }
    }

    private void deleteMapPhysical(EntityManager em, int mapId) {
        List<Integer> poiIds = em.createQuery(
                        "SELECT p.id FROM PointOfInterestEntity p WHERE p.map.id = :mid",
                        Integer.class)
                .setParameter("mid", mapId)
                .getResultList();
        if (!poiIds.isEmpty()) {
            em.createQuery("DELETE FROM TourStopEntity ts WHERE ts.poi.id IN :pids")
                    .setParameter("pids", poiIds)
                    .executeUpdate();
            em.createQuery("DELETE FROM PointOfInterestEntity p WHERE p.id IN :pids")
                    .setParameter("pids", poiIds)
                    .executeUpdate();
        }
        em.createQuery("DELETE FROM PendingMapDeletionEntity p WHERE p.map.id = :mid")
                .setParameter("mid", mapId)
                .executeUpdate();
        MapEntity map = em.find(MapEntity.class, mapId);
        if (map != null) {
            em.remove(map);
        }
    }
}
