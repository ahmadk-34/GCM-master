package server;

import common.*;
import ocsf.server.AbstractServer;
import server.PurchaseRepository.DownloadSlotResult;
import ocsf.server.ConnectionToClient;
import server.control.*;

import java.io.IOException;
import java.io.Serializable;
import java.util.List;

/**
 * TCP server: for each connected client, reads a {@link ClientRequest}, switches on {@link MessageType},
 * invokes the right {@link server.control} controller, and sends back a {@link ServerResponse}.
 * <p>
 * Design: keep transport DTOs in {@code common}, persistence in {@code *Repository}, and business rules in
 * controllers; add features with new {@code case} branches and small helpers (e.g. {@link server.report.ManagedReports})
 * rather than bloating this class.
 */
public class GCMServer extends AbstractServer {

    // ── Controllers ──
    private final AuthController             authCtrl     = new AuthController();
    private final CityController             cityCtrl     = new CityController();
    private final POIController              poiCtrl      = new POIController();
    private final TourController             tourCtrl     = new TourController();
    private final VersionController          versionCtrl  = new VersionController();
    private final PurchaseController         purchaseCtrl = new PurchaseController();
    private final SearchController           searchCtrl   = new SearchController(cityCtrl);
    private final ReportController           reportCtrl   = new ReportController();
    private final CustomerServiceController  serviceCtrl  = new CustomerServiceController();
    private final NotificationController     notifCtrl    = new NotificationController();
    private final UserManagementController   userCtrl     = new UserManagementController();

    // ── Statistics helper ──
    private final StatisticsRepository statsRepo = new StatisticsRepository();
    private final CustomerRepository   customerRepo = new CustomerRepository();

    public GCMServer(int port) {
        super(port);
    }

    public AuthController getAuthController() { return authCtrl; }

    /**
     * Ensures six European demo cities exist in the DB using the same controllers as wire requests,
     * then publishes them through the version-approval flow so customers see them in search/catalog.
     */
    public void bootstrapEuropeanCatalog() {
        EuropeanCitiesBootstrap.run(cityCtrl, poiCtrl, tourCtrl, versionCtrl);
    }

    // ── Authorization helpers ──

    private boolean requireAuth(ConnectionToClient client, MessageType type) {
        String role = authCtrl.getRoleForClient(client);
        if (role == null) {
            safeSend(client, ServerResponse.error(type, "You must be logged in"));
            return false;
        }
        return true;
    }

    private boolean requireRole(ConnectionToClient client, MessageType type, String... allowed) {
        String role = authCtrl.getRoleForClient(client);
        if (role == null) {
            safeSend(client, ServerResponse.error(type, "You must be logged in"));
            return false;
        }
        for (String r : allowed) {
            if (r.equals(role)) return true;
        }
        safeSend(client, ServerResponse.error(type, "Access denied: insufficient permissions"));
        return false;
    }

    private static final String CUSTOMER          = "CUSTOMER";
    private static final String CONTENT_EMPLOYEE  = "CONTENT_EMPLOYEE";
    private static final String CONTENT_MANAGER   = "CONTENT_MANAGER";
    private static final String COMPANY_MANAGER   = "COMPANY_MANAGER";

    /**
     * §6 — Customers may only load a city's maps/POIs/tours after purchase.
     * Employees and managers are not restricted here.
     */
    private boolean denyCustomerWithoutCityPurchase(ConnectionToClient client, MessageType type, int cityId) {
        String role = authCtrl.getRoleForClient(client);
        if (!CUSTOMER.equals(role)) return false;
        Integer uid = authCtrl.getUserIdForClient(client);
        if (uid == null) {
            safeSend(client, ServerResponse.error(type, "You must be logged in"));
            return true;
        }
        if (!purchaseCtrl.hasAccess(uid, cityId)) {
            safeSend(client, ServerResponse.error(type,
                    "Purchase required to access this city's maps and content"));
            return true;
        }
        return false;
    }

    /**
     * §3 — Customers may only view or buy approved (published) city versions. Editors always see current draft.
     */
    private boolean denyCustomerUnapprovedCity(ConnectionToClient client, MessageType type, int cityId) {
        String role = authCtrl.getRoleForClient(client);
        if (!CUSTOMER.equals(role)) return false;
        City city = cityCtrl.getCityById(cityId);
        if (city == null) {
            safeSend(client, ServerResponse.error(type, "City not found"));
            return true;
        }
        if (!city.isApproved()) {
            safeSend(client, ServerResponse.error(type,
                    "This city is not yet approved for customers. Published cities appear in the catalog."));
            return true;
        }
        if (city.isHiddenFromCustomers()) {
            safeSend(client, ServerResponse.error(type,
                    "This city is temporarily unavailable to customers."));
            return true;
        }
        return false;
    }

    @Override
    protected void handleMessageFromClient(Object msg, ConnectionToClient client) {
        if (!(msg instanceof ClientRequest req)) {
            safeSend(client, ServerResponse.error(null, "Unknown message type"));
            return;
        }

        MessageType type = req.getType();
        try {
            switch (type) {

                // ════════════════ AUTH ════════════════
                case LOGIN -> {
                    String email = req.getString("email");
                    String password = req.getString("password");
                    if (email == null || password == null || email.isBlank()) {
                        safeSend(client, ServerResponse.error(type, "Email/password missing"));
                        return;
                    }
                    LoginResponse lr = authCtrl.login(email.trim(), password, client);
                    safeSend(client, new ServerResponse(type, lr.isSuccess(), lr.getMessage(), lr));
                }

                case LOGOUT -> {
                    Integer userId = authCtrl.getUserIdForClient(client);
                    if (userId != null) {
                        authCtrl.logout(userId);
                    }
                    safeSend(client, ServerResponse.ok(type, "Logged out"));
                }

                case REGISTER_CUSTOMER -> {
                    String result = authCtrl.registerCustomer(
                            req.getString("username"), req.getString("password"),
                            req.getString("firstName"), req.getString("lastName"),
                            req.getString("email"), req.getString("phone"),
                            req.getString("paymentTerms"));
                    boolean ok = result.startsWith("OK");
                    safeSend(client, new ServerResponse(type, ok, result, null));
                }

                case GET_MY_PROFILE -> {
                    if (!requireRole(client, type, CUSTOMER)) return;
                    Integer uid = authCtrl.getUserIdForClient(client);
                    if (uid == null) {
                        safeSend(client, ServerResponse.error(type, "Not authenticated"));
                        return;
                    }
                    Customer cust = customerRepo.getCustomerByUserId(uid);
                    if (cust == null) {
                        safeSend(client, ServerResponse.error(type, "Customer profile not found"));
                        return;
                    }
                    safeSend(client, ServerResponse.ok(type, (Serializable) cust));
                }

                case UPDATE_MY_PROFILE -> {
                    if (!requireRole(client, type, CUSTOMER)) return;
                    Integer uid = authCtrl.getUserIdForClient(client);
                    if (uid == null) {
                        safeSend(client, ServerResponse.error(type, "Not authenticated"));
                        return;
                    }
                    try {
                        Customer updated = customerRepo.updateCustomerProfile(
                                uid,
                                req.getString("firstName"), req.getString("lastName"),
                                req.getString("email"), req.getString("phone"),
                                req.getString("paymentTerms"));
                        safeSend(client, ServerResponse.ok(type, "Profile updated", updated));
                    } catch (IllegalArgumentException ex) {
                        safeSend(client, ServerResponse.error(type, ex.getMessage()));
                    }
                }

                case CHANGE_MY_PASSWORD -> {
                    if (!requireRole(client, type, CUSTOMER)) return;
                    Integer uid = authCtrl.getUserIdForClient(client);
                    if (uid == null) {
                        safeSend(client, ServerResponse.error(type, "Not authenticated"));
                        return;
                    }
                    try {
                        customerRepo.changeCustomerPassword(
                                uid,
                                req.getString("currentPassword"),
                                req.getString("newPassword"));
                        safeSend(client, ServerResponse.ok(type, "Password updated"));
                    } catch (IllegalArgumentException ex) {
                        safeSend(client, ServerResponse.error(type, ex.getMessage()));
                    }
                }

                // ════════════════ CITY ════════════════
                case GET_CITIES -> {
                    if (!requireRole(client, type, CONTENT_EMPLOYEE, CONTENT_MANAGER, COMPANY_MANAGER)) return;
                    List<City> cities = cityCtrl.getAllCities();
                    safeSend(client, ServerResponse.ok(type, (Serializable) cities));
                }

                // §9 — Public catalog (no login); SEARCH is also public below
                case BROWSE_CATALOG -> {
                    List<City> cities = cityCtrl.getCatalog();
                    safeSend(client, ServerResponse.ok(type,
                            (Serializable) searchCtrl.enrichCatalog(cities)));
                }

                case GET_CITY -> {
                    if (!requireAuth(client, type)) return;
                    Integer cityId = req.getInt("cityId");
                    if (cityId == null) {
                        safeSend(client, ServerResponse.error(type, "cityId missing"));
                        return;
                    }
                    City city = cityCtrl.getCityById(cityId);
                    if (city == null) {
                        safeSend(client, ServerResponse.error(type, "City not found"));
                        return;
                    }
                    String role = authCtrl.getRoleForClient(client);
                    if (CUSTOMER.equals(role) && city.isHiddenFromCustomers()) {
                        safeSend(client, ServerResponse.error(type, "This city is temporarily unavailable."));
                        return;
                    }
                    if (CUSTOMER.equals(role) && cityCtrl.cityHasPendingDeletion(cityId)) {
                        safeSend(client, ServerResponse.error(type, "This city is pending removal and is not available."));
                        return;
                    }
                    safeSend(client, ServerResponse.ok(type, (Serializable) city));
                }

                case CREATE_CITY -> {
                    if (!requireRole(client, type, CONTENT_EMPLOYEE, CONTENT_MANAGER, COMPANY_MANAGER)) return;
                    double otp = req.getDouble("oneTimePrice") != null ? req.getDouble("oneTimePrice") : 0.0;
                    double sub = req.getDouble("subscriptionPrice") != null ? req.getDouble("subscriptionPrice") : 0.0;
                    byte[] hero = req.get("heroImageData");
                    int newId = cityCtrl.createCity(
                            req.getString("name"),
                            req.getString("description"),
                            otp,
                            sub,
                            hero,
                            req.getString("firstMapDescription"),
                            req.get("firstMapImageData"),
                            req.getDouble("firstMapCenterLatitude"),
                            req.getDouble("firstMapCenterLongitude"),
                            req.getInt("firstMapZoom"));
                    City created = cityCtrl.getCityById(newId);
                    String note = (req.getString("firstMapDescription") != null
                            && !req.getString("firstMapDescription").isBlank()
                            && req.get("firstMapImageData") != null)
                            ? "City and first map saved. Add more maps/tours, then submit for approval."
                            : "City created. Add maps and tours, then submit for company approval.";
                    safeSend(client, ServerResponse.ok(type, note, created));
                }

                case UPDATE_CITY -> {
                    if (!requireRole(client, type, CONTENT_EMPLOYEE, CONTENT_MANAGER, COMPANY_MANAGER)) return;
                    cityCtrl.updateCity(req.getInt("cityId"),
                            req.getString("name"), req.getString("description"));
                    safeSend(client, ServerResponse.ok(type, "City updated"));
                }

                // ════════════════ MAP ════════════════
                case GET_MAPS_BY_CITY -> {
                    if (!requireAuth(client, type)) return;
                    Integer cityId = req.getInt("cityId");
                    if (cityId == null) { safeSend(client, ServerResponse.error(type, "cityId missing")); return; }
                    if (denyCustomerUnapprovedCity(client, type, cityId)) return;
                    if (denyCustomerWithoutCityPurchase(client, type, cityId)) return;
                    List<CityMap> maps = cityCtrl.getMapsByCity(cityId);
                    String role = authCtrl.getRoleForClient(client);
                    if (CUSTOMER.equals(role)) {
                        maps = maps.stream()
                                .filter(m -> !m.isHiddenFromCustomers() && !m.isPendingDeletionRequest())
                                .toList();
                    }
                    safeSend(client, ServerResponse.ok(type, (Serializable) maps));
                }

                case ADD_MAP -> {
                    if (!requireRole(client, type, CONTENT_EMPLOYEE, CONTENT_MANAGER, COMPANY_MANAGER)) return;
                    Integer cityId = req.getInt("cityId");
                    if (cityId == null) {
                        safeSend(client, ServerResponse.error(type, "cityId is required"));
                        return;
                    }
                    String description = req.getString("description");
                    if (description == null || description.isBlank()) {
                        safeSend(client, ServerResponse.error(type, "Description is required"));
                        return;
                    }
                    description = description.trim();
                    if (description.length() > 500) {
                        safeSend(client, ServerResponse.error(type,
                                "Description must be 500 characters or less (database limit)."));
                        return;
                    }
                    byte[] imageBytes = req.get("imageData");
                    if (imageBytes == null || imageBytes.length == 0) {
                        safeSend(client, ServerResponse.error(type, "Map image data is required"));
                        return;
                    }
                    try {
                        int mapId = cityCtrl.addMap(cityId, description, imageBytes,
                                req.getDouble("centerLatitude"), req.getDouble("centerLongitude"),
                                req.getInt("mapZoom"));
                        safeSend(client, ServerResponse.ok(type, "Map added (id=" + mapId + ")", mapId));
                    } catch (IllegalArgumentException ex) {
                        safeSend(client, ServerResponse.error(type, ex.getMessage()));
                    }
                }

                case UPDATE_MAP -> {
                    if (!requireRole(client, type, CONTENT_EMPLOYEE, CONTENT_MANAGER, COMPANY_MANAGER)) return;
                    cityCtrl.updateMap(req.getInt("mapId"),
                            req.getString("description"), req.get("imageData"));
                    safeSend(client, ServerResponse.ok(type, "Map updated"));
                }

                case NOTIFY_EXTERNAL_MAP_UPDATE -> {
                    if (!requireRole(client, type, CONTENT_EMPLOYEE, CONTENT_MANAGER, COMPANY_MANAGER)) return;
                    Integer cityId = req.getInt("cityId");
                    Integer mapId = req.getInt("mapId");
                    if (cityId == null || mapId == null) {
                        safeSend(client, ServerResponse.error(type, "cityId and mapId required"));
                        return;
                    }
                    try {
                        String note = req.getString("note");
                        cityCtrl.notifyExternalMapUpdate(cityId, mapId, note);
                        safeSend(client, ServerResponse.ok(type,
                                "Editorial staff notified (external basemap update)"));
                    } catch (IllegalArgumentException ex) {
                        safeSend(client, ServerResponse.error(type, ex.getMessage()));
                    }
                }

                case VIEW_MAP -> {
                    if (!requireAuth(client, type)) return;
                    Integer mapId = req.getInt("mapId");
                    Integer userId = req.getInt("userId");
                    CityMap map = cityCtrl.getMapWithImage(mapId);
                    // Enforce access: customers can only view maps they purchased
                    String role = authCtrl.getRoleForClient(client);
                    if (CUSTOMER.equals(role) && map != null && userId != null) {
                        if (map.isHiddenFromCustomers() || map.isPendingDeletionRequest()) {
                            safeSend(client, ServerResponse.error(type, "This map is not available."));
                            return;
                        }
                        if (denyCustomerUnapprovedCity(client, type, map.getCityId())) return;
                        if (!purchaseCtrl.hasAccess(userId, map.getCityId())) {
                            safeSend(client, ServerResponse.error(type, "You must purchase this city to view its maps"));
                            return;
                        }
                    }
                    if (map != null && userId != null) {
                        statsRepo.incrementStat(map.getCityId(), "view");
                    }
                    safeSend(client, ServerResponse.ok(type, (Serializable) map));
                }

                case DOWNLOAD_MAP -> {
                    if (!requireAuth(client, type)) return;
                    Integer mapId = req.getInt("mapId");
                    Integer userId = req.getInt("userId");
                    CityMap map = cityCtrl.getMapWithImage(mapId);
                    String role = authCtrl.getRoleForClient(client);
                    DownloadSlotResult downloadPath = null;
                    if (CUSTOMER.equals(role) && map != null && userId != null) {
                        if (map.isHiddenFromCustomers() || map.isPendingDeletionRequest()) {
                            safeSend(client, ServerResponse.error(type, "This map is not available."));
                            return;
                        }
                        if (denyCustomerUnapprovedCity(client, type, map.getCityId())) return;
                        if (!purchaseCtrl.hasAccess(userId, map.getCityId())) {
                            safeSend(client, ServerResponse.error(type, "You must purchase this city to download its maps"));
                            return;
                        }
                        downloadPath = purchaseCtrl.tryConsumeDownloadSlotResult(
                                userId, map.getCityId(), mapId, "ARCHIVE");
                        if (!downloadPath.allowed()) {
                            safeSend(client, ServerResponse.error(type,
                                    "Download not allowed: you already used your one-time archive download for this map. "
                                            + "An active subscription for this city allows unlimited archive downloads for the term."));
                            return;
                        }
                    }
                    // §8 — daily stats: map archive downloads under an active subscription only
                    if (map != null && userId != null && downloadPath != null && downloadPath.viaActiveSubscription()) {
                        statsRepo.incrementStat(map.getCityId(), "download");
                    }
                    safeSend(client, ServerResponse.ok(type, (Serializable) map));
                }

                case DOWNLOAD_VISIT_LIST -> {
                    if (!requireAuth(client, type)) return;
                    Integer mapId = req.getInt("mapId");
                    Integer userId = req.getInt("userId");
                    CityMap map = cityCtrl.getMapWithImage(mapId);
                    String role = authCtrl.getRoleForClient(client);
                    if (CUSTOMER.equals(role) && map != null && userId != null) {
                        if (map.isHiddenFromCustomers() || map.isPendingDeletionRequest()) {
                            safeSend(client, ServerResponse.error(type, "This map is not available."));
                            return;
                        }
                        if (denyCustomerUnapprovedCity(client, type, map.getCityId())) return;
                        if (!purchaseCtrl.hasAccess(userId, map.getCityId())) {
                            safeSend(client, ServerResponse.error(type, "You must purchase this city to download visit lists"));
                            return;
                        }
                        if (!purchaseCtrl.tryConsumeDownloadSlot(userId, map.getCityId(), mapId, "VISIT_LIST")) {
                            safeSend(client, ServerResponse.error(type,
                                    "Download not allowed: you already used your one-time visit list download for this map. "
                                            + "An active subscription for this city allows unlimited visit list downloads for the term."));
                            return;
                        }
                    }
                    safeSend(client, ServerResponse.ok(type, "Visit list download allowed"));
                }

                // ════════════════ POI ════════════════
                case GET_POIS_BY_MAP -> {
                    if (!requireAuth(client, type)) return;
                    Integer mapId = req.getInt("mapId");
                    if (mapId == null) { safeSend(client, ServerResponse.error(type, "mapId missing")); return; }
                    Integer mapCityId = cityCtrl.getCityIdForMap(mapId);
                    if (mapCityId == null) { safeSend(client, ServerResponse.error(type, "Map not found")); return; }
                    CityMap mmap = cityCtrl.getMapWithImage(mapId);
                    String role = authCtrl.getRoleForClient(client);
                    if (CUSTOMER.equals(role) && mmap != null
                            && (mmap.isHiddenFromCustomers() || mmap.isPendingDeletionRequest())) {
                        safeSend(client, ServerResponse.error(type, "This map is not available."));
                        return;
                    }
                    if (denyCustomerUnapprovedCity(client, type, mapCityId)) return;
                    if (denyCustomerWithoutCityPurchase(client, type, mapCityId)) return;
                    safeSend(client, ServerResponse.ok(type,
                            (Serializable) poiCtrl.getPoisByMap(mapId)));
                }

                case GET_POIS_BY_CITY -> {
                    if (!requireAuth(client, type)) return;
                    Integer cityId = req.getInt("cityId");
                    if (cityId == null) { safeSend(client, ServerResponse.error(type, "cityId missing")); return; }
                    if (denyCustomerUnapprovedCity(client, type, cityId)) return;
                    if (denyCustomerWithoutCityPurchase(client, type, cityId)) return;
                    safeSend(client, ServerResponse.ok(type,
                            (Serializable) poiCtrl.getPoisByCity(cityId)));
                }

                case ADD_POI -> {
                    if (!requireRole(client, type, CONTENT_EMPLOYEE, CONTENT_MANAGER, COMPANY_MANAGER)) return;
                    int id = poiCtrl.addPoi(req.getInt("mapId"), req.getString("name"),
                            req.getDouble("x"), req.getDouble("y"),
                            req.getInt("categoryId"), req.getString("description"),
                            req.getString("accessibility"), req.get("imageData"));
                    safeSend(client, ServerResponse.ok(type, "POI added (id=" + id + ")", id));
                }

                case UPDATE_POI -> {
                    if (!requireRole(client, type, CONTENT_EMPLOYEE, CONTENT_MANAGER, COMPANY_MANAGER)) return;
                    poiCtrl.updatePoi(req.getInt("poiId"), req.getString("name"),
                            req.getDouble("x"), req.getDouble("y"),
                            req.getInt("categoryId"), req.getString("description"),
                            req.getString("accessibility"), req.get("imageData"));
                    safeSend(client, ServerResponse.ok(type, "POI updated"));
                }

                case DELETE_POI -> {
                    if (!requireRole(client, type, CONTENT_EMPLOYEE, CONTENT_MANAGER, COMPANY_MANAGER)) return;
                    poiCtrl.deletePoi(req.getInt("poiId"));
                    safeSend(client, ServerResponse.ok(type, "POI deleted"));
                }

                case GET_POI_PLACES_BY_CITY -> {
                    if (!requireAuth(client, type)) return;
                    Integer cid = req.getInt("cityId");
                    if (cid == null) {
                        safeSend(client, ServerResponse.error(type, "cityId missing"));
                        return;
                    }
                    if (denyCustomerUnapprovedCity(client, type, cid)) return;
                    if (denyCustomerWithoutCityPurchase(client, type, cid)) return;
                    safeSend(client, ServerResponse.ok(type,
                            (Serializable) poiCtrl.getPoiPlacesByCity(cid)));
                }

                case ADD_POI_PLACEMENT -> {
                    if (!requireRole(client, type, CONTENT_EMPLOYEE, CONTENT_MANAGER, COMPANY_MANAGER)) return;
                    Integer pp = req.getInt("poiPlaceId");
                    Integer mid = req.getInt("mapId");
                    Double xv = req.getDouble("x");
                    Double yv = req.getDouble("y");
                    if (pp == null || mid == null || xv == null || yv == null) {
                        safeSend(client, ServerResponse.error(type, "poiPlaceId, mapId, x, y required"));
                        return;
                    }
                    int nid = poiCtrl.addPoiPlacement(pp, mid, xv, yv);
                    safeSend(client, ServerResponse.ok(type, "POI placed on map", nid));
                }

                // ════════════════ CATEGORY ════════════════
                case GET_CATEGORIES -> {
                    if (!requireAuth(client, type)) return;
                    safeSend(client, ServerResponse.ok(type,
                            (Serializable) poiCtrl.getCategories()));
                }

                case ADD_CATEGORY -> {
                    if (!requireRole(client, type, CONTENT_EMPLOYEE, CONTENT_MANAGER, COMPANY_MANAGER)) return;
                    int id = poiCtrl.addCategory(req.getString("name"));
                    safeSend(client, ServerResponse.ok(type, "Category added", id));
                }

                // ════════════════ TOUR ════════════════
                case GET_TOURS_BY_CITY -> {
                    if (!requireAuth(client, type)) return;
                    Integer cityId = req.getInt("cityId");
                    if (cityId == null) { safeSend(client, ServerResponse.error(type, "cityId missing")); return; }
                    if (denyCustomerUnapprovedCity(client, type, cityId)) return;
                    if (denyCustomerWithoutCityPurchase(client, type, cityId)) return;
                    safeSend(client, ServerResponse.ok(type,
                            (Serializable) tourCtrl.getToursByCity(cityId)));
                }

                case ADD_TOUR -> {
                    if (!requireRole(client, type, CONTENT_EMPLOYEE, CONTENT_MANAGER, COMPANY_MANAGER)) return;
                    List<TourStop> stops = req.get("stops");
                    int id = tourCtrl.addTour(req.getInt("cityId"),
                            req.getString("description"), stops);
                    safeSend(client, ServerResponse.ok(type, "Tour added", id));
                }

                case UPDATE_TOUR -> {
                    if (!requireRole(client, type, CONTENT_EMPLOYEE, CONTENT_MANAGER, COMPANY_MANAGER)) return;
                    List<TourStop> stops = req.get("stops");
                    tourCtrl.updateTour(req.getInt("tourId"),
                            req.getString("description"), stops);
                    safeSend(client, ServerResponse.ok(type, "Tour updated"));
                }

                case DELETE_TOUR -> {
                    if (!requireRole(client, type, CONTENT_EMPLOYEE, CONTENT_MANAGER, COMPANY_MANAGER)) return;
                    tourCtrl.deleteTour(req.getInt("tourId"));
                    safeSend(client, ServerResponse.ok(type, "Tour deleted"));
                }

                // ════════════════ VERSION ════════════════
                case GET_PENDING_VERSIONS -> {
                    if (!requireRole(client, type, CONTENT_MANAGER, COMPANY_MANAGER)) return;
                    safeSend(client, ServerResponse.ok(type,
                            (Serializable) versionCtrl.getPendingVersions()));
                }

                case GET_VERSION_DETAIL -> {
                    if (!requireRole(client, type, CONTENT_MANAGER, COMPANY_MANAGER)) return;
                    try {
                        var detail = versionCtrl.getVersionDetail(req.getInt("versionId"));
                        safeSend(client, ServerResponse.ok(type, (Serializable) detail));
                    } catch (IllegalArgumentException | IllegalStateException ex) {
                        safeSend(client, ServerResponse.error(type, ex.getMessage()));
                    }
                }

                case SUBMIT_VERSION -> {
                    if (!requireRole(client, type, CONTENT_EMPLOYEE, CONTENT_MANAGER, COMPANY_MANAGER)) return;
                    try {
                        int id = versionCtrl.submitVersion(req.getInt("cityId"));
                        safeSend(client, ServerResponse.ok(type, "Version submitted", id));
                    } catch (IllegalStateException ex) {
                        safeSend(client, ServerResponse.error(type, ex.getMessage()));
                    }
                }

                case APPROVE_VERSION -> {
                    if (!requireRole(client, type, CONTENT_MANAGER, COMPANY_MANAGER)) return;
                    try {
                        versionCtrl.approveVersion(req.getInt("versionId"), req.getInt("approvedBy"));
                        safeSend(client, ServerResponse.ok(type, "Version approved"));
                    } catch (IllegalArgumentException | IllegalStateException ex) {
                        safeSend(client, ServerResponse.error(type, ex.getMessage()));
                    }
                }

                case REJECT_VERSION -> {
                    if (!requireRole(client, type, CONTENT_MANAGER, COMPANY_MANAGER)) return;
                    try {
                        versionCtrl.rejectVersion(req.getInt("versionId"), req.getString("reason"));
                        safeSend(client, ServerResponse.ok(type, "Version rejected"));
                    } catch (IllegalArgumentException | IllegalStateException ex) {
                        safeSend(client, ServerResponse.error(type, ex.getMessage()));
                    }
                }

                case REQUEST_MAP_DELETE -> {
                    if (!requireRole(client, type, CONTENT_EMPLOYEE, CONTENT_MANAGER, COMPANY_MANAGER)) return;
                    try {
                        Integer uid = authCtrl.getUserIdForClient(client);
                        if (uid == null) {
                            safeSend(client, ServerResponse.error(type, "Not authenticated"));
                            return;
                        }
                        int pid = cityCtrl.requestMapDeletion(req.getInt("mapId"), uid);
                        safeSend(client, ServerResponse.ok(type, "Removal request submitted for company approval", pid));
                    } catch (IllegalArgumentException | IllegalStateException ex) {
                        safeSend(client, ServerResponse.error(type, ex.getMessage()));
                    }
                }

                case GET_PENDING_MAP_DELETIONS -> {
                    if (!requireRole(client, type, CONTENT_MANAGER, COMPANY_MANAGER)) return;
                    safeSend(client, ServerResponse.ok(type,
                            (Serializable) cityCtrl.getPendingMapDeletions()));
                }

                case APPROVE_MAP_DELETION -> {
                    if (!requireRole(client, type, CONTENT_MANAGER, COMPANY_MANAGER)) return;
                    try {
                        cityCtrl.approveMapDeletion(req.getInt("pendingId"));
                        safeSend(client, ServerResponse.ok(type, "Map removed from the system"));
                    } catch (IllegalArgumentException | IllegalStateException ex) {
                        safeSend(client, ServerResponse.error(type, ex.getMessage()));
                    }
                }

                case REJECT_MAP_DELETION -> {
                    if (!requireRole(client, type, CONTENT_MANAGER, COMPANY_MANAGER)) return;
                    try {
                        cityCtrl.rejectMapDeletion(req.getInt("pendingId"));
                        safeSend(client, ServerResponse.ok(type, "Map deletion request rejected"));
                    } catch (IllegalArgumentException ex) {
                        safeSend(client, ServerResponse.error(type, ex.getMessage()));
                    }
                }

                case REQUEST_CITY_DELETE -> {
                    if (!requireRole(client, type, CONTENT_EMPLOYEE, CONTENT_MANAGER, COMPANY_MANAGER)) return;
                    try {
                        Integer uid = authCtrl.getUserIdForClient(client);
                        if (uid == null) {
                            safeSend(client, ServerResponse.error(type, "Not authenticated"));
                            return;
                        }
                        int pid = cityCtrl.requestCityDeletion(req.getInt("cityId"), uid);
                        safeSend(client, ServerResponse.ok(type,
                                "City removal request submitted for company approval", pid));
                    } catch (IllegalArgumentException | IllegalStateException ex) {
                        safeSend(client, ServerResponse.error(type, ex.getMessage()));
                    }
                }

                case GET_PENDING_CITY_DELETIONS -> {
                    if (!requireRole(client, type, CONTENT_MANAGER, COMPANY_MANAGER)) return;
                    safeSend(client, ServerResponse.ok(type,
                            (Serializable) cityCtrl.getPendingCityDeletions()));
                }

                case APPROVE_CITY_DELETION -> {
                    if (!requireRole(client, type, CONTENT_MANAGER, COMPANY_MANAGER)) return;
                    try {
                        cityCtrl.approveCityDeletion(req.getInt("pendingId"));
                        safeSend(client, ServerResponse.ok(type, "City removed from the system"));
                    } catch (IllegalArgumentException | IllegalStateException ex) {
                        safeSend(client, ServerResponse.error(type, ex.getMessage()));
                    }
                }

                case REJECT_CITY_DELETION -> {
                    if (!requireRole(client, type, CONTENT_MANAGER, COMPANY_MANAGER)) return;
                    try {
                        cityCtrl.rejectCityDeletion(req.getInt("pendingId"));
                        safeSend(client, ServerResponse.ok(type, "City deletion request rejected"));
                    } catch (IllegalArgumentException ex) {
                        safeSend(client, ServerResponse.error(type, ex.getMessage()));
                    }
                }

                case SET_CITY_CUSTOMER_VISIBILITY -> {
                    if (!requireRole(client, type, COMPANY_MANAGER)) return;
                    boolean hidden = Boolean.TRUE.equals(req.get("hidden"));
                    cityCtrl.setCityHiddenFromCustomers(req.getInt("cityId"), hidden);
                    safeSend(client, ServerResponse.ok(type,
                            hidden ? "City hidden from customers" : "City visible in catalog again"));
                }

                case SET_MAP_CUSTOMER_VISIBILITY -> {
                    if (!requireRole(client, type, COMPANY_MANAGER)) return;
                    boolean hidden = Boolean.TRUE.equals(req.get("hidden"));
                    cityCtrl.setMapHiddenFromCustomers(req.getInt("mapId"), hidden);
                    safeSend(client, ServerResponse.ok(type,
                            hidden ? "Map hidden from customers" : "Map visible to customers again"));
                }

                case COUNT_OPEN_SERVICE_REQUESTS -> {
                    if (!requireRole(client, type, CONTENT_EMPLOYEE, CONTENT_MANAGER, COMPANY_MANAGER)) return;
                    long n = serviceCtrl.countOpenRequests();
                    safeSend(client, ServerResponse.ok(type, (Serializable) Long.valueOf(n)));
                }

                // ════════════════ SEARCH ════════════════
                case SEARCH -> { // §9 — catalog search allowed without authentication
                    safeSend(client, ServerResponse.ok(type,
                            (Serializable) searchCtrl.search(
                                    req.getString("query"),
                                    common.SearchMode.fromWire(req.getString("searchMode")))));
                }

                // ════════════════ PURCHASE ════════════════
                case PURCHASE_ONE_TIME -> {
                    if (!requireRole(client, type, CUSTOMER)) return;
                    Integer pcid = req.getInt("cityId");
                    City pc = cityCtrl.getCityById(pcid);
                    if (pc == null) {
                        safeSend(client, ServerResponse.error(type, "City not found"));
                        return;
                    }
                    if (pc.isHiddenFromCustomers()) {
                        safeSend(client, ServerResponse.error(type, "This city is not available for purchase."));
                        return;
                    }
                    if (cityCtrl.cityHasPendingDeletion(pcid)) {
                        safeSend(client, ServerResponse.error(type, "This city is pending removal and cannot be purchased."));
                        return;
                    }
                    var r = purchaseCtrl.purchaseOneTime(req.getInt("userId"), pcid);
                    safeSend(client, ServerResponse.ok(type, r.message(), r.purchaseId()));
                }

                case PURCHASE_SUBSCRIPTION -> {
                    if (!requireRole(client, type, CUSTOMER)) return;
                    Integer scid = req.getInt("cityId");
                    City sc = cityCtrl.getCityById(scid);
                    if (sc == null) {
                        safeSend(client, ServerResponse.error(type, "City not found"));
                        return;
                    }
                    if (sc.isHiddenFromCustomers()) {
                        safeSend(client, ServerResponse.error(type, "This city is not available for purchase."));
                        return;
                    }
                    if (cityCtrl.cityHasPendingDeletion(scid)) {
                        safeSend(client, ServerResponse.error(type, "This city is pending removal and cannot be purchased."));
                        return;
                    }
                    int id = purchaseCtrl.purchaseSubscription(
                            req.getInt("userId"), scid, req.getInt("months"));
                    safeSend(client, ServerResponse.ok(type, "Subscription started", id));
                }

                case RENEW_SUBSCRIPTION -> {
                    if (!requireRole(client, type, CUSTOMER)) return;
                    int id = purchaseCtrl.renewSubscription(req.getInt("purchaseId"));
                    safeSend(client, ServerResponse.ok(type, "Subscription renewed (10% discount applied)", id));
                }

                case CANCEL_SUBSCRIPTION -> {
                    if (!requireRole(client, type, CUSTOMER)) return;
                    Integer sessionUid = authCtrl.getUserIdForClient(client);
                    if (sessionUid == null) {
                        safeSend(client, ServerResponse.error(type, "Not logged in"));
                        return;
                    }
                    purchaseCtrl.cancelSubscription(sessionUid, req.getInt("purchaseId"));
                    safeSend(client, ServerResponse.ok(type,
                            "Subscription cancelled. You keep access until the expiry date."));
                }

                case GET_PURCHASE_HISTORY -> {
                    if (!requireRole(client, type, CUSTOMER, COMPANY_MANAGER)) return;
                    Integer targetUserId = req.getInt("userId");
                    if (targetUserId == null) {
                        safeSend(client, ServerResponse.error(type, "userId missing"));
                        return;
                    }
                    Integer sessionUid = authCtrl.getUserIdForClient(client);
                    String role = authCtrl.getRoleForClient(client);
                    if (CUSTOMER.equals(role) && (sessionUid == null || !sessionUid.equals(targetUserId))) {
                        safeSend(client, ServerResponse.error(type, "Customers may only view their own purchase history"));
                        return;
                    }
                    safeSend(client, ServerResponse.ok(type,
                            (Serializable) purchaseCtrl.getPurchaseHistory(targetUserId)));
                }

                case GET_MY_PURCHASES -> {
                    if (!requireRole(client, type, CUSTOMER)) return;
                    safeSend(client, ServerResponse.ok(type,
                            (Serializable) purchaseCtrl.getActivePurchases(req.getInt("userId"))));
                }

                // ════════════════ PRICE ════════════════
                case UPDATE_CITY_PRICE -> {
                    if (!requireRole(client, type, COMPANY_MANAGER)) return;
                    cityCtrl.updateCityOneTimePrice(req.getInt("cityId"), req.getDouble("newPrice"));
                    safeSend(client, ServerResponse.ok(type, "Price updated"));
                }

                case SET_PRICES -> {
                    if (!requireRole(client, type, CONTENT_MANAGER)) return;
                    cityCtrl.setPendingPrices(req.getInt("cityId"),
                            req.getDouble("oneTimePrice"), req.getDouble("subscriptionPrice"));
                    safeSend(client, ServerResponse.ok(type, "Prices submitted for approval"));
                }

                case APPROVE_PRICE -> {
                    if (!requireRole(client, type, COMPANY_MANAGER)) return;
                    cityCtrl.approvePrice(req.getInt("cityId"));
                    safeSend(client, ServerResponse.ok(type, "Prices approved"));
                }

                case REJECT_PENDING_PRICE -> {
                    if (!requireRole(client, type, COMPANY_MANAGER)) return;
                    Integer pcid = req.getInt("cityId");
                    if (pcid == null) {
                        safeSend(client, ServerResponse.error(type, "cityId required"));
                        return;
                    }
                    cityCtrl.rejectPendingPrice(pcid);
                    safeSend(client, ServerResponse.ok(type, "Pending price change rejected; catalog prices unchanged."));
                }

                case GET_PENDING_PRICES -> {
                    if (!requireRole(client, type, CONTENT_MANAGER, COMPANY_MANAGER)) return;
                    safeSend(client, ServerResponse.ok(type,
                            (Serializable) cityCtrl.getCitiesWithPendingPrices()));
                }

                // ════════════════ CUSTOMER SERVICE ════════════════
                case BOT_CHAT -> {
                    if (!requireRole(client, type, CUSTOMER)) return;
                    Integer uid = authCtrl.getUserIdForClient(client);
                    if (uid == null) {
                        safeSend(client, ServerResponse.error(type, "You must be logged in"));
                        return;
                    }
                    String lt = req.getString("lastTopic");
                    if (lt != null && lt.isBlank()) lt = null;
                    var reply = serviceCtrl.chat(uid, req.getString("message"), lt);
                    safeSend(client, ServerResponse.ok(type, "Assistant replied", reply));
                }

                case SUBMIT_REQUEST -> {
                    if (!requireRole(client, type, CUSTOMER)) return;
                    Integer uid = authCtrl.getUserIdForClient(client);
                    if (uid == null) {
                        safeSend(client, ServerResponse.error(type, "Not authenticated"));
                        return;
                    }
                    Integer payloadUid = req.getInt("userId");
                    if (payloadUid != null && !payloadUid.equals(uid)) {
                        safeSend(client, ServerResponse.error(type, "Session user mismatch"));
                        return;
                    }
                    ServiceRequestResult result = serviceCtrl.submitCustomerRequest(uid,
                            req.getString("subject"), req.getString("message"));
                    safeSend(client, ServerResponse.ok(type, "Request submitted", result));
                }

                case GET_MY_REQUESTS -> {
                    if (!requireRole(client, type, CUSTOMER)) return;
                    Integer uid = authCtrl.getUserIdForClient(client);
                    if (uid == null) {
                        safeSend(client, ServerResponse.error(type, "Not authenticated"));
                        return;
                    }
                    safeSend(client, ServerResponse.ok(type,
                            (Serializable) serviceCtrl.getMyRequests(uid)));
                }

                case GET_ALL_REQUESTS -> {
                    if (!requireRole(client, type, CONTENT_EMPLOYEE, CONTENT_MANAGER, COMPANY_MANAGER)) return;
                    safeSend(client, ServerResponse.ok(type,
                            (Serializable) serviceCtrl.getAllRequests()));
                }

                case RESPOND_TO_REQUEST -> {
                    if (!requireRole(client, type, CONTENT_EMPLOYEE, CONTENT_MANAGER, COMPANY_MANAGER)) return;
                    serviceCtrl.respondToRequest(req.getInt("requestId"),
                            req.getString("response"), req.getInt("employeeId"));
                    safeSend(client, ServerResponse.ok(type, "Response sent"));
                }

                // ════════════════ REPORTS ════════════════
                case GET_ACTIVITY_REPORT -> {
                    if (!requireRole(client, type, CONTENT_MANAGER, COMPANY_MANAGER)) return;
                    safeSend(client, ServerResponse.ok(type,
                            reportCtrl.getActivityReport(req.getInt("cityId"),
                                    req.getString("fromDate"), req.getString("toDate"))));
                }

                case GET_DAILY_STATS -> {
                    if (!requireRole(client, type, CONTENT_MANAGER, COMPANY_MANAGER)) return;
                    safeSend(client, ServerResponse.ok(type,
                            reportCtrl.getActivityReport(null, null, null)));
                }

                // ════════════════ USER MANAGEMENT ════════════════
                case GET_ALL_USERS -> {
                    if (!requireRole(client, type, COMPANY_MANAGER)) return;
                    safeSend(client, ServerResponse.ok(type,
                            (Serializable) userCtrl.getAllUsers()));
                }

                case GET_USER -> {
                    if (!requireRole(client, type, COMPANY_MANAGER)) return;
                    safeSend(client, ServerResponse.ok(type,
                            userCtrl.getUser(req.getInt("userId"))));
                }

                case UPDATE_USER -> {
                    if (!requireRole(client, type, COMPANY_MANAGER)) return;
                    int targetId = req.getInt("userId");
                    UserDTO existing = userCtrl.getUser(targetId);
                    if (existing == null) {
                        safeSend(client, ServerResponse.error(type, "User not found"));
                        return;
                    }
                    if (existing.getRole() == null
                            || !CUSTOMER.equalsIgnoreCase(existing.getRole().trim())) {
                        safeSend(client, ServerResponse.error(type,
                                "Employee accounts are maintained outside GCM; changes here are not allowed."));
                        return;
                    }
                    String newRole = req.getString("role");
                    if (newRole == null || !CUSTOMER.equalsIgnoreCase(newRole.trim())) {
                        safeSend(client, ServerResponse.error(type,
                                "Customer role cannot be changed to a staff role in GCM."));
                        return;
                    }
                    try {
                        userCtrl.updateUser(targetId,
                                req.getString("firstName"), req.getString("lastName"),
                                req.getString("email"), req.getString("phone"),
                                newRole.trim());
                        safeSend(client, ServerResponse.ok(type, "User updated"));
                    } catch (IllegalArgumentException ex) {
                        safeSend(client, ServerResponse.error(type, ex.getMessage()));
                    }
                }

                case ADD_USER -> {
                    if (!requireRole(client, type, COMPANY_MANAGER)) return;
                    String addRole = req.getString("role");
                    if (addRole == null || !CUSTOMER.equalsIgnoreCase(addRole.trim())) {
                        safeSend(client, ServerResponse.error(type,
                                "Only customer accounts can be created in GCM; staff accounts are provisioned externally."));
                        return;
                    }
                    try {
                        int id = userCtrl.addUser(
                                req.getString("username"), req.getString("password"),
                                req.getString("firstName"), req.getString("lastName"),
                                req.getString("email"), req.getString("phone"),
                                addRole.trim(), null);
                        safeSend(client, ServerResponse.ok(type, "User created", id));
                    } catch (IllegalArgumentException ex) {
                        safeSend(client, ServerResponse.error(type, ex.getMessage()));
                    }
                }

                case CHECK_ACCESS -> {
                    if (!requireAuth(client, type)) return;
                    Integer checkCityId = req.getInt("cityId");
                    Integer checkUserId = req.getInt("userId");
                    if (CUSTOMER.equals(authCtrl.getRoleForClient(client)) && checkCityId != null) {
                        City c = cityCtrl.getCityById(checkCityId);
                        if (c != null && !c.isApproved()) {
                            safeSend(client, ServerResponse.ok(type, "NOT_PUBLISHED", false));
                            return;
                        }
                    }
                    boolean has = purchaseCtrl.hasAccess(checkUserId, checkCityId);
                    safeSend(client, ServerResponse.ok(type, has ? "HAS_ACCESS" : "NO_ACCESS", has));
                }

                // ════════════════ NOTIFICATIONS ════════════════
                case GET_NOTIFICATIONS -> {
                    if (!requireAuth(client, type)) return;
                    safeSend(client, ServerResponse.ok(type,
                            (Serializable) notifCtrl.getNotifications(req.getInt("userId"))));
                }

                case MARK_NOTIFICATION_READ -> {
                    if (!requireAuth(client, type)) return;
                    notifCtrl.markRead(req.getInt("notificationId"));
                    safeSend(client, ServerResponse.ok(type, "Notification marked as read"));
                }

                case MARK_NOTIFICATIONS_READ -> {
                    if (!requireAuth(client, type)) return;
                    Integer uid = authCtrl.getUserIdForClient(client);
                    if (uid == null || !uid.equals(req.getInt("userId"))) {
                        safeSend(client, ServerResponse.error(type, "Session user mismatch"));
                        return;
                    }
                    @SuppressWarnings("unchecked")
                    java.util.List<Integer> ids = req.get("notificationIds");
                    int n = notifCtrl.markAllRead(uid, ids != null ? ids : java.util.List.of());
                    safeSend(client, ServerResponse.ok(type, n + " notification(s) dismissed"));
                }

                case RUN_DAILY_MAINTENANCE -> {
                    if (!requireRole(client, type, COMPANY_MANAGER)) return;
                    DailyMaintenanceTasks.Result r = DailyMaintenanceTasks.run();
                    String maintenanceMsg = "Maintenance complete: " + r.remindersSent() + " expiry reminder(s), "
                            + r.subscriptionsDeactivated() + " subscription(s) deactivated.";
                    safeSend(client, ServerResponse.ok(type, maintenanceMsg));
                }

                default -> safeSend(client, ServerResponse.error(type, "Unsupported request type: " + type));
            }

        } catch (RuntimeException e) {
            e.printStackTrace();
            safeSend(client, ServerResponse.error(type, "Server error: " + e.getMessage()));
        }
    }

    private void safeSend(ConnectionToClient client, Object obj) {
        try {
            client.sendToClient(obj);
        } catch (IOException e) {
            System.err.println("[SERVER] Failed sending to client: " + e.getMessage());
        }
    }

    @Override
    protected void listeningException(Throwable exception) {
        System.err.println("[SERVER] Accept loop stopped: " + exception.getMessage());
        exception.printStackTrace();
        System.err.println("[SERVER] Restart the server process (./scripts/run-server.sh).");
    }

    @Override
    protected void clientConnected(ConnectionToClient client) {
        System.out.println("[SERVER] Client connected: " + client);
    }

    @Override
    protected synchronized void clientDisconnected(ConnectionToClient client) {
        System.out.println("[SERVER] Client disconnected: " + client);
        authCtrl.clientDisconnected(client);
    }

    @Override
    protected synchronized void clientException(ConnectionToClient client, Throwable exception) {
        System.err.println("[SERVER] Client exception: " + exception.getMessage());
        authCtrl.clientDisconnected(client);
    }
}
