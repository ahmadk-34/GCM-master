package server.seed;

import server.entity.MapEntity;

import java.util.Objects;

/**
 * WGS84 centers for map previews and OSM links — derived from the city <strong>name</strong> in the DB
 * plus a per-map salt so multiple sheets in one city get slightly different crops.
 */
public final class MapSeedCatalog {

    private MapSeedCatalog() {}

    /** Legacy return type for {@link #geoForMapId(int)} only. */
    public record Geo(double lat, double lon, int zoom) {}

    public static CityGeoCatalog.Geo geoForMap(MapEntity m, boolean offline) {
        if (m == null || m.getCity() == null) return null;
        String cityName = m.getCity().getName();
        int salt = Objects.hash(m.getId(), m.getDescription());
        return CityGeoCatalog.resolveGeo(cityName, salt, offline);
    }

    /** @deprecated Prefer {@link #geoForMap(MapEntity, boolean)} */
    @Deprecated
    public static Geo geoForMap(MapEntity m) {
        CityGeoCatalog.Geo g = geoForMap(m, false);
        return g == null ? null : new Geo(g.lat(), g.lon(), g.zoom());
    }

    /** @deprecated Legacy map ids 1–50; prefer name-based {@link #geoForMap(MapEntity, boolean)}. */
    @Deprecated
    public static Geo geoForMapId(int mapId) {
        int cityId = legacyCityIdForMap(mapId);
        if (cityId < 0) return null;
        CityGeoCatalog.Geo g = CityGeoCatalog.resolveGeo(legacyCityName(cityId), mapId * 31, true);
        return g == null ? null : new Geo(g.lat(), g.lon(), g.zoom());
    }

    private static String legacyCityName(int cityId) {
        return switch (cityId) {
            case 1 -> "Tel Aviv";
            case 2 -> "Jerusalem";
            case 3 -> "Haifa";
            case 4 -> "Eilat";
            case 5 -> "Beer Sheva";
            case 6 -> "Netanya";
            case 7 -> "Ashdod";
            case 8 -> "Petah Tikva";
            case 9 -> "Rishon Lezion";
            case 10 -> "Herzliya";
            default -> "";
        };
    }

    private static int legacyCityIdForMap(int mapId) {
        if (mapId >= 1 && mapId <= 4) return 1;
        if (mapId >= 5 && mapId <= 8) return 2;
        if (mapId >= 9 && mapId <= 11) return 3;
        if (mapId >= 12 && mapId <= 14) return 4;
        if (mapId == 15) return 1;
        if (mapId == 16) return 2;
        if (mapId == 17 || mapId == 18) return 3;
        if (mapId == 19 || mapId == 20) return 4;
        if (mapId >= 21 && mapId <= 25) return 5;
        if (mapId >= 26 && mapId <= 30) return 6;
        if (mapId >= 31 && mapId <= 35) return 7;
        if (mapId >= 36 && mapId <= 40) return 8;
        if (mapId >= 41 && mapId <= 45) return 9;
        if (mapId >= 46 && mapId <= 50) return 10;
        return -1;
    }
}
