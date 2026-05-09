package server.control;

import common.City;
import common.CitySearchHit;
import common.SearchMode;
import server.SearchRepository;

import java.util.List;

/**
 * Catalog search: delegates to {@link server.SearchRepository} for full-text style matching; empty query returns
 * the same rows as approved-city browse with map blurbs attached.
 */
public class SearchController {

    private final SearchRepository repo = new SearchRepository();
    private final CityController cityCtrl;

    public SearchController(CityController cityCtrl) {
        this.cityCtrl = cityCtrl;
    }

    /**
     * Full-text search; blank query returns every published catalog city (same as browse), with map descriptions.
     */
    public List<CitySearchHit> search(String query, SearchMode mode) {
        if (query == null || query.isBlank()) {
            return repo.attachMapDescriptions(cityCtrl.getCatalog());
        }
        return repo.search(query.trim(), mode != null ? mode : SearchMode.BOTH);
    }

    /** §6 — same summary as search results: counts + textual map descriptions. */
    public List<CitySearchHit> enrichCatalog(List<City> catalogCities) {
        if (catalogCities == null || catalogCities.isEmpty()) return List.of();
        return repo.attachMapDescriptions(catalogCities);
    }
}
