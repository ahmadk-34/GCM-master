package common;

import java.io.Serial;
import java.io.Serializable;
import java.util.List;

/**
 * §6 — City as shown in catalog/search: summary counts plus textual descriptions of map sheets.
 */
public class CitySearchHit implements Serializable {

    @Serial private static final long serialVersionUID = 1L;

    private final City city;
    private final List<String> mapDescriptions;

    public CitySearchHit(City city, List<String> mapDescriptions) {
        this.city = city;
        this.mapDescriptions = mapDescriptions != null
                ? List.copyOf(mapDescriptions)
                : List.of();
    }

    public City getCity() {
        return city;
    }

    public List<String> getMapDescriptions() {
        return mapDescriptions;
    }

    /** Numbered list for catalog/search cards (§6). */
    public String formatMapSheetsForDisplay() {
        if (mapDescriptions.isEmpty()) return "";
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < mapDescriptions.size(); i++) {
            if (i > 0) sb.append('\n');
            sb.append(i + 1).append(". ").append(mapDescriptions.get(i));
        }
        return sb.toString();
    }
}
