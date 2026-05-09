package server.seed;

import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityTransaction;
import server.JPAUtil;
import server.entity.CityEntity;
import server.entity.MapEntity;
import server.entity.PointOfInterestEntity;
import server.entity.TourEntity;

import java.util.List;
import java.util.Optional;

/**
 * Populate map geo fields, map preview images (OSM tiles or synthetic), POI card images,
 * city {@code hero_image} blobs, and tour {@code cover_image} blobs.
 * <p>
 * From project root (DB reachable via {@link JPAUtil}):
 * <pre>
 *   mvn -q compile exec:java
 *   mvn -q compile exec:java -Dexec.args="--offline"
 *   mvn -q compile exec:java -Dexec.args="--force"
 * </pre>
 * Online mode uses OSM raster tiles + (when needed) Nominatim for city names not in the local catalog.
 */
public final class SeedMediaMain {

    public static void main(String[] args) throws Exception {
        boolean offline = false;
        boolean force = false;
        for (String a : args) {
            if ("--offline".equalsIgnoreCase(a)) offline = true;
            if ("--force".equalsIgnoreCase(a)) force = true;
        }

        System.out.println("[SeedMedia] offline=" + offline + " force=" + force);

        try (EntityManager em = JPAUtil.createEntityManager()) {
            EntityTransaction tx = em.getTransaction();
            tx.begin();
            List<MapEntity> maps = em.createQuery(
                    "SELECT m FROM MapEntity m JOIN FETCH m.city ORDER BY m.id",
                    MapEntity.class).getResultList();
            int mapDone = 0;
            for (MapEntity m : maps) {
                int id = m.getId();
                CityGeoCatalog.Geo geo = MapSeedCatalog.geoForMap(m, offline);
                if (geo == null) {
                    MapSeedCatalog.Geo leg = MapSeedCatalog.geoForMapId(id);
                    geo = leg == null ? null : new CityGeoCatalog.Geo(leg.lat(), leg.lon(), leg.zoom());
                }
                if (geo != null) {
                    m.setCenterLatitude(geo.lat());
                    m.setCenterLongitude(geo.lon());
                    m.setMapZoom(geo.zoom());
                }
                boolean needImage = force || m.getImageData() == null || m.getImageData().length == 0;
                if (needImage && geo != null) {
                    Optional<byte[]> png = offline
                            ? Optional.empty()
                            : OsmTileFetcher.fetchMapPng(geo.lat(), geo.lon(), geo.zoom(), 800, 480);
                    byte[] data = png.orElseGet(() ->
                            SyntheticMapArt.mapThumbnail(id, m.getDescription(), 800, 480));
                    m.setImageData(data);
                    mapDone++;
                } else if (needImage) {
                    m.setImageData(SyntheticMapArt.mapThumbnail(id, m.getDescription(), 800, 480));
                    mapDone++;
                }
            }

            List<PointOfInterestEntity> pois = em.createQuery(
                    "SELECT p FROM PointOfInterestEntity p ORDER BY p.id",
                    PointOfInterestEntity.class).getResultList();
            int poiDone = 0;
            for (PointOfInterestEntity p : pois) {
                boolean need = force || p.getImageData() == null || p.getImageData().length == 0;
                if (!need) continue;
                String cat = p.getCategory() != null ? p.getCategory().getName() : "";
                p.setImageData(SyntheticMapArt.poiCard(p.getName(), cat, 320, 200));
                poiDone++;
            }

            List<CityEntity> cityRows = em.createQuery(
                    "SELECT c FROM CityEntity c ORDER BY c.id", CityEntity.class).getResultList();
            int cityDone = 0;
            for (CityEntity c : cityRows) {
                boolean needHero = force
                        || c.getHeroImageData() == null
                        || c.getHeroImageData().length == 0;
                if (!needHero) continue;
                String name = c.getName() != null ? c.getName() : "City";
                CityGeoCatalog.Geo base = CityGeoCatalog.resolveGeo(name, c.getId() != null ? c.getId() : 0, offline);
                if (base != null) {
                    CityGeoCatalog.Geo j = CityGeoCatalog.jitter(base,
                            (long) (c.getId() != null ? c.getId() : 0) * 494_927L + 11L);
                    Optional<byte[]> png = offline
                            ? Optional.empty()
                            : OsmTileFetcher.fetchMapPng(j.lat(), j.lon(), j.zoom(), 640, 360);
                    if (png.isPresent()) {
                        c.setHeroImageData(png.get());
                    } else {
                        int seed = 100 + (c.getId() != null ? c.getId() : 0) * 37;
                        c.setHeroImageData(SyntheticMapArt.cityHero(name, 640, 360, seed));
                    }
                } else {
                    int seed = 100 + (c.getId() != null ? c.getId() : 0) * 37;
                    c.setHeroImageData(SyntheticMapArt.cityHero(name, 640, 360, seed));
                }
                cityDone++;
            }

            List<TourEntity> tourRows = em.createQuery(
                    "SELECT t FROM TourEntity t JOIN FETCH t.city ORDER BY t.id",
                    TourEntity.class).getResultList();
            int tourDone = 0;
            for (TourEntity t : tourRows) {
                boolean needCover = force
                        || t.getCoverImageData() == null
                        || t.getCoverImageData().length == 0;
                if (!needCover) continue;
                String cityName = t.getCity() != null && t.getCity().getName() != null
                        ? t.getCity().getName() : "";
                int tid = t.getId() != null ? t.getId() : 0;
                int cid = t.getCity() != null && t.getCity().getId() != null ? t.getCity().getId() : 0;
                CityGeoCatalog.Geo base = CityGeoCatalog.resolveGeo(cityName, tid * 19 + cid, offline);
                if (base != null) {
                    CityGeoCatalog.Geo j = CityGeoCatalog.jitter(base, (long) tid * 1_000_003L + cid);
                    Optional<byte[]> png = offline
                            ? Optional.empty()
                            : OsmTileFetcher.fetchMapPng(j.lat(), j.lon(), j.zoom(), 720, 400);
                    if (png.isPresent()) {
                        t.setCoverImageData(png.get());
                    } else {
                        t.setCoverImageData(SyntheticMapArt.mapThumbnail(tid,
                                t.getDescription() != null ? t.getDescription() : "Tour", 720, 400));
                    }
                } else {
                    t.setCoverImageData(SyntheticMapArt.mapThumbnail(tid,
                            t.getDescription() != null ? t.getDescription() : "Tour", 720, 400));
                }
                tourDone++;
            }

            tx.commit();
            System.out.println("[SeedMedia] Maps (images/geo): " + mapDone
                    + ", POI images: " + poiDone
                    + ", city hero images: " + cityDone
                    + ", tour covers: " + tourDone);
        }
    }
}
