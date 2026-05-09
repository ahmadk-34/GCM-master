package server.control;

import common.Category;
import common.PoiPlaceSummary;
import common.PointOfInterest;
import server.POIRepository;
import server.CategoryRepository;

import java.util.List;

/**
 * Points of interest and categories: list by map or city, CRUD POIs, manage shared {@code PoiPlace} records used across maps.
 */
public class POIController {

    private final POIRepository poiRepo = new POIRepository();
    private final CategoryRepository catRepo = new CategoryRepository();

    public List<PointOfInterest> getPoisByMap(int mapId) {
        return poiRepo.getByMap(mapId);
    }

    public List<PointOfInterest> getPoisByCity(int cityId) {
        return poiRepo.getByCity(cityId);
    }

    public int addPoi(int mapId, String name, double x, double y,
                      int categoryId, String description, String accessibility, byte[] imageData) {
        return poiRepo.addPoi(mapId, name, x, y, categoryId, description, accessibility, imageData);
    }

    public List<PoiPlaceSummary> getPoiPlacesByCity(int cityId) {
        return poiRepo.getPlacesByCity(cityId);
    }

    public int addPoiPlacement(int poiPlaceId, int mapId, double x, double y) {
        return poiRepo.addPoiPlacement(poiPlaceId, mapId, x, y);
    }

    public void updatePoi(int poiId, String name, double x, double y,
                          int categoryId, String description, String accessibility, byte[] imageData) {
        poiRepo.updatePoi(poiId, name, x, y, categoryId, description, accessibility, imageData);
    }

    public void deletePoi(int poiId) {
        poiRepo.deletePoi(poiId);
    }

    public List<Category> getCategories() {
        return catRepo.getAll();
    }

    public int addCategory(String name) {
        return catRepo.addCategory(name);
    }
}
