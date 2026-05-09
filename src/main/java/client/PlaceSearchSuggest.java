package client;

import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;

/**
 * Debounced place search for editor UIs: calls Photon (OpenStreetMap-derived API) with query variants
 * (e.g. appending {@code ", Israel"}) and parses GeoJSON features into {@link Pick} rows (label + lat/lon).
 * Used before {@link CityImageFetcher} downloads a map tile for the chosen coordinates.
 */
public final class PlaceSearchSuggest {

    private static final String UA = "GCM-CourseProject/1.0 (university; contact: local-dev)";
    private static final HttpClient HTTP = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(12))
            .followRedirects(HttpClient.Redirect.NORMAL)
            .build();

    private static final Pattern COORD = Pattern.compile(
            "\"coordinates\"\\s*:\\s*\\[\\s*([-0-9.Ee+]+)\\s*,\\s*([-0-9.Ee+]+)\\s*\\]");
    private static final Pattern TYPE_FEATURE = Pattern.compile("\"type\"\\s*:\\s*\"Feature\"");

    private PlaceSearchSuggest() {}

    public record Pick(String label, double lat, double lon) {
        @Override
        public String toString() {
            return label;
        }
    }

    /**
     * @param query free text (e.g. partial city name); min 2 chars recommended
     */
    public static List<Pick> search(String query, int limit) {
        if (query == null || query.isBlank() || query.trim().length() < 2) {
            return List.of();
        }
        LinkedHashSet<String> tries = expandQueries(query.trim());
        List<Pick> out = new ArrayList<>();
        for (String q : tries) {
            if (out.size() >= limit) break;
            for (Pick p : searchPhotonOnce(q, limit)) {
                if (duplicate(out, p)) continue;
                out.add(p);
                if (out.size() >= limit) break;
            }
        }
        return out;
    }

    private static boolean duplicate(List<Pick> out, Pick p) {
        for (Pick x : out) {
            if (Math.abs(x.lat() - p.lat()) < 1e-4 && Math.abs(x.lon() - p.lon()) < 1e-4) {
                return true;
            }
        }
        return false;
    }

    static LinkedHashSet<String> expandQueries(String trimmed) {
        LinkedHashSet<String> set = new LinkedHashSet<>();
        String c = trimmed.toLowerCase().replaceAll("\\s+", "");
        // Prefer corrected / disambiguated queries *before* the raw typo — e.g. "Cesarea" alone
        // fuzzy-matches "Cesana Torinese" in Italy, while "Caesarea, Israel" finds the right place.
        if (c.equals("cesarea") || c.equals("ceasarea")) {
            set.add("Caesarea, Israel");
            set.add("Caesarea Israel");
            set.add("Caesarea");
        }
        set.add(trimmed);
        if (!trimmed.contains(",")) {
            set.add(trimmed + ", Israel");
        }
        return set;
    }

    private static List<Pick> searchPhotonOnce(String q, int limit) {
        try {
            String enc = URLEncoder.encode(q, StandardCharsets.UTF_8);
            String url = "https://photon.komoot.io/api/?q=" + enc + "&limit=" + Math.clamp(limit, 1, 15) + "&lang=en";
            HttpRequest req = HttpRequest.newBuilder(URI.create(url))
                    .timeout(Duration.ofSeconds(15))
                    .header("User-Agent", UA)
                    .header("Accept", "application/json")
                    .GET()
                    .build();
            HttpResponse<String> resp =
                    HTTP.send(req, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            if (resp.statusCode() != 200 || resp.body() == null) {
                return List.of();
            }
            return parseFeatures(resp.body(), limit);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return List.of();
        } catch (IOException e) {
            return List.of();
        }
    }

    static List<Pick> parseFeatures(String body, int limit) {
        List<Pick> out = new ArrayList<>();
        Matcher fm = TYPE_FEATURE.matcher(body);
        List<Integer> featureStarts = new ArrayList<>();
        while (fm.find()) {
            featureStarts.add(fm.start());
        }
        for (int i = 0; i < featureStarts.size() && out.size() < limit; i++) {
            int start = featureStarts.get(i);
            int end = (i + 1 < featureStarts.size()) ? featureStarts.get(i + 1) : body.length();
            String chunk = body.substring(start, Math.min(end, start + 12000));
            // Only read coordinates from "geometry" — avoids stray arrays in properties (e.g. extent).
            int geomAt = chunk.indexOf("\"geometry\"");
            String coordSource = geomAt >= 0
                    ? chunk.substring(geomAt, Math.min(geomAt + 2500, chunk.length()))
                    : chunk;
            Matcher cm = COORD.matcher(coordSource);
            if (!cm.find()) {
                continue;
            }
            double lon = Double.parseDouble(cm.group(1));
            double lat = Double.parseDouble(cm.group(2));
            Matcher pm = Pattern.compile("\"properties\"\\s*:\\s*\\{([^}]*)\\}")
                    .matcher(chunk);
            String props = pm.find() ? pm.group(1) : "";
            String label = buildLabel(props);
            if (label.isBlank()) {
                label = String.format("%.4f°N, %.4f°E", lat, lon);
            }
            out.add(new Pick(label, lat, lon));
        }
        return out;
    }

    private static String buildLabel(String props) {
        List<String> parts = new ArrayList<>();
        addProp(parts, props, "name");
        addProp(parts, props, "street");
        addProp(parts, props, "district");
        addProp(parts, props, "locality");
        addProp(parts, props, "city");
        addProp(parts, props, "state");
        addProp(parts, props, "country");
        return String.join(", ", parts.stream().distinct().filter(s -> !s.isBlank()).toList());
    }

    private static void addProp(List<String> parts, String props, String key) {
        Matcher m = Pattern.compile("\"" + Pattern.quote(key) + "\"\\s*:\\s*\"([^\"]*)\"").matcher(props);
        if (m.find()) {
            String v = m.group(1).trim();
            if (!v.isBlank()) {
                parts.add(v);
            }
        }
    }
}
