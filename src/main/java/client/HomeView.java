package client;

import common.City;
import common.CitySearchHit;
import common.CityVersion;
import common.MessageType;
import common.PendingCityDeletionDTO;
import common.PendingMapDeletionDTO;
import common.Purchase;
import common.ServerResponse;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.animation.PauseTransition;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.application.Platform;
import javafx.scene.Parent;
import javafx.scene.control.*;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.*;
import javafx.util.Duration;

import java.util.*;
import java.util.stream.Collectors;

/**
 * Post-login landing: role-specific dashboard panels (pending versions, price changes, deletions), city browse/edit entry points,
 * search, and customer catalog tiles.
 */
public class HomeView {

    private final Navigator nav;
    private final ClientController controller;

    private final VBox content = new VBox(16);
    private final Label status = new Label("Loading...");

    private final ObservableList<City> cities = FXCollections.observableArrayList();
    private final TilePane citiesPane = new TilePane();
    private Label searchHint;
    /** Customer: full catalog for clearing search without a server round-trip */
    private final List<City> customerCatalogCities = new ArrayList<>();
    /** Staff: all cities from GET_CITIES for local name/description filter */
    private final List<City> staffCityCache = new ArrayList<>();
    private TextField citySearchField;
    /** Customer catalog search scope (wire: BOTH / CITY / POI). */
    private ComboBox<String> catalogSearchScope;

    private final VBox dashboardSection = new VBox(16);
    private final TilePane pendingPricesPane = new TilePane();
    private final TilePane pendingVersionsPane = new TilePane();
    private final TilePane pendingMapDeletionPane = new TilePane();
    private final TilePane pendingCityDeletionPane = new TilePane();
    private final HBox statsBar = new HBox(20);
    private Label openServiceInboxBadge;

    private ScrollPane homeRootScroll;
    private Label citiesSectionHeader;
    private int statsCityCount;
    private long statsPendingPrices;
    private long statsPendingVersions;
    private long statsOpenServiceRequests;

    private VBox actionCenterPanel;
    private Label actionCenterSummary;

    /** When set, next GET_PENDING_VERSIONS response opens detail for this version id */
    private Integer openVersionDetailId;

    private final Set<Integer> ownedCityIds = new HashSet<>();
    private final Map<Integer, Purchase> activePurchases = new HashMap<>();

    public HomeView(Navigator nav, ClientController controller) {
        this.nav = nav;
        this.controller = controller;

        status.getStyleClass().add("status-label");

        buildDashboardSection();
        buildCitiesSection();
        registerListeners();
        requestData();
    }

    /** One grid: same city cards as always; search only changes which cities are listed. */
    private void applyHomeCityFilter() {
        if (citySearchField == null) return;
        String q = citySearchField.getText() != null ? citySearchField.getText().trim() : "";
        if (controller.isCustomer()) {
            if (q.isEmpty()) {
                cities.setAll(customerCatalogCities);
                renderCityCards();
                searchHint.setText(customerCatalogCities.isEmpty()
                        ? "No cities in catalog yet."
                        : "Showing all " + customerCatalogCities.size() + " cities. Narrow with search (maps, tours, places).");
                return;
            }
            controller.search(q, customerSearchModeWire());
        } else {
            if (staffCityCache.isEmpty()) {
                cities.clear();
                renderCityCards();
                searchHint.setText("Loading cities…");
                return;
            }
            if (q.isEmpty()) {
                cities.setAll(staffCityCache);
            } else {
                String lower = q.toLowerCase(Locale.ROOT);
                cities.setAll(staffCityCache.stream()
                        .filter(c -> {
                            String n = c.getName() != null ? c.getName().toLowerCase(Locale.ROOT) : "";
                            String d = c.getDescription() != null ? c.getDescription().toLowerCase(Locale.ROOT) : "";
                            return n.contains(lower) || d.contains(lower);
                        })
                        .toList());
            }
            renderCityCards();
            searchHint.setText(q.isEmpty()
                    ? "Showing all " + staffCityCache.size() + " cities."
                    : cities.size() + " cities match (name or description only on this screen).");
        }
    }

    private String customerSearchModeWire() {
        if (catalogSearchScope == null) {
            return "BOTH";
        }
        int i = catalogSearchScope.getSelectionModel().getSelectedIndex();
        return switch (i) {
            case 1 -> "CITY";
            case 2 -> "POI";
            default -> "BOTH";
        };
    }

    // ══════════════ Dashboard (Company Manager / Content Manager) ══════════════

    private void buildDashboardSection() {
        dashboardSection.setPadding(new Insets(0, 0, 8, 0));

        // All editorial staff (including CONTENT_EMPLOYEE) see open support-request count; server allows the same roles.
        if (controller.isCompanyManager() || controller.isContentManager()) {
            buildActionCenterPanel();
        }

        if (controller.isEmployee()) {
            openServiceInboxBadge = new Label("Service inbox: …");
            openServiceInboxBadge.setWrapText(true);
            openServiceInboxBadge.setMaxWidth(560);
            openServiceInboxBadge.setStyle("-fx-background-color: #fff7ed; -fx-padding: 10 14; -fx-background-radius: 8; "
                    + "-fx-border-color: #fdba74; -fx-border-radius: 8; -fx-text-fill: #9a3412; -fx-font-size: 13px;");
            openServiceInboxBadge.setOnMouseClicked(e -> nav.showServiceInbox(controller));
            openServiceInboxBadge.setStyle(openServiceInboxBadge.getStyle() + "-fx-cursor: hand;");
            dashboardSection.getChildren().add(openServiceInboxBadge);
        }

        if (!controller.isCompanyManager() && !controller.isContentManager()) {
            return;
        }

        if (controller.isCompanyManager()) {
            statsBar.setPadding(new Insets(8));
            statsBar.setAlignment(Pos.CENTER_LEFT);
            statsBar.setStyle("-fx-background-color: #f0f9ff; -fx-background-radius: 10; "
                    + "-fx-border-color: #bae6fd; -fx-border-radius: 10;");
            dashboardSection.getChildren().add(statsBar);

            Label pricesHeader = new Label("Pending Price Approvals");
            pricesHeader.setStyle("-fx-font-size: 14px; -fx-font-weight: bold; -fx-text-fill: #1e40af;");
            configureTilePane(pendingPricesPane);
            ScrollPane priceScroll = wrapInHorizontalScroll(pendingPricesPane);
            VBox priceSection = new VBox(6, pricesHeader, priceScroll);
            dashboardSection.getChildren().add(priceSection);
        }

        Label versionsHeader = new Label("Pending Version Approvals");
        versionsHeader.setStyle("-fx-font-size: 14px; -fx-font-weight: bold; -fx-text-fill: #1e40af;");
        configureTilePane(pendingVersionsPane);
        ScrollPane versionScroll = wrapInHorizontalScroll(pendingVersionsPane);
        VBox versionSection = new VBox(6, versionsHeader, versionScroll);
        dashboardSection.getChildren().add(versionSection);

        if (controller.isContentManager() || controller.isCompanyManager()) {
            Label mapDelHeader = new Label("Pending Map Removals (approval)");
            mapDelHeader.setStyle("-fx-font-size: 14px; -fx-font-weight: bold; -fx-text-fill: #1e40af;");
            configureTilePane(pendingMapDeletionPane);
            ScrollPane mapDelScroll = wrapInHorizontalScroll(pendingMapDeletionPane);
            VBox mapDelSection = new VBox(6, mapDelHeader, mapDelScroll);
            dashboardSection.getChildren().add(mapDelSection);

            Label cityDelHeader = new Label("Pending City Removals (approval)");
            cityDelHeader.setStyle("-fx-font-size: 14px; -fx-font-weight: bold; -fx-text-fill: #1e40af;");
            configureTilePane(pendingCityDeletionPane);
            ScrollPane cityDelScroll = wrapInHorizontalScroll(pendingCityDeletionPane);
            VBox cityDelSection = new VBox(6, cityDelHeader, cityDelScroll);
            dashboardSection.getChildren().add(cityDelSection);
        }
    }

    private void buildActionCenterPanel() {
        actionCenterPanel = new VBox(10);
        actionCenterPanel.getStyleClass().add("action-center-card");
        actionCenterPanel.setPadding(new Insets(14, 16, 14, 16));

        Label title = new Label("Action center");
        title.getStyleClass().add("action-center-title");

        actionCenterSummary = new Label("Loading pending work…");
        actionCenterSummary.setWrapText(true);
        actionCenterSummary.getStyleClass().add("action-center-summary");

        HBox buttons = new HBox(10);
        buttons.setAlignment(Pos.CENTER_LEFT);

        Button versionsBtn = new Button("Version approval");
        versionsBtn.getStyleClass().add("primary-btn");
        versionsBtn.setOnAction(e -> nav.showVersionApproval(controller));

        buttons.getChildren().add(versionsBtn);

        if (controller.isCompanyManager()) {
            Button pricesBtn = new Button("Approve prices");
            pricesBtn.getStyleClass().add("secondary-btn");
            pricesBtn.setOnAction(e -> nav.showSetPrices(controller));
            buttons.getChildren().add(pricesBtn);
        }

        Button inboxBtn = new Button("Service inbox");
        inboxBtn.getStyleClass().add("secondary-btn");
        inboxBtn.setOnAction(e -> nav.showServiceInbox(controller));
        buttons.getChildren().add(inboxBtn);

        if (controller.isCompanyManager()) {
            Button reportsBtn = new Button("Reports");
            reportsBtn.getStyleClass().add("secondary-btn");
            reportsBtn.setOnAction(e -> nav.showDashboard(controller));
            buttons.getChildren().add(reportsBtn);

            Button maintenanceBtn = new Button("Run maintenance now");
            maintenanceBtn.getStyleClass().add("secondary-btn");
            maintenanceBtn.setOnAction(e -> controller.runDailyMaintenance());
            buttons.getChildren().add(maintenanceBtn);
        }
        actionCenterPanel.getChildren().addAll(title, actionCenterSummary, buttons);
        dashboardSection.getChildren().add(0, actionCenterPanel);
        updateActionCenterSummary();
    }

    private void updateActionCenterSummary() {
        if (actionCenterSummary == null) return;
        StringBuilder sb = new StringBuilder();
        if (controller.isCompanyManager()) {
            sb.append(statsPendingVersions).append(" version(s) · ")
                    .append(statsPendingPrices).append(" price request(s)");
        } else {
            sb.append(statsPendingVersions).append(" version(s) pending");
        }
        if (controller.isEmployee()) {
            sb.append(" · ").append(statsOpenServiceRequests).append(" open support ticket(s)");
        }
        sb.append(" — data refreshes automatically every ~75s.");
        actionCenterSummary.setText(sb.toString());
    }

    private void configureTilePane(TilePane pane) {
        pane.setHgap(12);
        pane.setVgap(12);
        pane.setPadding(new Insets(4));
        pane.setPrefColumns(4);
    }

    private ScrollPane wrapInHorizontalScroll(TilePane pane) {
        ScrollPane sp = new ScrollPane(pane);
        sp.setFitToWidth(true);
        sp.setPrefHeight(150);
        sp.setMaxHeight(170);
        sp.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        sp.setVbarPolicy(ScrollPane.ScrollBarPolicy.AS_NEEDED);
        sp.setStyle("-fx-background-color: transparent; -fx-background: transparent;");
        return sp;
    }

    private void renderPendingPrices(List<City> pendingCities) {
        pendingPricesPane.getChildren().clear();
        if (pendingCities.isEmpty()) {
            Label empty = new Label("No pending price approvals");
            empty.setStyle("-fx-text-fill: #64748b; -fx-font-style: italic;");
            pendingPricesPane.getChildren().add(empty);
            return;
        }
        for (City c : pendingCities) {
            VBox card = new VBox(6);
            card.setPadding(new Insets(10));
            card.setPrefWidth(230);
            card.setStyle("-fx-background-color: #fffbeb; -fx-background-radius: 10; "
                    + "-fx-border-color: #fbbf24; -fx-border-radius: 10;");

            Label name = new Label(c.getName());
            name.setStyle("-fx-font-weight: bold; -fx-font-size: 13px;");

            Label prices = new Label(String.format("One-time: $%.2f | Sub: $%.2f/mo",
                    c.getOneTimePrice(), c.getSubscriptionPrice()));
            prices.setStyle("-fx-font-size: 11px; -fx-text-fill: #92400e;");

            Button approveBtn = new Button("Approve");
            approveBtn.setStyle("-fx-background-color: #16a34a; -fx-text-fill: white; "
                    + "-fx-background-radius: 6; -fx-cursor: hand; -fx-font-size: 11px;");
            approveBtn.setOnAction(e -> controller.approvePrice(c.getId()));

            Button denyBtn = new Button("Deny");
            denyBtn.setStyle("-fx-background-color: #dc2626; -fx-text-fill: white; "
                    + "-fx-background-radius: 6; -fx-cursor: hand; -fx-font-size: 11px;");
            denyBtn.setOnAction(e -> controller.rejectPendingPrice(c.getId()));

            HBox actions = new HBox(6, approveBtn, denyBtn);
            card.getChildren().addAll(name, prices, actions);
            pendingPricesPane.getChildren().add(card);
        }
    }

    private void renderPendingVersions(List<CityVersion> versions) {
        pendingVersionsPane.getChildren().clear();
        List<CityVersion> pending = versions.stream()
                .filter(v -> "PENDING".equals(v.getStatus()))
                .collect(Collectors.toList());

        if (pending.isEmpty()) {
            Label empty = new Label("No pending version approvals");
            empty.setStyle("-fx-text-fill: #64748b; -fx-font-style: italic;");
            pendingVersionsPane.getChildren().add(empty);
            return;
        }
        for (CityVersion v : pending) {
            VBox card = new VBox(6);
            card.setPadding(new Insets(10));
            card.setPrefWidth(230);
            card.setStyle("-fx-background-color: #f0f9ff; -fx-background-radius: 10; "
                    + "-fx-border-color: #7dd3fc; -fx-border-radius: 10; -fx-cursor: hand;");

            Label name = new Label(v.getCityName());
            name.setStyle("-fx-font-weight: bold; -fx-font-size: 13px;");

            Label ver = new Label("Version " + v.getVersionNumber() + " — " + v.getStatus());
            ver.setStyle("-fx-font-size: 11px; -fx-text-fill: #0369a1;");

            Label hint = new Label("Click card to review changes vs last publish, then approve or reject.");
            hint.setWrapText(true);
            hint.setMaxWidth(210);
            hint.setStyle("-fx-font-size: 10px; -fx-text-fill: #64748b;");

            card.setOnMouseClicked(e -> nav.showVersionReview(controller, v.getId()));

            Button approveBtn = new Button("Quick approve");
            approveBtn.setStyle("-fx-background-color: #16a34a; -fx-text-fill: white; "
                    + "-fx-background-radius: 6; -fx-cursor: hand; -fx-font-size: 11px;");
            approveBtn.setOnAction(e -> {
                e.consume();
                controller.approveVersion(v.getId());
            });

            Button rejectBtn = new Button("Reject…");
            rejectBtn.setStyle("-fx-background-color: #dc2626; -fx-text-fill: white; "
                    + "-fx-background-radius: 6; -fx-cursor: hand; -fx-font-size: 11px;");
            rejectBtn.setOnAction(e -> {
                e.consume();
                TextInputDialog dlg = new TextInputDialog();
                dlg.setTitle("Reject Version");
                dlg.setHeaderText("Reject version " + v.getVersionNumber() + " of " + v.getCityName());
                dlg.setContentText("Reason:");
                dlg.showAndWait().ifPresent(reason -> controller.rejectVersion(v.getId(), reason));
            });

            HBox actions = new HBox(6, approveBtn, rejectBtn);
            card.getChildren().addAll(name, ver, hint, actions);
            pendingVersionsPane.getChildren().add(card);
        }
    }

    private void renderPendingMapDeletions(List<PendingMapDeletionDTO> rows) {
        pendingMapDeletionPane.getChildren().clear();
        if (rows == null || rows.isEmpty()) {
            Label empty = new Label("No pending map removals");
            empty.setStyle("-fx-text-fill: #64748b; -fx-font-style: italic;");
            pendingMapDeletionPane.getChildren().add(empty);
            return;
        }
        for (PendingMapDeletionDTO p : rows) {
            VBox card = new VBox(6);
            card.setPadding(new Insets(10));
            card.setPrefWidth(260);
            card.setStyle("-fx-background-color: #fef2f2; -fx-background-radius: 10; "
                    + "-fx-border-color: #fecaca; -fx-border-radius: 10;");

            Label title = new Label(p.getCityName());
            title.setStyle("-fx-font-weight: bold; -fx-font-size: 13px;");
            Label mapL = new Label(p.getMapDescription() != null && !p.getMapDescription().isBlank()
                    ? p.getMapDescription() : ("Map #" + p.getMapId()));
            mapL.setWrapText(true);
            mapL.setStyle("-fx-font-size: 11px; -fx-text-fill: #991b1b;");
            Label by = new Label("Requested by: " + p.getRequestedByName());
            by.setStyle("-fx-font-size: 10px; -fx-text-fill: #64748b;");

            Button approveBtn = new Button("Approve removal");
            approveBtn.setStyle("-fx-background-color: #16a34a; -fx-text-fill: white; "
                    + "-fx-background-radius: 6; -fx-font-size: 11px;");
            approveBtn.setOnAction(e -> controller.approveMapDeletion(p.getId()));

            Button rejectBtn = new Button("Reject");
            rejectBtn.setStyle("-fx-background-color: #64748b; -fx-text-fill: white; "
                    + "-fx-background-radius: 6; -fx-font-size: 11px;");
            rejectBtn.setOnAction(e -> controller.rejectMapDeletion(p.getId()));

            card.getChildren().addAll(title, mapL, by, new HBox(8, approveBtn, rejectBtn));
            pendingMapDeletionPane.getChildren().add(card);
        }
    }

    private void renderPendingCityDeletions(List<PendingCityDeletionDTO> rows) {
        pendingCityDeletionPane.getChildren().clear();
        if (rows == null || rows.isEmpty()) {
            Label empty = new Label("No pending city removals");
            empty.setStyle("-fx-text-fill: #64748b; -fx-font-style: italic;");
            pendingCityDeletionPane.getChildren().add(empty);
            return;
        }
        for (PendingCityDeletionDTO p : rows) {
            VBox card = new VBox(6);
            card.setPadding(new Insets(10));
            card.setPrefWidth(260);
            card.setStyle("-fx-background-color: #fefce8; -fx-background-radius: 10; "
                    + "-fx-border-color: #facc15; -fx-border-radius: 10;");

            Label title = new Label(p.getCityName());
            title.setStyle("-fx-font-weight: bold; -fx-font-size: 13px;");
            Label sub = new Label("Entire city will be deleted (maps, tours, POIs, purchases).");
            sub.setWrapText(true);
            sub.setStyle("-fx-font-size: 10px; -fx-text-fill: #854d0e;");
            Label by = new Label("Requested by: " + p.getRequestedByName());
            by.setStyle("-fx-font-size: 10px; -fx-text-fill: #64748b;");

            Button approveBtn = new Button("Approve removal");
            approveBtn.setStyle("-fx-background-color: #16a34a; -fx-text-fill: white; "
                    + "-fx-background-radius: 6; -fx-font-size: 11px;");
            approveBtn.setOnAction(e -> controller.approveCityDeletion(p.getId()));

            Button rejectBtn = new Button("Reject");
            rejectBtn.setStyle("-fx-background-color: #64748b; -fx-text-fill: white; "
                    + "-fx-background-radius: 6; -fx-font-size: 11px;");
            rejectBtn.setOnAction(e -> controller.rejectCityDeletion(p.getId()));

            card.getChildren().addAll(title, sub, by, new HBox(8, approveBtn, rejectBtn));
            pendingCityDeletionPane.getChildren().add(card);
        }
    }

    private void renderStats(int cityCount, long pendingPriceCount, long pendingVersionCount) {
        statsPendingPrices = pendingPriceCount;
        statsPendingVersions = pendingVersionCount;
        updateActionCenterSummary();
        statsBar.getChildren().clear();
        statsBar.getChildren().addAll(
                buildStatNavButton("Cities", String.valueOf(cityCount), "#2563eb", this::scrollToCitiesSection),
                buildStatNavButton("Pending prices", String.valueOf(pendingPriceCount), "#d97706",
                        () -> nav.showSetPrices(controller)),
                buildStatNavButton("Pending versions", String.valueOf(pendingVersionCount), "#7c3aed",
                        () -> nav.showVersionApproval(controller))
        );
    }

    private Button buildStatNavButton(String title, String value, String accent, Runnable action) {
        Label valLbl = new Label(value);
        valLbl.setStyle("-fx-font-size: 22px; -fx-font-weight: bold; -fx-text-fill: " + accent + ";");
        Label nameLbl = new Label(title);
        nameLbl.setStyle("-fx-font-size: 11px; -fx-text-fill: #475569;");
        VBox graphic = new VBox(2, valLbl, nameLbl);
        graphic.setAlignment(Pos.CENTER);
        Button b = new Button();
        b.setGraphic(graphic);
        b.setOnAction(e -> action.run());
        b.setStyle("-fx-background-color: transparent; -fx-cursor: hand; -fx-underline: false; "
                + "-fx-padding: 4 14; -fx-border-color: transparent;");
        b.setFocusTraversable(true);
        return b;
    }

    private void scrollToCitiesSection() {
        if (homeRootScroll == null || citiesSectionHeader == null) return;
        Platform.runLater(() -> {
            double contentH = content.getBoundsInLocal().getHeight();
            double viewportH = homeRootScroll.getViewportBounds().getHeight();
            if (contentH <= viewportH + 1) {
                homeRootScroll.setVvalue(0);
                return;
            }
            double y = Math.max(0, citiesSectionHeader.getBoundsInParent().getMinY() - 12);
            double maxScroll = contentH - viewportH;
            homeRootScroll.setVvalue(Math.clamp(y / maxScroll, 0, 1));
        });
    }

    // ══════════════ Cities ══════════════

    private void buildCitiesSection() {
        citiesSectionHeader = new Label("Cities");
        citiesSectionHeader.getStyleClass().add("title-label");

        HBox actions = new HBox(10);
        actions.setPadding(new Insets(4, 0, 4, 0));

        if (controller.isContentEmployee() || controller.isContentManager()) {
            Button addCity = new Button("+ New City");
            addCity.getStyleClass().add("primary-btn");
            addCity.setOnAction(e -> nav.showCreateCity(controller));
            actions.getChildren().add(addCity);
        }

        citiesPane.setHgap(16);
        citiesPane.setVgap(16);
        citiesPane.setPadding(new Insets(8));
        citiesPane.setPrefColumns(3);

        ScrollPane scroll = new ScrollPane(citiesPane);
        scroll.setFitToWidth(true);
        scroll.setFitToHeight(true);
        scroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        VBox.setVgrow(scroll, Priority.ALWAYS);

        citySearchField = new TextField();
        citySearchField.setPromptText(controller.isCustomer()
                ? "Search catalog (scope on the left)…"
                : "Filter by city name or description…");
        citySearchField.setMaxWidth(400);
        if (controller.isCustomer()) {
            catalogSearchScope = new ComboBox<>(FXCollections.observableArrayList(
                    "City + maps + tours + places (both)",
                    "City / map / tour text only",
                    "Place of interest only"));
            catalogSearchScope.getSelectionModel().select(0);
            catalogSearchScope.setPrefWidth(260);
            catalogSearchScope.setOnAction(e -> applyHomeCityFilter());
        }
        Button searchBtn = new Button("Search");
        searchBtn.getStyleClass().add("primary-btn");
        Runnable applyFilter = this::applyHomeCityFilter;
        searchBtn.setOnAction(e -> applyFilter.run());
        citySearchField.setOnAction(e -> applyFilter.run());
        PauseTransition debounce = new PauseTransition(Duration.millis(350));
        debounce.setOnFinished(ev -> applyFilter.run());
        citySearchField.textProperty().addListener((obs, p, v) -> {
            debounce.stop();
            debounce.playFromStart();
        });
        searchHint = new Label("Loading…");
        searchHint.setWrapText(true);
        searchHint.setMaxWidth(720);
        searchHint.getStyleClass().add("status-label");
        HBox searchBar = controller.isCustomer()
                ? new HBox(10, catalogSearchScope, citySearchField, searchBtn)
                : new HBox(10, citySearchField, searchBtn);
        searchBar.setAlignment(Pos.CENTER_LEFT);

        content.setPadding(new Insets(16));
        if (controller.isCustomer()) {
            VBox welcome = new VBox(6);
            welcome.getStyleClass().add("welcome-card");
            welcome.setPadding(new Insets(14, 16, 14, 16));
            Label wTitle = new Label("Welcome, " + (controller.getCurrentUsername() != null
                    ? controller.getCurrentUsername() : "customer"));
            wTitle.getStyleClass().add("welcome-card-title");
            Label wBody = new Label(
                    "Browse published cities below. Use Help (bottom-right) for quick answers, "
                            + "My Purchases to renew or cancel subscriptions, and Support for staff follow-up.");
            wBody.setWrapText(true);
            wBody.setMaxWidth(720);
            wBody.getStyleClass().add("welcome-card-body");
            welcome.getChildren().addAll(wTitle, wBody);
            content.getChildren().add(welcome);
        }
        content.getChildren().addAll(dashboardSection, citiesSectionHeader, searchBar, searchHint, status, actions, scroll);
    }

    private void renderCityCards() {
        citiesPane.getChildren().clear();
        for (City c : cities) {
            VBox card = new VBox(8);
            card.getStyleClass().add("city-card");
            DraftUi.styleCityCardIfDraft(card, c);
            card.setPadding(new Insets(14));
            card.setPrefSize(280, 190);

            ImageView hero = new ImageView();
            hero.setFitWidth(252);
            hero.setFitHeight(78);
            hero.setPreserveRatio(true);
            Image heroImg = UIImages.cityHero(c, 252, 78);
            if (heroImg != null) hero.setImage(heroImg);

            Label name = new Label(c.getName());
            name.getStyleClass().add("city-title");

            Label desc = new Label(c.getDescription() != null ? c.getDescription() : "");
            desc.setWrapText(true);
            desc.setMaxHeight(36);
            desc.getStyleClass().add("status-label");

            String metaText = "Maps: " + c.getMapCount() + "  |  POIs: " + c.getPoiCount()
                    + "  |  Tours: " + c.getTourCount();
            if (controller.isEmployee() || controller.isManager()) {
                metaText += "  |  v" + c.getVersion() + (c.isApproved() ? " ✓" : " (draft)");
            }
            Label meta = new Label(metaText);
            meta.getStyleClass().add("status-label");
            meta.setStyle("-fx-font-size: 11px;");

            Label price = new Label(String.format("One-time: $%.2f  |  Sub: $%.2f/mo",
                    c.getOneTimePrice(), c.getSubscriptionPrice()));
            price.setStyle("-fx-font-size: 11px; -fx-text-fill: #2563eb;");

            HBox buttons = new HBox(8);
            buttons.setAlignment(Pos.CENTER_LEFT);

            if (controller.isCustomer()) {
                Purchase ap = activePurchases.get(c.getId());
                if (ap != null) {
                    Button openBtn = new Button("Open");
                    openBtn.getStyleClass().add("primary-btn");
                    openBtn.setOnAction(e -> nav.goToCity(controller, c));
                    Label owned = new Label("ONE_TIME".equals(ap.getPurchaseType()) ? "Owned" : "Subscribed");
                    owned.setStyle("-fx-background-color: #16a34a; -fx-text-fill: white; "
                            + "-fx-padding: 4 12; -fx-background-radius: 6; "
                            + "-fx-font-size: 11px; -fx-font-weight: bold;");
                    buttons.getChildren().addAll(openBtn, owned);
                } else {
                    Button buyBtn = new Button("Purchase");
                    buyBtn.getStyleClass().add("secondary-btn");
                    buyBtn.setOnAction(e -> nav.showPurchase(controller, c));
                    buttons.getChildren().add(buyBtn);
                }
            } else {
                Button openBtn = new Button("Open");
                openBtn.getStyleClass().add("primary-btn");
                openBtn.setOnAction(e -> nav.goToCity(controller, c));
                buttons.getChildren().add(openBtn);
            }

            // Subscription time-left for customers
            Label subInfo = null;
            if (controller.isCustomer()) {
                Purchase ap = activePurchases.get(c.getId());
                if (ap != null && "SUBSCRIPTION".equals(ap.getPurchaseType()) && ap.getExpiryDate() != null) {
                    try {
                        java.time.LocalDate exp = java.time.LocalDate.parse(ap.getExpiryDate(),
                                java.time.format.DateTimeFormatter.ofPattern("yyyy-MM-dd"));
                        long days = java.time.temporal.ChronoUnit.DAYS.between(java.time.LocalDate.now(), exp);
                        String color = days <= 3 ? "#dc2626" : days <= 14 ? "#d97706" : "#16a34a";
                        subInfo = new Label(days + " days left (expires " + ap.getExpiryDate() + ")");
                        subInfo.setStyle("-fx-font-size: 10px; -fx-font-weight: bold; -fx-text-fill: " + color + ";");
                    } catch (Exception ignored) {}
                }
            }

            if (controller.isEmployee() && c.isPendingCityDeletionRequest()) {
                Label pend = new Label("City removal pending approval");
                pend.setStyle("-fx-font-size: 10px; -fx-text-fill: #a16207; -fx-font-weight: bold;");
                if (controller.isEmployee() && c.isHiddenFromCustomers()) {
                    Label hid = new Label("Hidden from customers");
                    hid.setStyle("-fx-font-size: 10px; -fx-text-fill: #c2410c; -fx-font-weight: bold;");
                    card.getChildren().addAll(hero, name, pend, hid, desc, meta, price, buttons);
                } else {
                    card.getChildren().addAll(hero, name, pend, desc, meta, price, buttons);
                }
            } else if (controller.isEmployee() && c.isHiddenFromCustomers()) {
                Label hid = new Label("Hidden from customers");
                hid.setStyle("-fx-font-size: 10px; -fx-text-fill: #c2410c; -fx-font-weight: bold;");
                card.getChildren().addAll(hero, name, hid, desc, meta, price, buttons);
            } else {
                card.getChildren().addAll(hero, name, desc, meta, price, buttons);
            }
            if (subInfo != null) card.getChildren().add(subInfo);
            citiesPane.getChildren().add(card);
        }
    }

    private void applyCustomerPurchaseHistory(List<Purchase> purchases) {
        ownedCityIds.clear();
        activePurchases.clear();
        if (purchases != null) {
            for (Purchase p : purchases) {
                if (p.isActive()) {
                    ownedCityIds.add(p.getCityId());
                    activePurchases.put(p.getCityId(), p);
                }
            }
        }
        renderCityCards();
    }

    // ══════════════ Listeners ══════════════

    private void registerListeners() {
        controller.addListener("HOME", MessageType.GET_CITIES, resp -> {
            if (resp.isSuccess()) {
                List<City> list = resp.getDataAs();
                staffCityCache.clear();
                staffCityCache.addAll(list);
                applyHomeCityFilter();
                status.setText(list.size() + " cities loaded");
                if (controller.isCompanyManager()) {
                    statsCityCount = list.size();
                    renderStats(statsCityCount, statsPendingPrices, statsPendingVersions);
                }
            } else {
                status.setText("Error: " + resp.getMessage());
            }
        });

        controller.addListener("HOME", MessageType.BROWSE_CATALOG, resp -> {
            if (resp.isSuccess()) {
                List<CitySearchHit> hits = resp.getDataAs();
                customerCatalogCities.clear();
                customerCatalogCities.addAll(hits.stream().map(CitySearchHit::getCity).toList());
                String q = citySearchField != null && citySearchField.getText() != null
                        ? citySearchField.getText().trim() : "";
                if (q.isEmpty()) {
                    cities.setAll(customerCatalogCities);
                    renderCityCards();
                    searchHint.setText(customerCatalogCities.isEmpty()
                            ? "No cities in catalog."
                            : "Showing all " + customerCatalogCities.size()
                                    + " cities. Narrow with search (maps, tours, places).");
                } else {
                    controller.search(q, customerSearchModeWire());
                }
                status.setText(hits.size() + " cities available");
            }
        });

        controller.addListener("HOME", MessageType.SEARCH, resp -> {
            if (!controller.isCustomer()) return;
            String q = citySearchField != null && citySearchField.getText() != null
                    ? citySearchField.getText().trim() : "";
            if (q.isEmpty()) return;
            if (resp.isSuccess()) {
                List<CitySearchHit> hits = resp.getDataAs();
                List<City> found = hits.stream()
                        .map(CitySearchHit::getCity)
                        .filter(City::isApproved)
                        .toList();
                cities.setAll(found);
                renderCityCards();
                searchHint.setText(found.isEmpty()
                        ? "No cities match your search."
                        : "Showing " + found.size() + " matching cities (same cards as below — maps, prices, purchase status).");
            } else {
                searchHint.setText("Search error: " + resp.getMessage());
            }
        });

        if (controller.isCustomer()) {
            controller.addListener("HOME", MessageType.GET_PURCHASE_HISTORY, resp -> {
                if (resp.isSuccess()) {
                    applyCustomerPurchaseHistory(resp.getDataAs());
                }
            });
        }

        if (controller.isCompanyManager()) {
            controller.addListener("HOME", MessageType.GET_PENDING_PRICES, resp -> {
                if (resp.isSuccess()) {
                    List<City> pending = resp.getDataAs();
                    renderPendingPrices(pending);
                    if (controller.isCompanyManager()) {
                        statsPendingPrices = pending != null ? pending.size() : 0;
                        renderStats(statsCityCount, statsPendingPrices, statsPendingVersions);
                        updateActionCenterSummary();
                    }
                }
            });

            controller.addListener("HOME", MessageType.APPROVE_PRICE, resp -> {
                Toast.show(citiesPane.getScene() != null ? citiesPane.getScene().getWindow() : null,
                        resp.getMessage(), resp.isSuccess());
                if (resp.isSuccess()) controller.requestPendingPrices();
            });

            controller.addListener("HOME", MessageType.REJECT_PENDING_PRICE, resp -> {
                Toast.show(citiesPane.getScene() != null ? citiesPane.getScene().getWindow() : null,
                        resp.getMessage(), resp.isSuccess());
                if (resp.isSuccess()) controller.requestPendingPrices();
            });
        }

        if (controller.isEmployee()) {
            controller.addListener("HOME", MessageType.COUNT_OPEN_SERVICE_REQUESTS, resp -> {
                if (resp.isSuccess() && openServiceInboxBadge != null) {
                    Long n = resp.getDataAs();
                    long count = n != null ? n : 0L;
                    statsOpenServiceRequests = count;
                    updateActionCenterSummary();
                    if (count > 0) {
                        openServiceInboxBadge.setText("Service inbox: " + count + " open request"
                                + (count == 1 ? "" : "s") + " — click to open");
                        openServiceInboxBadge.setVisible(true);
                        openServiceInboxBadge.setManaged(true);
                    } else {
                        openServiceInboxBadge.setText("Service inbox: no open requests");
                        openServiceInboxBadge.setVisible(true);
                        openServiceInboxBadge.setManaged(true);
                    }
                }
            });
        }

        if (controller.isCompanyManager() || controller.isContentManager()) {
            controller.addListener("HOME", MessageType.GET_PENDING_MAP_DELETIONS, resp -> {
                if (resp.isSuccess()) {
                    List<PendingMapDeletionDTO> rows = resp.getDataAs();
                    renderPendingMapDeletions(rows);
                }
            });
            controller.addListener("HOME", MessageType.APPROVE_MAP_DELETION, resp -> {
                Toast.show(citiesPane.getScene() != null ? citiesPane.getScene().getWindow() : null,
                        resp.getMessage(), resp.isSuccess());
                if (resp.isSuccess()) controller.requestPendingMapDeletions();
            });
            controller.addListener("HOME", MessageType.REJECT_MAP_DELETION, resp -> {
                Toast.show(citiesPane.getScene() != null ? citiesPane.getScene().getWindow() : null,
                        resp.getMessage(), resp.isSuccess());
                if (resp.isSuccess()) controller.requestPendingMapDeletions();
            });
            controller.addListener("HOME", MessageType.GET_PENDING_CITY_DELETIONS, resp -> {
                if (resp.isSuccess()) {
                    List<PendingCityDeletionDTO> rows = resp.getDataAs();
                    renderPendingCityDeletions(rows);
                }
            });
            controller.addListener("HOME", MessageType.APPROVE_CITY_DELETION, resp -> {
                Toast.show(citiesPane.getScene() != null ? citiesPane.getScene().getWindow() : null,
                        resp.getMessage(), resp.isSuccess());
                if (resp.isSuccess()) {
                    controller.requestPendingCityDeletions();
                    controller.requestCities();
                }
            });
            controller.addListener("HOME", MessageType.REJECT_CITY_DELETION, resp -> {
                Toast.show(citiesPane.getScene() != null ? citiesPane.getScene().getWindow() : null,
                        resp.getMessage(), resp.isSuccess());
                if (resp.isSuccess()) controller.requestPendingCityDeletions();
            });
        }

        if (controller.isCompanyManager() || controller.isContentManager()) {
            controller.addListener("HOME", MessageType.GET_PENDING_VERSIONS, resp -> {
                if (resp.isSuccess()) {
                    List<CityVersion> versions = resp.getDataAs();
                    renderPendingVersions(versions);
                    if (controller.isCompanyManager() || controller.isContentManager()) {
                        long pendingCount = versions.stream()
                                .filter(v -> "PENDING".equals(v.getStatus())).count();
                        statsPendingVersions = pendingCount;
                        if (controller.isCompanyManager()) {
                            renderStats(statsCityCount, statsPendingPrices, statsPendingVersions);
                        } else {
                            updateActionCenterSummary();
                        }
                    }
                    if (openVersionDetailId != null) {
                        int want = openVersionDetailId;
                        openVersionDetailId = null;
                        versions.stream().filter(v -> v.getId() == want).findFirst()
                                .ifPresent(v -> nav.showVersionReview(controller, v.getId()));
                    }
                }
            });

            controller.addListener("HOME", MessageType.APPROVE_VERSION, resp -> {
                Toast.show(citiesPane.getScene() != null ? citiesPane.getScene().getWindow() : null,
                        resp.getMessage(), resp.isSuccess());
                if (resp.isSuccess()) controller.requestPendingVersions();
            });

            controller.addListener("HOME", MessageType.REJECT_VERSION, resp -> {
                Toast.show(citiesPane.getScene() != null ? citiesPane.getScene().getWindow() : null,
                        resp.getMessage(), resp.isSuccess());
                if (resp.isSuccess()) controller.requestPendingVersions();
            });
        }

        controller.addListener("HOME", MessageType.RUN_DAILY_MAINTENANCE, resp -> {
            Toast.show(citiesPane.getScene() != null ? citiesPane.getScene().getWindow() : null,
                    resp.getMessage(), resp.isSuccess());
        });

        controller.setOnStatus("HOME", status::setText);

        if (controller.isCustomer()) {
            java.util.function.Consumer<ServerResponse> onPurchaseDone = resp -> {
                if (resp.isSuccess()) {
                    controller.refreshAfterCustomerPurchase();
                    controller.requestCatalog();
                }
            };
            controller.addListener("HOME", MessageType.PURCHASE_ONE_TIME, onPurchaseDone);
            controller.addListener("HOME", MessageType.PURCHASE_SUBSCRIPTION, onPurchaseDone);
            controller.addListener("HOME", MessageType.RENEW_SUBSCRIPTION, onPurchaseDone);
        }
    }

    // ══════════════ Data Loading ══════════════

    private void requestData() {
        controller.requestNotifications();

        if (controller.isEmployee()) {
            controller.requestCities();
        } else {
            controller.requestCatalog();
            controller.requestPurchaseHistory();
        }

        if (controller.isCompanyManager()) {
            controller.requestPendingPrices();
        }
        if (controller.isCompanyManager() || controller.isContentManager()) {
            controller.requestPendingVersions();
            controller.requestPendingMapDeletions();
            controller.requestPendingCityDeletions();
        }
        if (controller.isEmployee()) {
            controller.requestOpenServiceRequestCount();
        }
    }

    public Parent getRoot() {
        homeRootScroll = new ScrollPane(content);
        homeRootScroll.setFitToWidth(true);
        homeRootScroll.setPannable(true);
        homeRootScroll.setStyle("-fx-background-color: transparent; -fx-background: transparent;");
        return new BaseLayout(nav, controller, "Home", homeRootScroll).getRoot();
    }
}
