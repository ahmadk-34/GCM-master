package client;

import common.*;
import javafx.animation.KeyFrame;
import javafx.animation.Timeline;
import javafx.application.Platform;
import javafx.util.Duration;

import java.io.IOException;
import java.util.Locale;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;
import java.util.stream.Collectors;

/**
 * Client-side hub for the TCP protocol: public methods build a {@link ClientRequest} and send it over {@link GCMClient}.
 * Incoming {@link ServerResponse} objects are dispatched on the JavaFX thread: global handlers (login, notifications)
 * run first, then any {@link #addListener(String, MessageType, java.util.function.Consumer)} registered for that
 * {@link MessageType} across screen keys (e.g. {@code "CITY"} for {@link CityView}).
 * <p>
 * {@link MessagePolicies} blocks obviously-invalid calls while logged out (purely for UX); the server still enforces auth.
 */
public class ClientController {

    public enum ConnectionPhase {
        DISCONNECTED, CONNECTING, CONNECTED
    }

    private Navigator navigator;
    private final GCMClient client;
    private final String serverHost;
    private final int serverPort;

    private volatile ConnectionPhase connectionPhase = ConnectionPhase.DISCONNECTED;
    private volatile String lastConnectionError;
    private Consumer<ConnectionPhase> connectionPhaseListener;

    // ── Current user session ──
    private int currentUserId = -1;
    private String currentUsername;
    private String currentEmail;
    private String currentRole;   // CUSTOMER, CONTENT_EMPLOYEE, CONTENT_MANAGER, COMPANY_MANAGER

    // ── Generic response listeners: screenKey -> (MessageType -> handler) ──
    private final Map<String, Map<MessageType, Consumer<ServerResponse>>> listeners =
            new ConcurrentHashMap<>();

    // ── Global status listener ──
    private final Map<String, Consumer<String>> statusListeners = new ConcurrentHashMap<>();

    /** Top-of-screen banner (subscription / new version); set by {@link Navigator}. */
    private Consumer<List<Notification>> notificationBannerConsumer;
    private Consumer<City> pendingCityNavigation;

    /** City hub screen under edit flows — refreshed after save and on {@link Navigator#back()}. */
    private int activeCityHubId = -1;

    /** Keeps dashboards and notifications fresh during long demo sessions. */
    private Timeline sessionRefreshTimeline;

    /** Latest {@link MessageType#GET_PENDING_VERSIONS} ids — avoids opening stale notification deep-links. */
    private final Set<Integer> pendingVersionIds = ConcurrentHashMap.newKeySet();
    private Integer deferredVersionReviewId;

    public ClientController(String host, int port) {
        this.serverHost = host;
        this.serverPort = port;
        client = new GCMClient(host, port);
        client.setListener(this::handleServerMessage);
        client.setOnConnectionLost(this::markConnectionLost);
    }

    public String getServerHost() { return serverHost; }
    public int getServerPort() { return serverPort; }

    public ConnectionPhase getConnectionPhase() {
        return connectionPhase;
    }

    public String getLastConnectionError() {
        return lastConnectionError;
    }

    public void setConnectionPhaseListener(Consumer<ConnectionPhase> listener) {
        this.connectionPhaseListener = listener;
    }

    private void setConnectionPhase(ConnectionPhase phase) {
        connectionPhase = phase;
        if (connectionPhaseListener != null) {
            Platform.runLater(() -> connectionPhaseListener.accept(phase));
        }
    }

    private void markConnectionLost() {
        lastConnectionError = "Connection to server was lost.";
        setConnectionPhase(ConnectionPhase.DISCONNECTED);
        fireStatus(lastConnectionError);
    }

    /** Connect (or reconnect) to the server on a background thread. */
    public void connectAsync(Runnable onConnected, Consumer<Exception> onFailure) {
        setConnectionPhase(ConnectionPhase.CONNECTING);
        lastConnectionError = null;

        new Thread(() -> {
            try {
                if (client.isConnected()) {
                    try {
                        client.closeConnection();
                    } catch (IOException ignored) {
                        // proceed with fresh connect
                    }
                }
                client.openConnection();
                setConnectionPhase(ConnectionPhase.CONNECTED);
                if (onConnected != null) {
                    Platform.runLater(onConnected);
                }
            } catch (Exception ex) {
                lastConnectionError = ex.getMessage();
                setConnectionPhase(ConnectionPhase.DISCONNECTED);
                if (onFailure != null) {
                    Platform.runLater(() -> onFailure.accept(ex));
                } else {
                    ex.printStackTrace();
                }
            }
        }, "gcm-socket-connect").start();
    }

    public void retryConnection() {
        connectAsync(
                () -> System.out.println("[CLIENT] Connected to " + serverHost + ":" + serverPort),
                ex -> System.err.println("[CLIENT] Connection failed: " + ex.getMessage()));
    }

    /** Human-readable target for error dialogs. */
    public String getServerEndpoint() {
        return serverHost + ":" + serverPort;
    }

    /** Blocks until connected or throws; do not call from the JavaFX application thread. */
    public void openConnectionAndWait() throws IOException {
        client.openConnection();
    }

    /** True when the TCP session is up (safe to send LOGIN, etc.). */
    public boolean isSocketConnected() {
        return client.isConnected();
    }

    // ══════════════ Session ══════════════

    public void setNavigator(Navigator nav) { this.navigator = nav; }
    public Navigator getNavigator()         { return navigator; }

    public void setNotificationBannerConsumer(Consumer<List<Notification>> consumer) {
        this.notificationBannerConsumer = consumer;
    }

    /** Load city by id and navigate (e.g. from new-version notification). */
    public void fetchCityAndGo(Navigator nav, int cityId) {
        this.pendingCityNavigation = city -> nav.goToCity(this, city);
        send(ClientRequest.getCity(cityId));
    }

    public int getCurrentUserId()       { return currentUserId; }
    public String getCurrentUsername()   { return currentUsername; }
    public String getCurrentEmail()     { return currentEmail; }

    private void setCurrentEmail(String email) { this.currentEmail = email; }
    public String getCurrentRole()      { return currentRole; }
    public boolean isLoggedIn()         { return currentUserId > 0; }

    public boolean isCustomer()         { return roleEquals("CUSTOMER"); }
    public boolean isContentEmployee()  { return roleEquals("CONTENT_EMPLOYEE"); }
    public boolean isContentManager()   { return roleEquals("CONTENT_MANAGER"); }
    public boolean isCompanyManager()   { return roleEquals("COMPANY_MANAGER"); }
    public boolean isEmployee()         { return !isCustomer() && isLoggedIn(); }
    public boolean isManager()          { return isContentManager() || isCompanyManager(); }

    private boolean roleEquals(String expected) {
        if (currentRole == null || expected == null) return false;
        return expected.equalsIgnoreCase(currentRole.trim());
    }

    private void setSession(LoginResponse lr) {
        this.currentUserId = lr.getUserId();
        this.currentUsername = lr.getUsername();
        this.currentEmail = lr.getEmail();
        this.currentRole = lr.getRole();
    }

    private void clearSession() {
        this.currentUserId = -1;
        this.currentUsername = null;
        this.currentEmail = null;
        this.currentRole = null;
        pendingVersionIds.clear();
        deferredVersionReviewId = null;
    }

    // ══════════════ Listener Registration ══════════════

    /**
     * Register a handler for a specific message type on a specific screen.
     */
    public void addListener(String screen, MessageType type, Consumer<ServerResponse> handler) {
        listeners.computeIfAbsent(screen, k -> new ConcurrentHashMap<>()).put(type, handler);
    }

    /** Remove all listeners for a screen */
    public void removeListeners(String screen) {
        listeners.remove(screen);
    }

    /** Status listener (used by multiple screens for status bar text) */
    public void setOnStatus(String key, Consumer<String> cb) {
        if (cb == null) statusListeners.remove(key);
        else statusListeners.put(key, cb);
    }

    // ══════════════ Send Requests ══════════════

    private void send(ClientRequest req) {
        MessageType t = req.getType();
        if (!MessagePolicies.allowsWithoutAuthentication(t) && !isLoggedIn()) {
            fireStatus("Please log in to continue.");
            return;
        }
        try {
            client.sendToServer(req);
        } catch (IOException e) {
            String msg = e.getMessage();
            if (msg != null && msg.toLowerCase(Locale.ROOT).contains("socket does not exist")) {
                markConnectionLost();
                fireStatus("Not connected to the server. On the login screen, click Retry connection "
                        + "(and ensure ./scripts/run-server.sh is running).");
            } else {
                fireStatus("Connection error: " + msg);
            }
        }
    }

    // ── Auth ──
    public void login(String email, String password) {
        fireStatus("Logging in...");
        send(ClientRequest.login(email, password));
    }

    public void logout() {
        stopSessionRefresh();
        pendingCityNavigation = null;
        if (currentUserId > 0) send(ClientRequest.logout(currentUserId));
        clearSession();
        updateWindowTitle();
        if (navigator != null) navigator.showLogin(this);
    }

    public String getDisplayRole() {
        if (currentRole == null) return "";
        return switch (currentRole.trim().toUpperCase(Locale.ROOT)) {
            case "COMPANY_MANAGER" -> "Company Manager";
            case "CONTENT_MANAGER" -> "Content Manager";
            case "CONTENT_EMPLOYEE" -> "Content Editor";
            case "CUSTOMER" -> "Customer";
            default -> currentRole;
        };
    }

    public void updateWindowTitle() {
        if (navigator == null || navigator.getStage() == null) return;
        if (!isLoggedIn()) {
            navigator.getStage().setTitle("GCM — Global City Map");
            return;
        }
        navigator.getStage().setTitle("GCM — " + getDisplayRole()
                + (currentUsername != null ? " (" + currentUsername + ")" : ""));
    }

    /** Background refresh so multi-user demos see approvals without restarting the client. */
    public void startSessionRefresh() {
        stopSessionRefresh();
        sessionRefreshTimeline = new Timeline(new KeyFrame(Duration.seconds(75), e -> tickSessionRefresh()));
        sessionRefreshTimeline.setCycleCount(Timeline.INDEFINITE);
        sessionRefreshTimeline.play();
    }

    public void stopSessionRefresh() {
        if (sessionRefreshTimeline != null) {
            sessionRefreshTimeline.stop();
            sessionRefreshTimeline = null;
        }
    }

    private void tickSessionRefresh() {
        if (!isLoggedIn() || !isSocketConnected()) return;
        requestNotifications();
        if (isCustomer()) {
            requestCatalog();
            refreshAfterCustomerPurchase();
        } else {
            requestCities();
        }
        if (isCompanyManager()) {
            requestPendingPrices();
        }
        if (isCompanyManager() || isContentManager()) {
            requestPendingVersions();
        }
        if (isEmployee()) {
            requestOpenServiceRequestCount();
        }
    }

    public void register(String username, String password, String firstName,
                         String lastName, String email, String phone, String paymentTerms) {
        fireStatus("Registering...");
        send(ClientRequest.registerCustomer(username, password, firstName,
                lastName, email, phone, paymentTerms));
    }

    // ── City ──
    public void requestCities()                               { send(ClientRequest.getCities()); }
    public void requestCatalog()                              { send(ClientRequest.browseCatalog()); }
    public void createCity(String name, String desc, double oneTimePrice, double subscriptionPrice,
                           byte[] heroImageData) {
        send(ClientRequest.createCity(name, desc, oneTimePrice, subscriptionPrice, heroImageData));
    }

    /** City + optional first map in one request (see {@link common.ClientRequest#createCity}). */
    public void createCity(String name, String desc, double oneTimePrice, double subscriptionPrice,
                           byte[] heroImageData,
                           String firstMapDescription, byte[] firstMapImageData,
                           Double firstMapCenterLat, Double firstMapCenterLon, Integer firstMapZoom) {
        send(ClientRequest.createCity(name, desc, oneTimePrice, subscriptionPrice, heroImageData,
                firstMapDescription, firstMapImageData, firstMapCenterLat, firstMapCenterLon, firstMapZoom));
    }
    public void updateCity(int id, String name, String desc)  { send(ClientRequest.updateCity(id, name, desc)); }

    // ── Map ──
    public void requestMaps(int cityId)                       { send(ClientRequest.getMapsByCity(cityId)); }
    public void addMap(int cityId, String desc, byte[] img) {
        addMap(cityId, desc, img, null, null, null);
    }

    public void addMap(int cityId, String desc, byte[] img, Double centerLat, Double centerLon, Integer mapZoom) {
        send(ClientRequest.addMap(cityId, desc, img, centerLat, centerLon, mapZoom));
    }
    public void updateMap(int mapId, String desc, byte[] img) { send(ClientRequest.updateMap(mapId, desc, img)); }

    /** §2 — Record external cartography basemap update; notifies all editorial staff. */
    public void notifyExternalMapUpdate(int cityId, int mapId, String note) {
        if (isCustomer()) return;
        send(ClientRequest.notifyExternalMapUpdate(cityId, mapId, note != null ? note : ""));
    }
    public void viewMap(int mapId)                            { send(ClientRequest.viewMap(currentUserId, mapId)); }
    public void downloadMap(int mapId)                        { send(ClientRequest.downloadMap(currentUserId, mapId)); }
    public void downloadVisitList(int mapId)                  { send(ClientRequest.downloadVisitList(currentUserId, mapId)); }

    // ── POI ──
    public void requestPoisByMap(int mapId)                   { send(ClientRequest.getPoisByMap(mapId)); }
    public void requestPoisByCity(int cityId)                 { send(ClientRequest.getPoisByCity(cityId)); }
    public void addPoi(int mapId, String name, double x, double y,
                       int catId, String desc, String access, byte[] img) { send(ClientRequest.addPoi(mapId, name, x, y, catId, desc, access, img)); }
    public void updatePoi(int poiId, String name, double x, double y,
                          int catId, String desc, String access, byte[] img) { send(ClientRequest.updatePoi(poiId, name, x, y, catId, desc, access, img)); }
    public void deletePoi(int poiId)                          { send(ClientRequest.deletePoi(poiId)); }

    // ── Category ──
    public void requestCategories()                           { send(ClientRequest.getCategories()); }
    public void addCategory(String name)                      { send(ClientRequest.addCategory(name)); }

    // ── Tour ──
    public void requestTours(int cityId)                      { send(ClientRequest.getToursByCity(cityId)); }
    public void addTour(int cityId, String desc, List<TourStop> stops)
                                                               { send(ClientRequest.addTour(cityId, desc, stops)); }
    public void updateTour(int tourId, String desc, List<TourStop> stops)
                                                               { send(ClientRequest.updateTour(tourId, desc, stops)); }
    public void deleteTour(int tourId)                        { send(ClientRequest.deleteTour(tourId)); }

    // ── Version ──
    public void requestCity(int cityId)                       { send(ClientRequest.getCity(cityId)); }

    /** Remember which city hub is open so back navigation can reload maps/tours. */
    public void setActiveCityHubId(int cityId) {
        this.activeCityHubId = cityId;
    }

    /** Reload city metadata, maps, POIs, and tours for the city hub (listeners on screen key {@code CITY}). */
    public void refreshCityHub(int cityId) {
        if (cityId <= 0) return;
        requestCity(cityId);
        requestMaps(cityId);
        requestPoisByCity(cityId);
        requestTours(cityId);
    }

    public void refreshActiveCityHubIfAny() {
        if (activeCityHubId > 0) {
            refreshCityHub(activeCityHubId);
        }
    }
    public void requestPendingVersions()                      { send(ClientRequest.getPendingVersions()); }
    public void submitVersion(int cityId)                     { send(ClientRequest.submitVersion(cityId)); }
    public void approveVersion(int vId)                       { send(ClientRequest.approveVersion(vId, currentUserId)); }
    public void rejectVersion(int vId, String reason)         { send(ClientRequest.rejectVersion(vId, reason)); }
    public void requestVersionDetail(int versionId)           { send(ClientRequest.getVersionDetail(versionId)); }

    /**
     * Opens version review only when the version is still in the pending queue; otherwise routes to the approval list.
     */
    public void openVersionReview(Navigator nav, int versionId) {
        if (nav == null) return;
        if (pendingVersionIds.contains(versionId)) {
            nav.pushVersionReviewScreen(this, versionId);
            return;
        }
        if (pendingVersionIds.isEmpty()) {
            deferredVersionReviewId = versionId;
            requestPendingVersions();
            return;
        }
        fireStatus("That version is no longer pending — opening the approval queue.");
        requestNotifications();
        nav.showVersionApproval(this);
    }
    public void requestMapDelete(int mapId)                   { send(ClientRequest.requestMapDelete(mapId)); }
    public void requestPendingMapDeletions()                 { send(ClientRequest.getPendingMapDeletions()); }
    public void approveMapDeletion(int pendingId)            { send(ClientRequest.approveMapDeletion(pendingId)); }
    public void rejectMapDeletion(int pendingId)             { send(ClientRequest.rejectMapDeletion(pendingId)); }
    public void requestCityDelete(int cityId)                { send(ClientRequest.requestCityDelete(cityId)); }
    public void requestPendingCityDeletions()                { send(ClientRequest.getPendingCityDeletions()); }
    public void approveCityDeletion(int pendingId)           { send(ClientRequest.approveCityDeletion(pendingId)); }
    public void rejectCityDeletion(int pendingId)            { send(ClientRequest.rejectCityDeletion(pendingId)); }
    public void setCityCustomerVisibility(int cityId, boolean hidden) {
        send(ClientRequest.setCityCustomerVisibility(cityId, hidden));
    }
    public void setMapCustomerVisibility(int mapId, boolean hidden) {
        send(ClientRequest.setMapCustomerVisibility(mapId, hidden));
    }
    public void requestOpenServiceRequestCount()              { send(ClientRequest.countOpenServiceRequests()); }

    // ── Search ──
    public void search(String query)                          { send(ClientRequest.search(query)); }

    /** Catalog search scope: {@code CITY}, {@code POI}, or {@code BOTH}. */
    public void search(String query, String searchMode) {
        send(ClientRequest.search(query, searchMode));
    }

    // ── Purchase ──
    public void purchaseOneTime(int cityId)                   { send(ClientRequest.purchaseOneTime(currentUserId, cityId)); }
    public void purchaseSubscription(int cityId, int months)  { send(ClientRequest.purchaseSubscription(currentUserId, cityId, months)); }
    public void renewSubscription(int purchaseId)             { send(ClientRequest.renewSubscription(purchaseId)); }
    public void cancelSubscription(int purchaseId)            { send(ClientRequest.cancelSubscription(purchaseId)); }
    public void requestPurchaseHistory()                      { send(ClientRequest.getPurchaseHistory(currentUserId)); }

    /**
     * Reload purchase history so every screen that listens for {@link MessageType#GET_PURCHASE_HISTORY}
     * (home, catalog, city hub, etc.) can refresh owned-city buttons after a purchase or renewal.
     */
    public void refreshAfterCustomerPurchase() {
        if (isCustomer()) {
            requestPurchaseHistory();
        }
    }

    /**
     * After version/price approval (or submit-for-approval), reload lists, catalog, notifications,
     * and any open city hub so all screens show current data without a manual refresh.
     */
    public void refreshAfterApprovalWorkflow() {
        requestNotifications();
        if (isCustomer()) {
            requestCatalog();
            refreshAfterCustomerPurchase();
        } else {
            requestCities();
        }
        if (isCompanyManager()) {
            requestPendingPrices();
        }
        if (isCompanyManager() || isContentManager()) {
            requestPendingVersions();
        }
        refreshActiveCityHubIfAny();
    }

    private static boolean isCustomerPurchaseCompletion(MessageType type, ServerResponse resp) {
        if (!resp.isSuccess()) return false;
        return type == MessageType.PURCHASE_ONE_TIME
                || type == MessageType.PURCHASE_SUBSCRIPTION
                || type == MessageType.RENEW_SUBSCRIPTION
                || type == MessageType.CANCEL_SUBSCRIPTION;
    }

    private static boolean isApprovalWorkflowCompletion(MessageType type, ServerResponse resp) {
        if (!resp.isSuccess()) return false;
        return type == MessageType.APPROVE_VERSION
                || type == MessageType.REJECT_VERSION
                || type == MessageType.SUBMIT_VERSION
                || type == MessageType.APPROVE_PRICE
                || type == MessageType.REJECT_PENDING_PRICE
                || type == MessageType.SET_PRICES;
    }

    /** Company manager: load another user's purchase history (server-enforced). */
    public void requestPurchaseHistoryForUser(int userId) {
        if (!isCompanyManager()) return;
        send(ClientRequest.getPurchaseHistory(userId));
    }

    public void requestMyProfile() {
        if (!isCustomer()) return;
        send(ClientRequest.getMyProfile());
    }

    public void updateMyProfile(String firstName, String lastName, String email,
                                String phone, String paymentTerms) {
        if (!isCustomer()) return;
        send(ClientRequest.updateMyProfile(firstName, lastName, email, phone, paymentTerms));
    }

    public void changeMyPassword(String currentPassword, String newPassword) {
        if (!isCustomer()) return;
        send(ClientRequest.changeMyPassword(currentPassword, newPassword));
    }

    public void requestPoiPlacesByCity(int cityId) {
        send(ClientRequest.getPoiPlacesByCity(cityId));
    }

    public void addPoiPlacement(int poiPlaceId, int mapId, double x, double y) {
        send(ClientRequest.addPoiPlacement(poiPlaceId, mapId, x, y));
    }
    public void requestMyPurchases()                          { send(ClientRequest.getMyPurchases(currentUserId)); }

    // ── Price ──
    public void updateCityPrice(int cityId, double price)     { send(ClientRequest.updateCityPrice(cityId, price)); }
    public void setPrices(int cityId, double otp, double subp){ send(ClientRequest.setPrices(cityId, otp, subp)); }
    public void approvePrice(int cityId)                      { send(ClientRequest.approvePrice(cityId, currentUserId)); }

    public void rejectPendingPrice(int cityId) {
        if (!isCompanyManager()) return;
        send(ClientRequest.rejectPendingPrice(cityId, currentUserId));
    }
    public void requestPendingPrices()                        { send(ClientRequest.getPendingPrices()); }

    // ── Customer Service ──
    public void requestBotChat(String message, String lastTopic) {
        send(ClientRequest.botChat(currentUserId, message, lastTopic));
    }

    public void submitServiceRequest(String subject, String msg)
                                                               { send(ClientRequest.submitServiceRequest(currentUserId, subject, msg)); }
    public void requestMyServiceRequests()                    { send(ClientRequest.getMyRequests(currentUserId)); }
    public void requestAllServiceRequests()                   { send(ClientRequest.getAllRequests()); }
    public void respondToServiceRequest(int reqId, String resp)
                                                               { send(ClientRequest.respondToRequest(reqId, resp, currentUserId)); }

    // ── Reports ──
    public void requestActivityReport(Integer cityId, String from, String to)
                                                               { send(ClientRequest.getActivityReport(cityId, from, to)); }
    public void requestDailyStats()                           { send(ClientRequest.getDailyStats()); }

    // ── User Management ──
    public void requestAllUsers()                             { send(ClientRequest.getAllUsers()); }
    public void requestUser(int userId)                       { send(ClientRequest.getUser(userId)); }
    public void updateUser(int userId, String fn, String ln, String email, String phone, String role)
                                                               { send(ClientRequest.updateUser(userId, fn, ln, email, phone, role)); }

    public void addUser(String un, String pw, String fn, String ln, String email, String phone, String role, String empId)
                                                               { send(ClientRequest.addUser(un, pw, fn, ln, email, phone, role, empId)); }
    public void checkAccess(int cityId)                        { send(ClientRequest.checkAccess(currentUserId, cityId)); }

    // ── Notifications ──
    public void requestNotifications()                        { send(ClientRequest.getNotifications(currentUserId)); }
    public void markNotificationRead(int notifId)             { send(ClientRequest.markNotificationRead(notifId)); }

    public void markNotificationsRead(List<Integer> notificationIds) {
        if (notificationIds == null || notificationIds.isEmpty()) return;
        send(ClientRequest.markNotificationsRead(currentUserId, notificationIds));
    }

    public void runDailyMaintenance()                         { send(ClientRequest.runDailyMaintenance()); }

    // ══════════════ Incoming Message Handling ══════════════

    private void handleServerMessage(Object msg) {
        Platform.runLater(() -> {
            if (msg instanceof ServerResponse resp) {
                MessageType type = resp.getRequestType();

                if (type == MessageType.GET_CITY) {
                    if (resp.isSuccess()) {
                        City city = resp.getDataAs();
                        if (pendingCityNavigation != null && city != null) {
                            if (isCustomer() && !city.isApproved()) {
                                pendingCityNavigation = null;
                                fireStatus("This city is not published yet — it does not appear in the catalog.");
                            } else {
                                Consumer<City> cb = pendingCityNavigation;
                                pendingCityNavigation = null;
                                cb.accept(city);
                            }
                        }
                    } else {
                        pendingCityNavigation = null;
                    }
                }

                if (type == MessageType.GET_NOTIFICATIONS && resp.isSuccess()) {
                    List<Notification> list = resp.getDataAs();
                    if (notificationBannerConsumer != null && list != null) {
                        notificationBannerConsumer.accept(list);
                    }
                    // Keep notifications in the top banner only (no modal popup).
                }

                if (type == MessageType.GET_PENDING_VERSIONS && resp.isSuccess()) {
                    updatePendingVersionIds(resp.getDataAs());
                    if (deferredVersionReviewId != null && navigator != null) {
                        int want = deferredVersionReviewId;
                        deferredVersionReviewId = null;
                        if (pendingVersionIds.contains(want)) {
                            navigator.pushVersionReviewScreen(this, want);
                        } else {
                            fireStatus("That version is no longer pending — opening the approval queue.");
                            requestNotifications();
                            navigator.showVersionApproval(this);
                        }
                    }
                }

                if (type == MessageType.UPDATE_MY_PROFILE && resp.isSuccess()) {
                    Customer c = resp.getDataAs();
                    if (c != null && c.getEmail() != null) {
                        setCurrentEmail(c.getEmail());
                    }
                }

                // Special handling for LOGIN
                if (type == MessageType.LOGIN && resp.isSuccess()) {
                    LoginResponse lr = resp.getDataAs();
                    setSession(lr);
                    updateWindowTitle();
                    startSessionRefresh();
                    fireStatus("Logged in as " + currentUsername + " (" + getDisplayRole() + ")");
                    if (navigator != null) navigator.showHome(this);
                    requestNotifications();
                }

                if (type == MessageType.MARK_NOTIFICATIONS_READ && resp.isSuccess()) {
                    requestNotifications();
                }

                if (type == MessageType.RUN_DAILY_MAINTENANCE && resp.isSuccess()) {
                    requestNotifications();
                    refreshAfterApprovalWorkflow();
                }

                if (isCustomerPurchaseCompletion(type, resp)) {
                    refreshAfterCustomerPurchase();
                }

                if (isApprovalWorkflowCompletion(type, resp)) {
                    refreshAfterApprovalWorkflow();
                }

                // Notifications are now displayed in the home page panel

                // Fire to all registered listeners for this message type
                for (Map<MessageType, Consumer<ServerResponse>> screenListeners : listeners.values()) {
                    Consumer<ServerResponse> handler = screenListeners.get(type);
                    if (handler != null) {
                        handler.accept(resp);
                    }
                }

                // Update status (avoid wiping view-specific text with generic "OK")
                if (!resp.isSuccess()) {
                    fireStatus("Error: " + resp.getMessage());
                } else if (type != MessageType.LOGIN && type != MessageType.BOT_CHAT) {
                    String m = resp.getMessage();
                    if (m != null && !"OK".equals(m)) {
                        fireStatus(m);
                    }
                }
                return;
            }

            // Legacy fallback (shouldn't normally happen with new server)
            if (msg instanceof String s) {
                fireStatus("Server: " + s);
            } else {
                fireStatus("Server sent: " + msg);
            }
        });
    }

    private void fireStatus(String s) {
        for (Consumer<String> cb : statusListeners.values()) {
            cb.accept(s);
        }
    }

    private void updatePendingVersionIds(List<CityVersion> versions) {
        pendingVersionIds.clear();
        if (versions == null) return;
        pendingVersionIds.addAll(
                versions.stream()
                        .filter(v -> "PENDING".equals(v.getStatus()))
                        .map(CityVersion::getId)
                        .collect(Collectors.toSet()));
    }
}
