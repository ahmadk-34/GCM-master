package client;

import common.City;
import common.CityMap;
import common.Tour;
import javafx.geometry.Insets;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;

import java.util.ArrayDeque;
import java.util.Deque;

/**
 * Pushes new JavaFX {@link Scene}s onto a stack so Back returns to the previous screen; {@link #showLogin} / {@link #showHome}
 * replace the stack. Wraps content with optional notification banner and (for customers) the chat overlay.
 */
public class Navigator {

    private final Stage stage;
    private final Deque<Scene> history = new ArrayDeque<>();
    private ClientController clientController;
    private ChatOverlayManager chatOverlay;
    /**
     * Each {@link Scene} has its own banner {@link VBox}. Reusing one node across scenes removes it from
     * the previous scene's graph — that breaks {@link #back()} history (top bar / content disappear).
     */
    private VBox activeNotificationBannerHost;

    private static final Object USERDATA_NOTIFICATION_BANNER = "GCM_NOTIFICATION_BANNER";

    public Navigator(Stage stage) {
        this.stage = stage;
    }

    public Stage getStage() {
        return stage;
    }

    /** Required for customer floating chat overlay (call once after creating {@link ClientController}). */
    public void setClientController(ClientController c) {
        this.clientController = c;
        this.chatOverlay = c != null ? new ChatOverlayManager(c) : null;
        if (c != null) {
            c.setNotificationBannerConsumer(list -> {
                VBox host = activeNotificationBannerHost != null
                        ? activeNotificationBannerHost
                        : findNotificationBannerInScene(stage.getScene());
                if (host != null) {
                    TopNotificationBanner.render(host, list, this, c);
                }
            });
        }
    }

    // ══════════════ Core Navigation ══════════════

    public void showLogin(ClientController c) {
        if (activeNotificationBannerHost != null) {
            TopNotificationBanner.clear(activeNotificationBannerHost);
        }
        activeNotificationBannerHost = null;
        setSceneKeepWindow(new LoginView(this, c).getRoot(), true);
    }

    public void showHome(ClientController c) {
        setSceneKeepWindow(new HomeView(this, c).getRoot(), true);
    }

    public void showRegistration(ClientController c) {
        pushAndShow(new RegistrationView(this, c).getRoot());
    }

    // ── Catalog (accessible without login) ──
    public void showCatalog(ClientController c) {
        pushAndShow(new CatalogBrowseView(this, c).getRoot());
    }

    // ── City & Map (Content Management – Pair 1) ──
    public void goToCity(ClientController c, City city) {
        pushAndShow(new CityView(this, c, city).getRoot());
    }

    public void showCreateCity(ClientController c) {
        pushAndShow(new CreateCityView(this, c).getRoot());
    }

    public void showEditCity(ClientController c, City city) {
        pushAndShow(new EditCityView(this, c, city).getRoot());
    }

    public void showAddMap(ClientController c, int cityId) {
        showAddMap(c, cityId, null);
    }

    /** @param cityNameHint optional; prefills OSM place search (e.g. city name). */
    public void showAddMap(ClientController c, int cityId, String cityNameHint) {
        pushAndShow(new AddMapView(this, c, cityId, cityNameHint).getRoot());
    }

    public void showMapEditor(ClientController c, CityMap map) {
        pushAndShow(new MapEditorView(this, c, map).getRoot());
    }

    public void showEditMap(ClientController c, CityMap map) {
        pushAndShow(new EditMapView(this, c, map).getRoot());
    }

    public void showManageCategories(ClientController c) {
        pushAndShow(new ManageCategoriesView(this, c).getRoot());
    }

    public void showAddTour(ClientController c, int cityId) {
        pushAndShow(new AddTourView(this, c, cityId).getRoot());
    }

    public void showEditTour(ClientController c, Tour tour) {
        pushAndShow(new EditTourView(this, c, tour).getRoot());
    }

    public void showVersionApproval(ClientController c) {
        pushAndShow(new VersionApprovalView(this, c).getRoot());
    }

    /** Pending version: full diff vs last publish, approve/reject. */
    public void showVersionReview(ClientController c, int versionId) {
        c.openVersionReview(this, versionId);
    }

    void pushVersionReviewScreen(ClientController c, int versionId) {
        pushAndShow(new VersionReviewView(this, c, versionId).getRoot());
    }

    // ── Customer / Purchase (Pair 2) ──
    public void showPurchase(ClientController c, City city) {
        pushAndShow(new PurchaseView(this, c, city).getRoot());
    }

    public void showMyPurchases(ClientController c) {
        pushAndShow(new MyPurchasesView(this, c).getRoot());
    }

    public void showMyProfile(ClientController c) {
        pushAndShow(new ProfileView(this, c).getRoot());
    }

    public void showMapViewer(ClientController c, CityMap map) {
        pushAndShow(new MapViewerView(this, c, map, null).getRoot());
    }

    /** Pass {@code city} when known so the viewer can open purchase/subscription flows. */
    public void showMapViewer(ClientController c, CityMap map, City city) {
        pushAndShow(new MapViewerView(this, c, map, city).getRoot());
    }

    // ── Management / Reports / Support (Pair 3) ──
    public void showDashboard(ClientController c) {
        pushAndShow(new DashboardView(this, c).getRoot());
    }

    public void showCityReport(ClientController c, Integer cityId) {
        pushAndShow(new CityReportView(this, c, cityId).getRoot());
    }

    public void showSetPrices(ClientController c) {
        pushAndShow(new SetPricesView(this, c).getRoot());
    }

    public void showUserManagement(ClientController c) {
        pushAndShow(new UserManagementView(this, c).getRoot());
    }

    public void showCustomerService(ClientController c) {
        pushAndShow(new CustomerServiceView(this, c).getRoot());
    }

    public void showServiceInbox(ClientController c) {
        pushAndShow(new ServiceInboxView(this, c).getRoot());
    }

    // ══════════════ History Management ══════════════

    public boolean canGoBack() { return !history.isEmpty(); }

    public void back() {
        if (history.isEmpty()) return;
        boolean wasMax = stage.isMaximized();
        double w = stage.getWidth(), h = stage.getHeight();
        Scene prev = history.pop();
        attachStyles(prev);
        stage.setScene(prev);
        stage.setMaximized(wasMax);
        if (!wasMax) { stage.setWidth(w); stage.setHeight(h); }
        activeNotificationBannerHost = findNotificationBannerInScene(prev);
        if (chatOverlay != null) {
            chatOverlay.ensureChatOnCurrentScene(prev);
        }
        if (clientController != null && clientController.isLoggedIn()) {
            clientController.requestNotifications();
            if (clientController.isCustomer()) {
                clientController.requestCatalog();
                clientController.refreshAfterCustomerPurchase();
            }
            clientController.refreshActiveCityHubIfAny();
        }
    }

    // ══════════════ Internal ══════════════

    private void pushAndShow(Parent root) {
        Scene current = stage.getScene();
        if (current != null) history.push(current);
        setSceneKeepWindow(root, false);
        if (clientController != null && clientController.isLoggedIn()) {
            clientController.requestNotifications();
            if (clientController.isCustomer()) {
                clientController.requestCatalog();
            }
        }
    }

    private Parent wrapWithChat(Parent root) {
        if (chatOverlay == null || clientController == null || !clientController.isCustomer()) {
            return root;
        }
        return chatOverlay.wrap(root);
    }

    private Parent wrapWithBanner(Parent root) {
        if (clientController == null || !clientController.isLoggedIn()) {
            return root;
        }
        VBox bannerStrip = new VBox(8);
        bannerStrip.setPadding(new Insets(8, 12, 0, 12));
        bannerStrip.setUserData(USERDATA_NOTIFICATION_BANNER);
        activeNotificationBannerHost = bannerStrip;
        VBox shell = new VBox(0);
        shell.getChildren().addAll(bannerStrip, root);
        VBox.setVgrow(root, Priority.ALWAYS);
        return shell;
    }

    private void setSceneKeepWindow(Parent root, boolean clearHistory) {
        boolean wasMax = stage.isMaximized();
        double w = stage.getWidth(), h = stage.getHeight();
        Parent effective = wrapWithBanner(wrapWithChat(root));
        Scene scene = new Scene(effective);
        attachStyles(scene);
        if (clearHistory) history.clear();
        stage.setScene(scene);
        stage.setMaximized(wasMax);
        if (!wasMax) { stage.setWidth(w); stage.setHeight(h); }
        if (clientController != null && clientController.isLoggedIn()) {
            activeNotificationBannerHost = findNotificationBannerInScene(scene);
        } else {
            activeNotificationBannerHost = null;
        }
    }

    private void attachStyles(Scene scene) {
        Styles.applyTo(scene);
    }

    private static VBox findNotificationBannerInScene(Scene scene) {
        if (scene == null || scene.getRoot() == null) {
            return null;
        }
        return findNotificationBannerRecursive(scene.getRoot());
    }

    private static VBox findNotificationBannerRecursive(Node node) {
        if (node instanceof VBox v && USERDATA_NOTIFICATION_BANNER.equals(v.getUserData())) {
            return v;
        }
        if (node instanceof Parent p) {
            for (Node child : p.getChildrenUnmodifiable()) {
                VBox found = findNotificationBannerRecursive(child);
                if (found != null) {
                    return found;
                }
            }
        }
        return null;
    }
}
