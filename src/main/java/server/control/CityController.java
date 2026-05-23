package server.control;

import common.City;
import common.CityMap;
import common.PendingCityDeletionDTO;
import common.PendingMapDeletionDTO;
import server.CityRepository;
import server.NotificationRepository;
import server.PurchaseRepository;
import server.UserRepository;

import java.util.List;

/**
 * City/map lifecycle: create and update cities, add/update maps, thumbnails, center geo, catalog visibility,
 * pending deletion workflows, and version snapshot fields used when submitting for approval.
 */
public class CityController {

    private final CityRepository repo;
    private final NotificationRepository notifRepo = new NotificationRepository();
    private final PurchaseRepository purchaseRepo = new PurchaseRepository();
    private final UserRepository userRepo = new UserRepository();

    public CityController() {
        this.repo = new CityRepository();
    }

    public CityController(CityRepository repo) {
        this.repo = repo;
    }

    public List<City> getAllCities() {
        return repo.getAllCities();
    }

    public List<City> getCatalog() {
        return repo.getCatalog();
    }

    public List<CityMap> getMapsByCity(int cityId) {
        return repo.getMapsByCity(cityId);
    }

    public CityMap getMapWithImage(int mapId) {
        return repo.getMapWithImage(mapId);
    }

    public Integer getCityIdForMap(int mapId) {
        return repo.getCityIdForMap(mapId);
    }

    public int createCity(String name, String description, double oneTimePrice, double subscriptionPrice,
                          byte[] heroImageData) {
        return createCity(name, description, oneTimePrice, subscriptionPrice, heroImageData,
                null, null, null, null, null);
    }

    public int createCity(String name, String description, double oneTimePrice, double subscriptionPrice,
                          byte[] heroImageData,
                          String firstMapDescription, byte[] firstMapImageData,
                          Double firstMapCenterLat, Double firstMapCenterLon, Integer firstMapZoom) {
        return repo.createCity(name, description, oneTimePrice, subscriptionPrice, heroImageData,
                firstMapDescription, firstMapImageData, firstMapCenterLat, firstMapCenterLon, firstMapZoom);
    }

    public City getCityById(int cityId) {
        return repo.getCityById(cityId);
    }

    /** @return primary key or {@code null} — used for idempotent catalog bootstrap. */
    public Integer findCityIdByName(String name) {
        return repo.findIdByName(name);
    }

    public void updateCity(int cityId, String name, String description) {
        repo.updateCity(cityId, name, description);
    }

    public void updateCityOneTimePrice(int cityId, double newPrice) {
        repo.updateCityOneTimePrice(cityId, newPrice);
    }

    public int addMap(int cityId, String description, byte[] imageData) {
        return addMap(cityId, description, imageData, null, null, null);
    }

    public int addMap(int cityId, String description, byte[] imageData,
                      Double centerLatitude, Double centerLongitude, Integer mapZoom) {
        return repo.addMap(cityId, description, imageData, centerLatitude, centerLongitude, mapZoom);
    }

    public void updateMap(int mapId, String description, byte[] imageData) {
        repo.updateMap(mapId, description, imageData);
    }

    /**
     * §2 — When the external cartography system publishes a new city basemap, GCM is notified so editors
     * can replace the raster and re-align POIs. This operation simulates that signal (e.g. after an API
     * bridge, email handoff, or file drop) by creating in-app notifications for all editorial roles.
     */
    public void notifyExternalMapUpdate(int cityId, int mapId, String note) {
        Integer mapCityId = repo.getCityIdForMap(mapId);
        if (mapCityId == null) throw new IllegalArgumentException("Map not found");
        if (mapCityId != cityId) throw new IllegalArgumentException("Map does not belong to this city");
        City city = repo.getCityById(cityId);
        CityMap map = repo.getMapWithImage(mapId);
        String cityName = city != null && city.getName() != null ? city.getName() : "city " + cityId;
        String mapDesc = (map != null && map.getDescription() != null && !map.getDescription().isBlank())
                ? map.getDescription() : "map " + mapId;
        StringBuilder body = new StringBuilder();
        body.append("External cartography system: updated basemap available for \"")
                .append(mapDesc).append("\" (").append(cityName).append("). ")
                .append("Review POI coordinates and upload the new map image via Edit map if needed.");
        if (note != null && !note.isBlank()) {
            body.append(" Note: ").append(note.trim());
        }
        String msg = body.toString();
        for (int uid : userRepo.findUserIdsByRoles("CONTENT_EMPLOYEE", "CONTENT_MANAGER", "COMPANY_MANAGER")) {
            notifRepo.createNotification(uid, msg, "EXTERNAL_MAP_REVISION", "MAP", mapId);
        }
    }

    public void setPendingPrices(int cityId, double oneTimePrice, double subscriptionPrice) {
        repo.setPendingPrices(cityId, oneTimePrice, subscriptionPrice);
        City c = repo.getCityById(cityId);
        if (c == null) return;
        String msg = "Approve new list prices for \"" + c.getName() + "\" (pending company approval).";
        for (int uid : userRepo.findUserIdsByRoles("COMPANY_MANAGER")) {
            notifRepo.createNotification(uid, msg, "PENDING_PRICE_APPROVAL", "CITY", cityId);
        }
    }

    public void approvePrice(int cityId) {
        repo.approvePrice(cityId);
        notifRepo.markReadByTypeAndRef("PENDING_PRICE_APPROVAL", "CITY", cityId);
        City c = repo.getCityById(cityId);
        if (c == null) return;
        String body = "Updated prices for \"" + c.getName() + "\" are now in effect.";
        for (int uid : purchaseRepo.findActivePurchaserUserIds(cityId)) {
            notifRepo.createNotification(uid, body, "PRICE_CHANGE", "CITY", cityId);
        }
    }

    public void rejectPendingPrice(int cityId) {
        repo.rejectPendingPrice(cityId);
        notifRepo.markReadByTypeAndRef("PENDING_PRICE_APPROVAL", "CITY", cityId);
    }

    public List<City> getCitiesWithPendingPrices() {
        return repo.getCitiesWithPendingPrices();
    }

    public void setCityHiddenFromCustomers(int cityId, boolean hidden) {
        repo.setCityHiddenFromCustomers(cityId, hidden);
    }

    public void setMapHiddenFromCustomers(int mapId, boolean hidden) {
        repo.setMapHiddenFromCustomers(mapId, hidden);
    }

    public int requestMapDeletion(int mapId, int userId) {
        return repo.requestMapDeletion(mapId, userId);
    }

    public List<PendingMapDeletionDTO> getPendingMapDeletions() {
        return repo.getPendingMapDeletions();
    }

    public void approveMapDeletion(int pendingId) {
        repo.approveMapDeletion(pendingId);
    }

    public void rejectMapDeletion(int pendingId) {
        repo.rejectMapDeletion(pendingId);
    }

    public int requestCityDeletion(int cityId, int userId) {
        return repo.requestCityDeletion(cityId, userId);
    }

    public List<PendingCityDeletionDTO> getPendingCityDeletions() {
        return repo.getPendingCityDeletions();
    }

    public void approveCityDeletion(int pendingId) {
        repo.approveCityDeletion(pendingId);
    }

    public void rejectCityDeletion(int pendingId) {
        repo.rejectCityDeletion(pendingId);
    }

    public boolean cityHasPendingDeletion(int cityId) {
        return repo.cityHasPendingDeletion(cityId);
    }
}
