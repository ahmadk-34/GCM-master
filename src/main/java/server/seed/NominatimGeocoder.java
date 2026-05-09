package server.seed;

import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Resolves a place name to WGS84 via OSM Nominatim (light / academic use only).
 * See <a href="https://operations.osmfoundation.org/policies/nominatim/">Nominatim usage policy</a>.
 */
public final class NominatimGeocoder {

    private static final String UA = "GCM-Academic/1.0 (university course demo; local development)";
    private static final HttpClient HTTP = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(15))
            .followRedirects(HttpClient.Redirect.NORMAL)
            .build();

    private static final Map<String, Optional<CityGeoCatalog.Geo>> CACHE = new ConcurrentHashMap<>();
    private static volatile long lastRequestNanos = 0L;

    private NominatimGeocoder() {}

    public static synchronized Optional<CityGeoCatalog.Geo> lookupFirst(String cityName) {
        if (cityName == null || cityName.isBlank()) {
            return Optional.empty();
        }
        String key = CityGeoCatalog.normalize(cityName);
        if (CACHE.containsKey(key)) {
            return CACHE.get(key);
        }
        pace();
        String q = URLEncoder.encode(cityName.trim(), StandardCharsets.UTF_8);
        String url = "https://nominatim.openstreetmap.org/search?q=" + q + "&format=json&limit=1";
        try {
            HttpRequest req = HttpRequest.newBuilder(URI.create(url))
                    .timeout(Duration.ofSeconds(20))
                    .header("User-Agent", UA)
                    .header("Accept", "application/json")
                    .GET()
                    .build();
            HttpResponse<String> resp = HTTP.send(req, HttpResponse.BodyHandlers.ofString());
            if (resp.statusCode() != 200 || resp.body() == null || resp.body().isBlank()) {
                CACHE.put(key, Optional.empty());
                return Optional.empty();
            }
            Optional<CityGeoCatalog.Geo> geo = parseFirstLatLon(resp.body());
            CACHE.put(key, geo);
            return geo;
        } catch (Exception e) {
            CACHE.put(key, Optional.empty());
            return Optional.empty();
        }
    }

    private static void pace() {
        long now = System.nanoTime();
        long elapsed = now - lastRequestNanos;
        long minNanos = 1_100_000_000L;
        if (lastRequestNanos > 0 && elapsed < minNanos) {
            try {
                Thread.sleep((minNanos - elapsed) / 1_000_000L);
            } catch (InterruptedException ie) {
                Thread.currentThread().interrupt();
            }
        }
        lastRequestNanos = System.nanoTime();
    }

    static Optional<CityGeoCatalog.Geo> parseFirstLatLon(String json) {
        String latStr = firstValueAfterKey(json, "\"lat\"");
        String lonStr = firstValueAfterKey(json, "\"lon\"");
        if (latStr == null || lonStr == null) {
            return Optional.empty();
        }
        try {
            double lat = Double.parseDouble(latStr);
            double lon = Double.parseDouble(lonStr);
            return Optional.of(new CityGeoCatalog.Geo(lat, lon, 13));
        } catch (NumberFormatException e) {
            return Optional.empty();
        }
    }

    private static String firstValueAfterKey(String json, String key) {
        int k = json.indexOf(key);
        if (k < 0) return null;
        int colon = json.indexOf(':', k + key.length());
        if (colon < 0) return null;
        int i = colon + 1;
        while (i < json.length() && Character.isWhitespace(json.charAt(i))) i++;
        if (i >= json.length()) return null;
        if (json.charAt(i) == '"') {
            int end = json.indexOf('"', i + 1);
            if (end < 0) return null;
            return json.substring(i + 1, end);
        }
        int end = i;
        while (end < json.length() && "0123456789.-".indexOf(json.charAt(end)) >= 0) end++;
        if (end == i) return null;
        return json.substring(i, end);
    }
}
