package client;

import common.City;
import common.CitySearchHit;
import common.MessageType;
import common.Purchase;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.geometry.Insets;
import javafx.scene.Parent;
import javafx.scene.control.*;
import javafx.scene.layout.*;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Public catalog – accessible without login.
 */
public class CatalogBrowseView {

    private final Navigator nav;
    private final ClientController controller;
    private final ObservableList<CitySearchHit> rows = FXCollections.observableArrayList();
    private final TilePane citiesPane = new TilePane();
    private final Set<Integer> ownedCityIds = new HashSet<>();

    public CatalogBrowseView(Navigator nav, ClientController controller) {
        this.nav = nav;
        this.controller = controller;
    }

    public Parent getRoot() {
        Label title = new Label("City Map Catalog");
        title.getStyleClass().add("title-label");

        Label subtitle = new Label("Browse published cities: each card summarizes the map collection "
                + "(how many city maps, places of interest, and tours). Register as a customer with payment "
                + "terms to purchase.");
        subtitle.setWrapText(true);
        subtitle.setMaxWidth(720);
        subtitle.getStyleClass().add("status-label");

        Label status = new Label("Loading catalog...");
        status.getStyleClass().add("status-label");

        // Search bar (no login — §2 scope: city / POI / both)
        ComboBox<String> scope = new ComboBox<>(FXCollections.observableArrayList(
                "City + maps + tours + places (both)",
                "City / map / tour text only",
                "Place of interest only"));
        scope.getSelectionModel().select(0);
        scope.setPrefWidth(260);

        TextField searchField = new TextField();
        searchField.setPromptText("Search the public catalog…");
        searchField.setMaxWidth(360);

        Button searchBtn = new Button("Search");
        searchBtn.getStyleClass().add("primary-btn");
        searchBtn.setOnAction(e -> {
            String q = searchField.getText().trim();
            if (q.isBlank()) {
                controller.requestCatalog();
                return;
            }
            int idx = scope.getSelectionModel().getSelectedIndex();
            String mode = switch (idx) {
                case 1 -> "CITY";
                case 2 -> "POI";
                default -> "BOTH";
            };
            controller.search(q, mode);
        });

        Button loginBtn = new Button("Login / Register");
        loginBtn.getStyleClass().add("secondary-btn");
        loginBtn.setOnAction(e -> nav.showLogin(controller));

        HBox searchBar = new HBox(10, scope, searchField, searchBtn, loginBtn);

        citiesPane.setHgap(16); citiesPane.setVgap(16);
        citiesPane.setPadding(new Insets(8)); citiesPane.setPrefColumns(3);

        ScrollPane scroll = new ScrollPane(citiesPane);
        scroll.setFitToWidth(true); scroll.setFitToHeight(true);
        scroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        VBox.setVgrow(scroll, Priority.ALWAYS);

        controller.addListener("CATALOG", MessageType.BROWSE_CATALOG, resp -> {
            if (resp.isSuccess()) {
                List<CitySearchHit> list = resp.getDataAs();
                rows.setAll(list);
                renderCards();
                status.setText(list.size() + " cities available");
            }
        });

        controller.addListener("CATALOG", MessageType.SEARCH, resp -> {
            if (resp.isSuccess()) {
                List<CitySearchHit> list = resp.getDataAs();
                rows.setAll(list);
                renderCards();
                long shown = list.stream().map(CitySearchHit::getCity).filter(City::isApproved).count();
                status.setText(shown + " results found");
            }
        });

        controller.setOnStatus("CATALOG", status::setText);

        if (controller.isCustomer()) {
            controller.addListener("CATALOG", MessageType.GET_PURCHASE_HISTORY, resp -> {
                if (resp.isSuccess()) {
                    applyPurchaseHistory(resp.getDataAs());
                }
            });
            controller.requestPurchaseHistory();
        }

        controller.requestCatalog();

        VBox content = new VBox(12, title, subtitle, searchBar, status, scroll);
        content.setPadding(new Insets(24));
        content.setStyle("-fx-background-color: #f5f6fa;");
        return content;
    }

    private void applyPurchaseHistory(List<Purchase> purchases) {
        ownedCityIds.clear();
        if (purchases != null) {
            for (Purchase p : purchases) {
                if (p.isActive()) {
                    ownedCityIds.add(p.getCityId());
                }
            }
        }
        renderCards();
    }

    private void renderCards() {
        citiesPane.getChildren().clear();
        for (CitySearchHit hit : rows.stream().filter(h -> h.getCity().isApproved()).toList()) {
            City c = hit.getCity();
            VBox card = new VBox(8);
            card.getStyleClass().add("city-card");
            DraftUi.styleCityCardIfDraft(card, c);
            card.setPadding(new Insets(14));
            card.setPrefWidth(300);
            card.setMinHeight(Region.USE_COMPUTED_SIZE);

            Label name = new Label(c.getName());
            name.getStyleClass().add("city-title");

            Label desc = new Label(c.getDescription() != null ? c.getDescription() : "");
            desc.setWrapText(true);
            desc.getStyleClass().add("status-label");

            Label meta = new Label("Maps: " + c.getMapCount() + "  |  Places: " + c.getPoiCount()
                    + "  |  Tour routes: " + c.getTourCount());
            meta.setWrapText(true);
            meta.setStyle("-fx-font-size: 11px;");

            Label mapsHead = new Label("Map sheets (description)");
            mapsHead.setStyle("-fx-font-size: 11px; -fx-font-weight: bold;");
            Label mapsBody = new Label(hit.formatMapSheetsForDisplay().isBlank()
                    ? "(No map descriptions yet)"
                    : hit.formatMapSheetsForDisplay());
            mapsBody.setWrapText(true);
            mapsBody.setMaxWidth(280);
            mapsBody.getStyleClass().add("status-label");

            card.getChildren().addAll(name, desc, meta, mapsHead, mapsBody);

            if (!controller.isLoggedIn()) {
                Label hint = new Label("Purchases require a customer account.");
                hint.setWrapText(true);
                hint.setStyle("-fx-font-size: 10px; -fx-text-fill: #64748b;");
                Button cta = new Button("Log in or register");
                cta.getStyleClass().add("secondary-btn");
                cta.setOnAction(e -> nav.showLogin(controller));
                card.getChildren().addAll(hint, cta);
            } else if (controller.isCustomer()) {
                if (ownedCityIds.contains(c.getId())) {
                    Button open = new Button("Open city");
                    open.getStyleClass().add("primary-btn");
                    open.setOnAction(e -> nav.goToCity(controller, c));
                    card.getChildren().add(open);
                } else {
                    Button buy = new Button("Purchase");
                    buy.getStyleClass().add("primary-btn");
                    buy.setOnAction(e -> nav.showPurchase(controller, c));
                    card.getChildren().add(buy);
                }
            }

            citiesPane.getChildren().add(card);
        }
    }
}
