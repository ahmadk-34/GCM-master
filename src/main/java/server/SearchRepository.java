package server;

import common.City;
import common.CitySearchHit;
import common.SearchMode;
import jakarta.persistence.EntityManager;
import server.entity.MapEntity;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Search across cities, maps, POIs, and tour descriptions (§6).
 */
public class SearchRepository {

    /**
     * Search published cities; {@code mode} restricts whether city text, POI text, or both apply.
     */
    public List<CitySearchHit> search(String query, SearchMode mode) {
        if (query == null || query.isBlank()) return List.of();
        if (mode == null) {
            mode = SearchMode.BOTH;
        }
        try (EntityManager em = JPAUtil.createEntityManager()) {
            String pattern = "%" + query.toLowerCase() + "%";

            String matchPredicate = buildMatchPredicate(mode);

            @SuppressWarnings("unchecked")
            List<Object[]> rows = em.createQuery(
                    "SELECT DISTINCT c.id, c.name, c.description, " +
                            "(SELECT COUNT(m) FROM MapEntity m WHERE m.city = c " +
                            "AND (m.hiddenFromCustomers = false OR m.hiddenFromCustomers IS NULL)), " +
                            "(SELECT COUNT(p) FROM PointOfInterestEntity p WHERE p.map.city = c " +
                            "AND (p.map.hiddenFromCustomers = false OR p.map.hiddenFromCustomers IS NULL)), " +
                            "(SELECT COUNT(t) FROM TourEntity t WHERE t.city = c), " +
                            "c.oneTimePrice, c.subscriptionPrice, c.version, c.isApproved, c.heroImageData, " +
                            "c.hiddenFromCustomers " +
                            "FROM CityEntity c LEFT JOIN c.maps m LEFT JOIN m.pointsOfInterest p " +
                            "WHERE c.isApproved = true " +
                            "AND (c.hiddenFromCustomers = false OR c.hiddenFromCustomers IS NULL) "
                            + "AND NOT EXISTS (SELECT 1 FROM PendingCityDeletionEntity pcd WHERE pcd.city = c "
                            + "AND pcd.status = 'PENDING') AND (" + matchPredicate + ") " +
                            "ORDER BY c.name"
            ).setParameter("q", pattern).getResultList();

            List<City> cities = rows.stream().map(r -> new City(
                    (int) r[0], (String) r[1], (String) r[2],
                    ((Number) r[3]).longValue(), ((Number) r[4]).longValue(), ((Number) r[5]).longValue(),
                    ((Number) r[6]).doubleValue(), ((Number) r[7]).doubleValue(),
                    (int) r[8], Boolean.TRUE.equals(r[9]), Boolean.TRUE.equals(r[11]), (byte[]) r[10],
                    false
            )).toList();

            return attachMapDescriptions(em, cities);
        }
    }

    /** @deprecated use {@link #search(String, SearchMode)} */
    @Deprecated
    public List<CitySearchHit> search(String query) {
        return search(query, SearchMode.BOTH);
    }

    private static String buildMatchPredicate(SearchMode mode) {
        String mapVisible = "(m.hiddenFromCustomers = false OR m.hiddenFromCustomers IS NULL)";
        String poiVisible = "(p.map.hiddenFromCustomers = false OR p.map.hiddenFromCustomers IS NULL)";

        // City / catalog text + map sheet descriptions + tour descriptions (no POI name here)
        String citySide = "LOWER(c.name) LIKE :q OR LOWER(c.description) LIKE :q OR " +
                "(m IS NOT NULL AND " + mapVisible + " AND LOWER(m.description) LIKE :q) OR " +
                "EXISTS (SELECT 1 FROM TourEntity t WHERE t.city = c AND LOWER(t.description) LIKE :q)";

        // POI name/description only (map must be visible to customers)
        String poiSide = "EXISTS (SELECT 1 FROM PointOfInterestEntity poi JOIN poi.map pm WHERE pm.city = c " +
                "AND (pm.hiddenFromCustomers = false OR pm.hiddenFromCustomers IS NULL) " +
                "AND (LOWER(poi.name) LIKE :q OR LOWER(poi.description) LIKE :q))";

        return switch (mode) {
            case CITY -> citySide;
            case POI -> poiSide;
            case BOTH -> "(" + citySide + ") OR (" + poiSide + ")";
        };
    }

    /** Attach ordered map sheet descriptions for each city (§6). */
    public List<CitySearchHit> attachMapDescriptions(List<City> cities) {
        if (cities == null || cities.isEmpty()) return List.of();
        try (EntityManager em = JPAUtil.createEntityManager()) {
            return attachMapDescriptions(em, cities);
        }
    }

    private List<CitySearchHit> attachMapDescriptions(EntityManager em, List<City> cities) {
        List<Integer> ids = cities.stream().map(City::getId).toList();
        Map<Integer, List<String>> byCity = loadMapDescriptions(em, ids);
        List<CitySearchHit> hits = new ArrayList<>(cities.size());
        for (City c : cities) {
            hits.add(new CitySearchHit(c, byCity.getOrDefault(c.getId(), List.of())));
        }
        return hits;
    }

    private Map<Integer, List<String>> loadMapDescriptions(EntityManager em, List<Integer> cityIds) {
        Map<Integer, List<String>> out = new LinkedHashMap<>();
        if (cityIds.isEmpty()) return out;
        List<MapEntity> maps = em.createQuery(
                        "SELECT m FROM MapEntity m WHERE m.city.id IN :ids " +
                                "AND (m.hiddenFromCustomers = false OR m.hiddenFromCustomers IS NULL) "
                                + "ORDER BY m.city.id, m.id",
                        MapEntity.class)
                .setParameter("ids", cityIds)
                .getResultList();
        for (MapEntity m : maps) {
            int cid = m.getCity().getId();
            String d = m.getDescription();
            if (d == null || d.isBlank()) {
                d = "Map #" + m.getId();
            }
            out.computeIfAbsent(cid, k -> new ArrayList<>()).add(d);
        }
        return out;
    }
}
