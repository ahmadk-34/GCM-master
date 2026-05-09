package common;

/**
 * Catalog search scope for lecturer requirements: city-only, POI-only, or combined.
 */
public enum SearchMode {
    CITY,
    POI,
    BOTH;

    public static SearchMode fromWire(String s) {
        if (s == null || s.isBlank()) {
            return BOTH;
        }
        String u = s.trim().toUpperCase();
        if ("CITY".equals(u)) {
            return CITY;
        }
        if ("POI".equals(u) || "POINTOFINTEREST".equals(u) || "POINT_OF_INTEREST".equals(u)) {
            return POI;
        }
        return BOTH;
    }
}
