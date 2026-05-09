package client;

import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.LinkedHashSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;

/**
 * Client-side map raster fetch for staff forms: geocode a place name (Nominatim, then Photon) and download
 * a PNG (prefers OSM/Carto tiles; legacy static-map hosts last). Respects Nominatim rate guidance via delays.
 * {@link #fetchMapAtLatLon} is used when the user already picked a suggestion with known coordinates.
 */
public final class CityImageFetcher {

    /** Per Nominatim policy: identify the app; include contact if you deploy publicly. */
    private static final String USER_AGENT =
            "GCM-CourseProject/1.0 (university course work; +https://example.edu/gcm)";
    private static final HttpClient HTTP = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(15))
            .followRedirects(HttpClient.Redirect.NORMAL)
            .build();

    /** Pause between Nominatim calls (1 request / second guideline). */
    private static final int NOMINATIM_GAP_MS = 1100;

    private CityImageFetcher() {}

    public record MapFromPlace(byte[] png, double lat, double lon) {}

    private record LatLon(double lat, double lon) {}

    public static byte[] fetchHeroMapPng(String placeQuery) {
        MapFromPlace m = fetchMapForPlace(placeQuery, 11, 640, 320);
        return m != null ? m.png() : null;
    }

    /**
     * Download static map PNG at exact WGS84 coordinates (after user picks a Photon/Nominatim result).
     */
    public static MapFromPlace fetchMapAtLatLon(double lat, double lon, int zoom, int width, int height) {
        int z = Math.clamp(zoom, 9, 16);
        int w = Math.clamp(width, 100, 1024);
        int h = Math.clamp(height, 100, 1024);
        byte[] png = fetchStaticMapPng(lat, lon, z, w, h);
        return png != null ? new MapFromPlace(png, lat, lon) : null;
    }

    public static MapFromPlace fetchMapForPlace(String placeQuery, int zoom, int width, int height) {
        if (placeQuery == null || placeQuery.isBlank()) return null;
        int z = Math.clamp(zoom, 9, 16);
        int w = Math.clamp(width, 100, 1024);
        int h = Math.clamp(height, 100, 1024);

        String[] variants = buildSearchVariants(placeQuery.trim());
        boolean firstNominatimCall = true;

        for (String variant : variants) {
            if (!firstNominatimCall) {
                sleepQuiet(NOMINATIM_GAP_MS);
            }
            firstNominatimCall = false;

            LatLon ll = tryGeocodeNominatim(variant);
            if (ll == null) {
                ll = tryGeocodePhoton(variant);
            }
            if (ll == null) {
                continue;
            }
            byte[] png = fetchStaticMapPng(ll.lat(), ll.lon(), z, w, h);
            if (png != null) {
                return new MapFromPlace(png, ll.lat(), ll.lon());
            }
        }
        return null;
    }

    private static void sleepQuiet(int ms) {
        try {
            Thread.sleep(ms);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    private static String[] buildSearchVariants(String placeQuery) {
        LinkedHashSet<String> set = new LinkedHashSet<>();
        set.add(placeQuery);
        String lower = placeQuery.toLowerCase();
        if (lower.contains("acco") && !lower.contains("acre")) {
            set.add(placeQuery.replaceAll("(?i)acco", "Acre"));
        }
        if (lower.startsWith("acre") && !lower.contains("acco")) {
            set.add(placeQuery.replaceFirst("(?i)acre", "Acco"));
        }
        if (!placeQuery.contains(",")) {
            set.add(placeQuery + ", Israel");
            set.add(placeQuery + ", Palestine");
            // Extra disambiguation common for Levant cities
            set.add(placeQuery + ", Middle East");
        }
        return set.toArray(new String[0]);
    }

    private static LatLon tryGeocodeNominatim(String placeQuery) {
        try {
            String q = URLEncoder.encode(placeQuery.trim(), StandardCharsets.UTF_8);
            String nominatim = "https://nominatim.openstreetmap.org/search?q=" + q
                    + "&format=json&limit=5&addressdetails=0";
            HttpRequest req = HttpRequest.newBuilder(URI.create(nominatim))
                    .timeout(Duration.ofSeconds(15))
                    .header("User-Agent", USER_AGENT)
                    .header("Accept", "application/json")
                    .header("Accept-Language", "en")
                    .GET()
                    .build();
            HttpResponse<String> jsonResp =
                    HTTP.send(req, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            if (jsonResp.statusCode() != 200 || jsonResp.body() == null || jsonResp.body().isBlank()) {
                return null;
            }
            String body = jsonResp.body();
            if (body.strip().startsWith("[]")) {
                return null;
            }
            String lat = firstMatch("\"lat\"\\s*:\\s*\"([^\"]+)\"", body);
            String lon = firstMatch("\"lon\"\\s*:\\s*\"([^\"]+)\"", body);
            if (lat == null || lon == null) {
                lat = firstMatch("\"lat\"\\s*:\\s*([0-9.\\-]+)", body);
                lon = firstMatch("\"lon\"\\s*:\\s*([0-9.\\-]+)", body);
            }
            if (lat == null || lon == null) return null;
            return new LatLon(Double.parseDouble(lat), Double.parseDouble(lon));
        } catch (IOException | InterruptedException e) {
            Thread.currentThread().interrupt();
            return null;
        } catch (NumberFormatException e) {
            return null;
        }
    }

    /**
     * Komoot Photon (OSM-based), no API key; helps when Nominatim throttles or returns empty.
     * Returns WGS84 as lat, lon.
     */
    private static LatLon tryGeocodePhoton(String placeQuery) {
        try {
            String q = URLEncoder.encode(placeQuery.trim(), StandardCharsets.UTF_8);
            String url = "https://photon.komoot.io/api/?q=" + q + "&limit=1";
            HttpRequest req = HttpRequest.newBuilder(URI.create(url))
                    .timeout(Duration.ofSeconds(15))
                    .header("User-Agent", USER_AGENT)
                    .header("Accept", "application/json")
                    .GET()
                    .build();
            HttpResponse<String> resp =
                    HTTP.send(req, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            if (resp.statusCode() != 200 || resp.body() == null || resp.body().isBlank()) {
                return null;
            }
            // "coordinates":[ lon, lat ]
            Matcher m = Pattern.compile(
                    "\"coordinates\"\\s*:\\s*\\[\\s*([-0-9.Ee+]+)\\s*,\\s*([-0-9.Ee+]+)\\s*\\]")
                    .matcher(resp.body());
            if (!m.find()) return null;
            double lon = Double.parseDouble(m.group(1));
            double lat = Double.parseDouble(m.group(2));
            return new LatLon(lat, lon);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return null;
        } catch (IOException | NumberFormatException e) {
            return null;
        }
    }

    /**
     * Raster preview for coordinates. Tries map <strong>tiles</strong> first — the old staticmap.openstreetmap.de
     * / .fr HTTP renderers are often unreachable (DNS failures, deprecation). OSM + Carto tile CDNs are used
     * instead; legacy static URLs are attempted last. See OSM tile policy for production workloads.
     */
    private static byte[] fetchStaticMapPng(double lat, double lon, int zoom, int width, int height) {
        byte[] png = fetchOsmSingleTilePng(lat, lon, zoom);
        if (png != null) {
            return png;
        }
        png = fetchCartoSingleTilePng(lat, lon, zoom);
        if (png != null) {
            return png;
        }
        String center = lat + "," + lon;
        int w = Math.clamp(width, 100, 1024);
        int h = Math.clamp(height, 100, 1024);
        String[][] sizeVariants = {
                { w + "x" + h },
                { "640x400" },
                { "512x384" },
                { "400x300" }
        };
        for (String[] one : sizeVariants) {
            String size = one[0];
            String[] urls = {
                    "https://staticmap.openstreetmap.de/staticmap.php?center=" + center
                            + "&zoom=" + zoom + "&size=" + size + "&maptype=mapnik",
                    "https://staticmap.openstreetmap.fr/staticmap.php?center=" + center
                            + "&zoom=" + zoom + "&size=" + size + "&maptype=mapnik"
            };
            for (String mapUrl : urls) {
                png = tryDownloadPng(mapUrl);
                if (png != null) {
                    return png;
                }
            }
        }
        return null;
    }

    private static int lon2tileX(double lon, int z) {
        return (int) Math.floor((lon + 180.0) / 360.0 * (1 << z));
    }

    private static int lat2tileY(double lat, int z) {
        double latRad = Math.toRadians(lat);
        return (int) Math.floor((1.0 - Math.log(Math.tan(latRad) + 1.0 / Math.cos(latRad)) / Math.PI)
                / 2.0 * (1 << z));
    }

    /** One 256×256 standard map tile at {@code zoom} covering {@code lat},{@code lon}. */
    private static byte[] fetchOsmSingleTilePng(double lat, double lon, int zoom) {
        int z = Math.clamp(zoom, 0, 19);
        int x = lon2tileX(lon, z);
        int y = lat2tileY(lat, z);
        String url = "https://tile.openstreetmap.org/" + z + "/" + x + "/" + y + ".png";
        return tryDownloadPng(url);
    }

    /** Same slippy-map indices as OSM; Carto CDN when {@code tile.openstreetmap.org} blocks or fails. */
    private static byte[] fetchCartoSingleTilePng(double lat, double lon, int zoom) {
        int z = Math.clamp(zoom, 0, 19);
        int x = lon2tileX(lon, z);
        int y = lat2tileY(lat, z);
        String[] bases = {
                "https://cartodb-basemaps-a.global.ssl.fastly.net/light_all/",
                "https://cartodb-basemaps-b.global.ssl.fastly.net/light_all/",
                "https://cartodb-basemaps-c.global.ssl.fastly.net/light_all/"
        };
        for (String base : bases) {
            byte[] png = tryDownloadPng(base + z + "/" + x + "/" + y + ".png");
            if (png != null) {
                return png;
            }
        }
        return null;
    }

    private static byte[] tryDownloadPng(String mapUrl) {
        try {
            HttpRequest imgReq = HttpRequest.newBuilder(URI.create(mapUrl))
                    .timeout(Duration.ofSeconds(20))
                    .header("User-Agent", USER_AGENT)
                    .GET()
                    .build();
            HttpResponse<byte[]> imgResp = HTTP.send(imgReq, HttpResponse.BodyHandlers.ofByteArray());
            if (imgResp.statusCode() != 200 || imgResp.body() == null || imgResp.body().length < 32) {
                return null;
            }
            byte[] b = imgResp.body();
            if (b.length >= 8 && b[0] == (byte) 0x89 && b[1] == 'P' && b[2] == 'N' && b[3] == 'G') {
                return b;
            }
            // Some endpoints still return a small valid raster
            if (b.length >= 100) {
                return b;
            }
            return null;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return null;
        } catch (IOException e) {
            return null;
        }
    }

    private static String firstMatch(String regex, String text) {
        Matcher m = Pattern.compile(regex).matcher(text);
        return m.find() ? m.group(1) : null;
    }
}
