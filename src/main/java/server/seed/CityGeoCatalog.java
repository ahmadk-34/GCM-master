package server.seed;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

/**
 * Resolves a city name (as stored in {@code cities.name}) to approximate map/hero coordinates.
 * Falls back to Nominatim when the name is not in the local catalog and {@code offline} is false.
 */
public final class CityGeoCatalog {

    public record Geo(double lat, double lon, int zoom) {}

    private static final Map<String, Geo> STATIC = new HashMap<>();

    static {
        add(32.0805, 34.7805, 14, "tel aviv", "tel aviv-yafo", "tel-aviv");
        add(31.7775, 35.2340, 15, "jerusalem");
        add(32.8195, 34.9870, 14, "haifa");
        add(29.5570, 34.9520, 13, "eilat");
        add(31.2518, 34.7915, 13, "beer sheva", "beer-sheva", "beersheba");
        add(32.3324, 34.8575, 13, "netanya");
        add(31.6688, 34.5743, 13, "ashdod");
        add(32.0871, 34.8875, 14, "petah tikva", "petah-tikva");
        add(32.0680, 34.8248, 14, "rishon lezion", "rishon");
        add(32.9260, 35.0837, 14, "herzliya");
        add(41.3851, 2.1734, 13, "barcelona");
        add(37.9838, 23.7275, 13, "athens", "athina");
        add(51.5074, -0.1278, 12, "london");
        add(50.0755, 14.4378, 13, "prague", "praha");
        add(41.9028, 12.4964, 13, "roma", "rome");
        add(41.7151, 44.8271, 13, "tbilisi");
    }

    private static void add(double lat, double lon, int zoom, String... keys) {
        Geo g = new Geo(lat, lon, zoom);
        for (String k : keys) {
            STATIC.put(normalize(k), g);
        }
    }

    static String normalize(String name) {
        if (name == null) return "";
        String n = name.trim().toLowerCase(Locale.ROOT);
        if (n.endsWith(",")) n = n.substring(0, n.length() - 1).trim();
        return n;
    }

    public static Optional<Geo> staticLookup(String cityName) {
        String k = normalize(cityName);
        if (k.isEmpty()) return Optional.empty();
        Geo g = STATIC.get(k);
        if (g != null) return Optional.of(g);
        int dash = k.indexOf('—');
        if (dash > 0) {
            g = STATIC.get(k.substring(0, dash).trim());
            if (g != null) return Optional.of(g);
        }
        int comma = k.indexOf(',');
        if (comma > 0) {
            g = STATIC.get(k.substring(0, comma).trim());
            if (g != null) return Optional.of(g);
        }
        return Optional.empty();
    }

    private CityGeoCatalog() {}

    /**
     * @param salt      varies thumbnails (maps in same city)
     * @param offline   if true, never calls Nominatim
     */
    public static Geo resolveGeo(String cityName, int salt, boolean offline) {
        Optional<Geo> base = staticLookup(cityName);
        if (base.isEmpty() && !offline) {
            base = NominatimGeocoder.lookupFirst(cityName);
        }
        if (base.isEmpty()) {
            return null;
        }
        Geo b = base.get();
        double lat = b.lat + (Math.floorMod(salt, 11) - 5) * 0.006;
        double lon = b.lon + (Math.floorMod(salt / 11, 9) - 4) * 0.006;
        return new Geo(lat, lon, b.zoom);
    }

    /** Slight offset for varied raster crops while staying near the city center. */
    public static Geo jitter(Geo base, long seed) {
        if (base == null) return null;
        long s = seed * 0x9E3779B97F4A7C15L;
        double a = (s & 0xffff) / 65535.0;
        double b = ((s >>> 16) & 0xffff) / 65535.0;
        double dLat = (a - 0.5) * 0.04;
        double dLon = (b - 0.5) * 0.04;
        return new Geo(base.lat + dLat, base.lon + dLon, base.zoom);
    }
}
