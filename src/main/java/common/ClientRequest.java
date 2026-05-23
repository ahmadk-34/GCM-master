package common;

import java.io.Serial;
import java.io.Serializable;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Generic request object sent from client to server over OCSF.
 * Uses a {@code Map<String, Object>} for parameters so it scales
 * to any number of message types without adding new fields.
 */
public class ClientRequest implements Serializable {

    @Serial
    private static final long serialVersionUID = 2L;

    private final MessageType type;
    private final Map<String, Object> params;

    public ClientRequest(MessageType type, Map<String, Object> params) {
        this.type = type;
        this.params = (params != null) ? params : new HashMap<>();
    }

    /* ── generic param access ── */

    public MessageType getType() { return type; }

    @SuppressWarnings("unchecked")
    public <T> T get(String key) { return (T) params.get(key); }

    public String getString(String key)  { return get(key); }
    public Integer getInt(String key)    { Object v = params.get(key); return v == null ? null : ((Number) v).intValue(); }
    public Double getDouble(String key)  { Object v = params.get(key); return v == null ? null : ((Number) v).doubleValue(); }
    public Long getLong(String key)      { Object v = params.get(key); return v == null ? null : ((Number) v).longValue(); }

    /* ── backward-compatible getters ── */

    public Integer getCityId()    { return getInt("cityId"); }
    public Double getNewPrice()   { return getDouble("newPrice"); }
    public String getEmail()      { return getString("email"); }
    public String getPassword()   { return getString("password"); }

    /* ══════════════════════════════════════════════════════
       Static factory methods – one per use-case
       ══════════════════════════════════════════════════════ */

    private static ClientRequest of(MessageType t, Object... kvPairs) {
        Map<String, Object> m = new HashMap<>();
        for (int i = 0; i < kvPairs.length; i += 2) {
            m.put((String) kvPairs[i], kvPairs[i + 1]);
        }
        return new ClientRequest(t, m);
    }

    // ── Auth ──
    public static ClientRequest login(String email, String password) {
        return of(MessageType.LOGIN, "email", email, "password", password);
    }

    public static ClientRequest logout(int userId) {
        return of(MessageType.LOGOUT, "userId", userId);
    }

    public static ClientRequest registerCustomer(String username, String password,
                                                  String firstName, String lastName,
                                                  String email, String phone,
                                                  String paymentTerms) {
        return of(MessageType.REGISTER_CUSTOMER,
                "username", username, "password", password,
                "firstName", firstName, "lastName", lastName,
                "email", email, "phone", phone,
                "paymentTerms", paymentTerms);
    }

    public static ClientRequest getMyProfile() {
        return of(MessageType.GET_MY_PROFILE);
    }

    public static ClientRequest updateMyProfile(String firstName, String lastName,
                                                String email, String phone, String paymentTerms) {
        return of(MessageType.UPDATE_MY_PROFILE,
                "firstName", firstName, "lastName", lastName,
                "email", email, "phone", phone, "paymentTerms", paymentTerms);
    }

    public static ClientRequest changeMyPassword(String currentPassword, String newPassword) {
        return of(MessageType.CHANGE_MY_PASSWORD,
                "currentPassword", currentPassword,
                "newPassword", newPassword);
    }

    // ── City ──
    public static ClientRequest getCities() {
        return of(MessageType.GET_CITIES);
    }

    public static ClientRequest getCity(int cityId) {
        return of(MessageType.GET_CITY, "cityId", cityId);
    }

    public static ClientRequest createCity(String name, String description,
                                          double oneTimePrice, double subscriptionPrice,
                                          byte[] heroImageData) {
        return createCity(name, description, oneTimePrice, subscriptionPrice, heroImageData,
                null, null, null, null, null);
    }

    /**
     * Create draft city and optionally the first map sheet in one server transaction
     * ({@code firstMapDescription} + {@code firstMapImageData} both required to add a map).
     */
    public static ClientRequest createCity(String name, String description,
                                          double oneTimePrice, double subscriptionPrice,
                                          byte[] heroImageData,
                                          String firstMapDescription, byte[] firstMapImageData,
                                          Double firstMapCenterLat, Double firstMapCenterLon, Integer firstMapZoom) {
        Map<String, Object> m = new HashMap<>();
        m.put("name", name);
        m.put("description", description);
        m.put("oneTimePrice", oneTimePrice);
        m.put("subscriptionPrice", subscriptionPrice);
        m.put("heroImageData", heroImageData);
        if (firstMapDescription != null && !firstMapDescription.isBlank()) {
            m.put("firstMapDescription", firstMapDescription.trim());
        }
        if (firstMapImageData != null && firstMapImageData.length > 0) {
            m.put("firstMapImageData", firstMapImageData);
        }
        if (firstMapCenterLat != null) {
            m.put("firstMapCenterLatitude", firstMapCenterLat);
        }
        if (firstMapCenterLon != null) {
            m.put("firstMapCenterLongitude", firstMapCenterLon);
        }
        if (firstMapZoom != null) {
            m.put("firstMapZoom", firstMapZoom);
        }
        return new ClientRequest(MessageType.CREATE_CITY, m);
    }

    public static ClientRequest updateCity(int cityId, String name, String description) {
        return of(MessageType.UPDATE_CITY, "cityId", cityId, "name", name, "description", description);
    }

    // ── Map ──
    public static ClientRequest getMapsByCity(int cityId) {
        return of(MessageType.GET_MAPS_BY_CITY, "cityId", cityId);
    }

    public static ClientRequest addMap(int cityId, String description, byte[] imageData) {
        return addMap(cityId, description, imageData, null, null, null);
    }

    /** Optional center / zoom (e.g. from OSM fetch) enable “Open in OpenStreetMap” in the map viewer. */
    public static ClientRequest addMap(int cityId, String description, byte[] imageData,
                                       Double centerLatitude, Double centerLongitude, Integer mapZoom) {
        Map<String, Object> m = new HashMap<>();
        m.put("cityId", cityId);
        m.put("description", description);
        m.put("imageData", imageData);
        if (centerLatitude != null) m.put("centerLatitude", centerLatitude);
        if (centerLongitude != null) m.put("centerLongitude", centerLongitude);
        if (mapZoom != null) m.put("mapZoom", mapZoom);
        return new ClientRequest(MessageType.ADD_MAP, m);
    }

    public static ClientRequest updateMap(int mapId, String description, byte[] imageData) {
        return of(MessageType.UPDATE_MAP, "mapId", mapId, "description", description, "imageData", imageData);
    }

    public static ClientRequest notifyExternalMapUpdate(int cityId, int mapId, String note) {
        return of(MessageType.NOTIFY_EXTERNAL_MAP_UPDATE, "cityId", cityId, "mapId", mapId, "note", note);
    }

    // ── POI ──
    public static ClientRequest getPoisByMap(int mapId) {
        return of(MessageType.GET_POIS_BY_MAP, "mapId", mapId);
    }

    public static ClientRequest getPoisByCity(int cityId) {
        return of(MessageType.GET_POIS_BY_CITY, "cityId", cityId);
    }

    public static ClientRequest addPoi(int mapId, String name, double x, double y,
                                        int categoryId, String description,
                                        String accessibility, byte[] imageData) {
        return of(MessageType.ADD_POI, "mapId", mapId, "name", name,
                "x", x, "y", y, "categoryId", categoryId,
                "description", description, "accessibility", accessibility,
                "imageData", imageData);
    }

    public static ClientRequest updatePoi(int poiId, String name, double x, double y,
                                           int categoryId, String description,
                                           String accessibility, byte[] imageData) {
        return of(MessageType.UPDATE_POI, "poiId", poiId, "name", name,
                "x", x, "y", y, "categoryId", categoryId,
                "description", description, "accessibility", accessibility,
                "imageData", imageData);
    }

    public static ClientRequest deletePoi(int poiId) {
        return of(MessageType.DELETE_POI, "poiId", poiId);
    }

    public static ClientRequest getPoiPlacesByCity(int cityId) {
        return of(MessageType.GET_POI_PLACES_BY_CITY, "cityId", cityId);
    }

    public static ClientRequest addPoiPlacement(int poiPlaceId, int mapId, double x, double y) {
        return of(MessageType.ADD_POI_PLACEMENT,
                "poiPlaceId", poiPlaceId, "mapId", mapId, "x", x, "y", y);
    }

    // ── Category ──
    public static ClientRequest getCategories() {
        return of(MessageType.GET_CATEGORIES);
    }

    public static ClientRequest addCategory(String name) {
        return of(MessageType.ADD_CATEGORY, "name", name);
    }

    // ── Tour ──
    public static ClientRequest getToursByCity(int cityId) {
        return of(MessageType.GET_TOURS_BY_CITY, "cityId", cityId);
    }

    public static ClientRequest addTour(int cityId, String description,
                                         List<TourStop> stops) {
        return of(MessageType.ADD_TOUR, "cityId", cityId,
                "description", description, "stops", (Serializable) stops);
    }

    public static ClientRequest updateTour(int tourId, String description,
                                            List<TourStop> stops) {
        return of(MessageType.UPDATE_TOUR, "tourId", tourId,
                "description", description, "stops", (Serializable) stops);
    }

    public static ClientRequest deleteTour(int tourId) {
        return of(MessageType.DELETE_TOUR, "tourId", tourId);
    }

    // ── Version ──
    public static ClientRequest getPendingVersions() {
        return of(MessageType.GET_PENDING_VERSIONS);
    }

    public static ClientRequest submitVersion(int cityId) {
        return of(MessageType.SUBMIT_VERSION, "cityId", cityId);
    }

    public static ClientRequest approveVersion(int versionId, int approvedBy) {
        return of(MessageType.APPROVE_VERSION, "versionId", versionId, "approvedBy", approvedBy);
    }

    public static ClientRequest rejectVersion(int versionId, String reason) {
        return of(MessageType.REJECT_VERSION, "versionId", versionId, "reason", reason);
    }

    public static ClientRequest getVersionDetail(int versionId) {
        return of(MessageType.GET_VERSION_DETAIL, "versionId", versionId);
    }

    public static ClientRequest requestMapDelete(int mapId) {
        return of(MessageType.REQUEST_MAP_DELETE, "mapId", mapId);
    }

    public static ClientRequest getPendingMapDeletions() {
        return of(MessageType.GET_PENDING_MAP_DELETIONS);
    }

    public static ClientRequest approveMapDeletion(int pendingId) {
        return of(MessageType.APPROVE_MAP_DELETION, "pendingId", pendingId);
    }

    public static ClientRequest rejectMapDeletion(int pendingId) {
        return of(MessageType.REJECT_MAP_DELETION, "pendingId", pendingId);
    }

    public static ClientRequest requestCityDelete(int cityId) {
        return of(MessageType.REQUEST_CITY_DELETE, "cityId", cityId);
    }

    public static ClientRequest getPendingCityDeletions() {
        return of(MessageType.GET_PENDING_CITY_DELETIONS);
    }

    public static ClientRequest approveCityDeletion(int pendingId) {
        return of(MessageType.APPROVE_CITY_DELETION, "pendingId", pendingId);
    }

    public static ClientRequest rejectCityDeletion(int pendingId) {
        return of(MessageType.REJECT_CITY_DELETION, "pendingId", pendingId);
    }

    public static ClientRequest setCityCustomerVisibility(int cityId, boolean hidden) {
        return of(MessageType.SET_CITY_CUSTOMER_VISIBILITY, "cityId", cityId, "hidden", hidden);
    }

    public static ClientRequest setMapCustomerVisibility(int mapId, boolean hidden) {
        return of(MessageType.SET_MAP_CUSTOMER_VISIBILITY, "mapId", mapId, "hidden", hidden);
    }

    public static ClientRequest countOpenServiceRequests() {
        return of(MessageType.COUNT_OPEN_SERVICE_REQUESTS);
    }

    // ── Catalog & Search ──
    public static ClientRequest browseCatalog() {
        return of(MessageType.BROWSE_CATALOG);
    }

    public static ClientRequest search(String query) {
        return search(query, "BOTH");
    }

    /** @param searchMode wire value: CITY, POI, or BOTH */
    public static ClientRequest search(String query, String searchMode) {
        return of(MessageType.SEARCH, "query", query,
                "searchMode", searchMode != null ? searchMode : "BOTH");
    }

    // ── Purchase ──
    public static ClientRequest purchaseOneTime(int userId, int cityId) {
        return of(MessageType.PURCHASE_ONE_TIME, "userId", userId, "cityId", cityId);
    }

    public static ClientRequest purchaseSubscription(int userId, int cityId, int months) {
        return of(MessageType.PURCHASE_SUBSCRIPTION, "userId", userId, "cityId", cityId, "months", months);
    }

    public static ClientRequest renewSubscription(int purchaseId) {
        return of(MessageType.RENEW_SUBSCRIPTION, "purchaseId", purchaseId);
    }

    public static ClientRequest cancelSubscription(int purchaseId) {
        return of(MessageType.CANCEL_SUBSCRIPTION, "purchaseId", purchaseId);
    }

    public static ClientRequest getPurchaseHistory(int userId) {
        return of(MessageType.GET_PURCHASE_HISTORY, "userId", userId);
    }

    public static ClientRequest getMyPurchases(int userId) {
        return of(MessageType.GET_MY_PURCHASES, "userId", userId);
    }

    // ── Download / View ──
    public static ClientRequest downloadMap(int userId, int mapId) {
        return of(MessageType.DOWNLOAD_MAP, "userId", userId, "mapId", mapId);
    }

    public static ClientRequest downloadVisitList(int userId, int mapId) {
        return of(MessageType.DOWNLOAD_VISIT_LIST, "userId", userId, "mapId", mapId);
    }

    public static ClientRequest viewMap(int userId, int mapId) {
        return of(MessageType.VIEW_MAP, "userId", userId, "mapId", mapId);
    }

    // ── Price ──
    public static ClientRequest updateCityPrice(int cityId, double newPrice) {
        return of(MessageType.UPDATE_CITY_PRICE, "cityId", cityId, "newPrice", newPrice);
    }

    public static ClientRequest setPrices(int cityId, double oneTimePrice, double subscriptionPrice) {
        return of(MessageType.SET_PRICES, "cityId", cityId,
                "oneTimePrice", oneTimePrice, "subscriptionPrice", subscriptionPrice);
    }

    public static ClientRequest approvePrice(int cityId, int approvedBy) {
        return of(MessageType.APPROVE_PRICE, "cityId", cityId, "approvedBy", approvedBy);
    }

    public static ClientRequest rejectPendingPrice(int cityId, int rejectedBy) {
        return of(MessageType.REJECT_PENDING_PRICE, "cityId", cityId, "rejectedBy", rejectedBy);
    }

    public static ClientRequest getPendingPrices() {
        return of(MessageType.GET_PENDING_PRICES);
    }

    // ── Customer Service ──
    public static ClientRequest botChat(int userId, String message, String lastTopic) {
        return of(MessageType.BOT_CHAT, "userId", userId,
                "message", message, "lastTopic", lastTopic != null ? lastTopic : "");
    }

    public static ClientRequest submitServiceRequest(int userId, String subject, String message) {
        return of(MessageType.SUBMIT_REQUEST, "userId", userId,
                "subject", subject, "message", message);
    }

    public static ClientRequest getMyRequests(int userId) {
        return of(MessageType.GET_MY_REQUESTS, "userId", userId);
    }

    public static ClientRequest getAllRequests() {
        return of(MessageType.GET_ALL_REQUESTS);
    }

    public static ClientRequest respondToRequest(int requestId, String response, int employeeId) {
        return of(MessageType.RESPOND_TO_REQUEST, "requestId", requestId,
                "response", response, "employeeId", employeeId);
    }

    // ── Reports ──
    public static ClientRequest getActivityReport(Integer cityId, String fromDate, String toDate) {
        return of(MessageType.GET_ACTIVITY_REPORT,
                "cityId", cityId, "fromDate", fromDate, "toDate", toDate);
    }

    public static ClientRequest getDailyStats() {
        return of(MessageType.GET_DAILY_STATS);
    }

    // ── User Management ──
    public static ClientRequest getAllUsers() {
        return of(MessageType.GET_ALL_USERS);
    }

    public static ClientRequest getUser(int userId) {
        return of(MessageType.GET_USER, "userId", userId);
    }

    public static ClientRequest updateUser(int userId, String firstName, String lastName,
                                            String email, String phone, String role) {
        return of(MessageType.UPDATE_USER, "userId", userId,
                "firstName", firstName, "lastName", lastName,
                "email", email, "phone", phone, "role", role);
    }

    public static ClientRequest addUser(String username, String password, String firstName,
                                         String lastName, String email, String phone,
                                         String role, String employeeId) {
        return of(MessageType.ADD_USER,
                "username", username, "password", password,
                "firstName", firstName, "lastName", lastName,
                "email", email, "phone", phone,
                "role", role, "employeeId", employeeId);
    }

    public static ClientRequest checkAccess(int userId, int cityId) {
        return of(MessageType.CHECK_ACCESS, "userId", userId, "cityId", cityId);
    }

    // ── Notifications ──
    public static ClientRequest getNotifications(int userId) {
        return of(MessageType.GET_NOTIFICATIONS, "userId", userId);
    }

    public static ClientRequest markNotificationRead(int notificationId) {
        return of(MessageType.MARK_NOTIFICATION_READ, "notificationId", notificationId);
    }

    public static ClientRequest markNotificationsRead(int userId, List<Integer> notificationIds) {
        return of(MessageType.MARK_NOTIFICATIONS_READ, "userId", userId, "notificationIds", notificationIds);
    }

    public static ClientRequest runDailyMaintenance() {
        return of(MessageType.RUN_DAILY_MAINTENANCE);
    }
}
