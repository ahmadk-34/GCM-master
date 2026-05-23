package client;

import common.*;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Parent;
import javafx.scene.control.*;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.*;

import java.io.ByteArrayInputStream;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Hub for one city: header with counts/prices, horizontal map cards, tour list, and role-specific actions
 * (add map/tour, edit, submit version, purchase/subscribe, etc.). Loads maps/tours/POIs via {@code CITY} listeners.
 */
public class CityView {

    private final Navigator nav;
    private final City city;
    private final ClientController controller;

    private final BorderPane content = new BorderPane();
    private final Label infoLabel = new Label();
    private final Label status = new Label("Ready");
    private final ObservableList<CityMap> maps = FXCollections.observableArrayList();
    private final HBox mapsRow = new HBox(16);
    private final VBox toursContainer = new VBox(16);

    private List<PointOfInterest> cityPois = List.of();
    private boolean mapsLoaded;
    private boolean toursLoaded;
    private boolean poisLoaded;
    private int displayedTourCount;
    private final AtomicBoolean versionSubmitting = new AtomicBoolean(false);
    private Button submitVersionButton;
    private Button purchaseBtn;
    private Button subscribeBtn;

    /** Updated from GET_CITY after edits (City DTO name/description are immutable). */
    private String headerName;
    private String headerDescription;

    public CityView(Navigator nav, ClientController controller, City city) {
        this.nav = nav;
        this.controller = controller;
        this.city = city;
        this.headerName = city.getName();
        this.headerDescription = city.getDescription() != null ? city.getDescription() : "";
        controller.setActiveCityHubId(city.getId());

        infoLabel.getStyleClass().add("title-label");
        status.getStyleClass().add("status-label");
        refreshHeader();

        VBox topBits = new VBox(8, infoLabel, status);
        if (!city.isApproved()) {
            Label draft = new Label("Draft — not visible to customers until a content manager approves a version. "
                    + "Content below is shown muted for editors.");
            draft.setWrapText(true);
            draft.setMaxWidth(Double.MAX_VALUE);
            draft.getStyleClass().add("draft-city-banner");
            topBits.getChildren().add(1, draft);
        }

        if (city.isPendingCityDeletionRequest()) {
            Label pendCity = new Label("City removal pending company approval — customers cannot open or purchase this city.");
            pendCity.setWrapText(true);
            pendCity.setMaxWidth(Double.MAX_VALUE);
            pendCity.setStyle("-fx-text-fill: #b91c1c; -fx-font-weight: bold; -fx-font-size: 12px;");
            topBits.getChildren().add(pendCity);
        }

        if (controller.isCompanyManager()) {
            CheckBox hideCity = new CheckBox("Hide this city from customers (not listed in catalog; cannot be purchased)");
            hideCity.setSelected(city.isHiddenFromCustomers());
            hideCity.setWrapText(true);
            hideCity.setOnAction(e ->
                    controller.setCityCustomerVisibility(city.getId(), hideCity.isSelected()));
            topBits.getChildren().add(hideCity);
        }

        VBox top = topBits;
        top.setPadding(new Insets(16));

        // Maps section — horizontal scrollable row
        Label mapsTitle = new Label("Maps");
        mapsTitle.getStyleClass().add("title-label");

        mapsRow.setPadding(new Insets(8));

        ScrollPane mapsScroll = new ScrollPane(mapsRow);
        // Let cards use their natural height; fitToHeight would squash the row into a short viewport.
        mapsScroll.setFitToHeight(false);
        // Enough room for full cards; outer page scroll still handles small windows.
        mapsScroll.setPrefHeight(325);
        mapsScroll.setMinHeight(300);
        mapsScroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.AS_NEEDED);
        mapsScroll.setVbarPolicy(ScrollPane.ScrollBarPolicy.AS_NEEDED);
        mapsScroll.setStyle("-fx-background-color: transparent; -fx-background: transparent; -fx-padding: 0 0 8 0;");

        // Tours section — takes remaining space
        Label toursTitle = new Label("Tours");
        toursTitle.getStyleClass().add("title-label");

        ScrollPane toursScroll = new ScrollPane(toursContainer);
        toursScroll.setFitToWidth(true);
        toursScroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        toursScroll.setMinHeight(220);
        toursScroll.setPrefHeight(300);

        // Action buttons
        HBox actions = new HBox(10);
        actions.setPadding(new Insets(8));

        if (controller.isContentEmployee() || controller.isContentManager()) {
            Button addMap = new Button("+ Add Map");
            addMap.getStyleClass().add("primary-btn");
            addMap.setOnAction(e -> nav.showAddMap(controller, city.getId(), city.getName()));

            Button addTour = new Button("+ Add Tour");
            addTour.getStyleClass().add("primary-btn");
            addTour.setOnAction(e -> nav.showAddTour(controller, city.getId()));

            Button editCity = new Button("Edit City");
            editCity.getStyleClass().add("secondary-btn");
            editCity.setOnAction(e -> nav.showEditCity(controller, city));

            submitVersionButton = new Button("Submit Version for Approval");
            submitVersionButton.getStyleClass().add("secondary-btn");
            submitVersionButton.setOnAction(e -> {
                if (!versionSubmitting.compareAndSet(false, true)) return;
                submitVersionButton.setDisable(true);
                controller.submitVersion(city.getId());
            });

            Button reqCityDel = new Button("Request city removal…");
            reqCityDel.getStyleClass().add("icon-btn");
            reqCityDel.setOnAction(e -> {
                Alert confirm = new Alert(Alert.AlertType.CONFIRMATION,
                        "Request company approval to remove this entire city (all maps, tours, and POIs)? "
                                + "The city stays visible to editors until a manager approves.",
                        ButtonType.YES, ButtonType.NO);
                confirm.setHeaderText("Request city removal");
                Optional<ButtonType> r = confirm.showAndWait();
                if (r.isPresent() && r.get() == ButtonType.YES) {
                    controller.requestCityDelete(city.getId());
                }
            });

            actions.getChildren().addAll(addMap, addTour, editCity, submitVersionButton, reqCityDel);
        }

        if (controller.isContentManager() || controller.isCompanyManager()) {
            Button setPrices = new Button("Set Prices");
            setPrices.getStyleClass().add("secondary-btn");
            setPrices.setOnAction(e -> nav.showSetPrices(controller));
            actions.getChildren().add(setPrices);
        }

        if (controller.isCustomer()) {
            purchaseBtn = new Button("Purchase this City");
            purchaseBtn.getStyleClass().add("primary-btn");
            purchaseBtn.setOnAction(e -> nav.showPurchase(controller, city));

            subscribeBtn = new Button("Subscribe for updates");
            subscribeBtn.getStyleClass().add("secondary-btn");
            subscribeBtn.setVisible(false);
            subscribeBtn.setManaged(false);
            subscribeBtn.setOnAction(e -> nav.showPurchase(controller, city));

            actions.getChildren().addAll(purchaseBtn, subscribeBtn);
        }

        VBox center = new VBox(12, actions, mapsTitle, mapsScroll, toursTitle, toursScroll);
        center.setPadding(new Insets(16));
        center.setFillWidth(true);
        if (!city.isApproved() && controller.isEmployee()) {
            center.getStyleClass().add("draft-city-workspace");
        }
        VBox.setVgrow(mapsScroll, Priority.NEVER);
        VBox.setVgrow(toursScroll, Priority.NEVER);

        ScrollPane pageScroll = new ScrollPane(center);
        pageScroll.setFitToWidth(true);
        pageScroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        pageScroll.setVbarPolicy(ScrollPane.ScrollBarPolicy.AS_NEEDED);
        pageScroll.setStyle("-fx-background-color: transparent; -fx-background: transparent;");

        content.setTop(top);
        content.setCenter(pageScroll);

        // Listeners
        controller.addListener("CITY", MessageType.GET_MAPS_BY_CITY, resp -> {
            if (resp.isSuccess()) {
                mapsLoaded = true;
                List<CityMap> list = resp.getDataAs();
                maps.setAll(list);
                renderMapCards();
                refreshHeader();
            }
        });

        controller.addListener("CITY", MessageType.GET_TOURS_BY_CITY, resp -> {
            if (resp.isSuccess()) {
                toursLoaded = true;
                List<Tour> list = resp.getDataAs();
                displayedTourCount = list.size();
                renderTourCards(list);
                refreshHeader();
            }
        });

        controller.addListener("CITY", MessageType.GET_POIS_BY_CITY, resp -> {
            if (resp.isSuccess()) {
                poisLoaded = true;
                cityPois = resp.getDataAs();
                refreshHeader();
            }
        });

        controller.addListener("CITY", MessageType.GET_CITY, resp -> {
            if (resp.isSuccess()) {
                City updated = resp.getDataAs();
                if (updated != null && updated.getId() == city.getId()) {
                    applyCitySnapshot(updated);
                }
            }
        });

        java.util.function.Consumer<ServerResponse> onCityContentMutated = resp -> {
            if (resp.isSuccess()) {
                controller.refreshCityHub(city.getId());
                status.setText("Updated — showing latest city data.");
            }
        };
        controller.addListener("CITY", MessageType.UPDATE_CITY, onCityContentMutated);
        controller.addListener("CITY", MessageType.UPDATE_MAP, onCityContentMutated);
        controller.addListener("CITY", MessageType.ADD_MAP, onCityContentMutated);
        controller.addListener("CITY", MessageType.ADD_TOUR, onCityContentMutated);
        controller.addListener("CITY", MessageType.UPDATE_TOUR, onCityContentMutated);
        controller.addListener("CITY", MessageType.DELETE_TOUR, onCityContentMutated);

        controller.addListener("CITY", MessageType.SUBMIT_VERSION, resp -> {
            versionSubmitting.set(false);
            if (submitVersionButton != null) submitVersionButton.setDisable(false);
            status.setText(resp.getMessage());
            if (resp.isSuccess()) {
                controller.refreshCityHub(city.getId());
            }
        });

        controller.addListener("CITY", MessageType.GET_PURCHASE_HISTORY, resp -> {
            if (!controller.isCustomer()) return;
            if (!resp.isSuccess() || purchaseBtn == null) {
                controller.requestTours(city.getId());
                return;
            }
            applyCustomerPurchaseState(resp.getDataAs());
            controller.requestTours(city.getId());
        });

        controller.setOnStatus("CITY", status::setText);

        controller.addListener("CITY", MessageType.SET_CITY_CUSTOMER_VISIBILITY, resp -> {
            if (resp.isSuccess()) {
                controller.requestMaps(city.getId());
            }
        });
        controller.addListener("CITY", MessageType.SET_MAP_CUSTOMER_VISIBILITY, resp -> {
            if (resp.isSuccess()) {
                controller.requestMaps(city.getId());
            }
        });
        controller.addListener("CITY", MessageType.REQUEST_MAP_DELETE, resp -> {
            status.setText(resp.getMessage());
            if (resp.isSuccess()) controller.requestMaps(city.getId());
        });

        controller.addListener("CITY", MessageType.REQUEST_CITY_DELETE, resp -> {
            status.setText(resp.getMessage());
            if (resp.isSuccess()) {
                controller.requestCities();
                controller.requestPendingCityDeletions();
            }
        });

        controller.requestMaps(city.getId());
        controller.requestPoisByCity(city.getId());
        if (controller.isCustomer()) {
            controller.requestPurchaseHistory();
        } else {
            controller.requestTours(city.getId());
        }
    }

    private void renderMapCards() {
        mapsRow.getChildren().clear();

        if (maps.isEmpty()) {
            VBox empty = new VBox(10);
            empty.setPadding(new Insets(16));
            empty.setMinWidth(320);
            empty.setStyle("-fx-background-color: #f8fafc; -fx-background-radius: 10; -fx-border-color: #e2e8f0; "
                    + "-fx-border-radius: 10;");

            if (controller.isContentEmployee() || controller.isContentManager()) {
                Label msg = new Label("No maps yet. Add a map to upload a layout image and start placing POIs.");
                msg.setWrapText(true);
                msg.setMaxWidth(400);
                msg.getStyleClass().add("status-label");
                Button add = new Button("+ Add map");
                add.getStyleClass().add("primary-btn");
                add.setOnAction(e -> nav.showAddMap(controller, city.getId(), city.getName()));
                empty.getChildren().addAll(msg, add);
            } else {
                Label msg = new Label("No maps available for this city yet.");
                msg.getStyleClass().add("status-label");
                empty.getChildren().add(msg);
            }
            mapsRow.getChildren().add(empty);
            return;
        }

        for (CityMap m : maps) {
            VBox card = new VBox(10);
            card.getStyleClass().add("map-card");
            if (!city.isApproved() && controller.isEmployee()) {
                card.getStyleClass().add("draft-muted-card");
            }
            card.setPadding(new Insets(10));
            card.setMinWidth(288);
            card.setPrefWidth(312);
            card.setMaxWidth(340);
            // Room for map thumbnail + two rows of action buttons (wide labels were clipped in one HBox)
            card.setMinHeight(248);
            card.setPrefHeight(268);

            Image thumb = null;
            if (m.getImageData() != null && m.getImageData().length > 0) {
                thumb = new Image(new ByteArrayInputStream(m.getImageData()), 280, 80, true, true);
            }
            if (thumb == null || thumb.isError()) {
                thumb = UIImages.cityHero(city, 280, 80);
            }
            ImageView hero = new ImageView();
            if (thumb != null) {
                hero.setImage(thumb);
            }
            hero.setFitWidth(280);
            hero.setFitHeight(80);
            hero.setPreserveRatio(true);
            StackPane heroWrap = new StackPane(hero);
            heroWrap.setStyle("-fx-background-color: #e2e8f0; -fx-background-radius: 8;");
            heroWrap.setPadding(new Insets(2));

            String mapTitle = (m.getDescription() == null || m.getDescription().isBlank())
                    ? ("Map #" + m.getId())
                    : m.getDescription();
            Label title = new Label(mapTitle);
            title.setStyle("-fx-font-weight: bold; -fx-font-size: 14px; -fx-text-fill: #0f172a;");
            title.setWrapText(true);
            title.setMaxWidth(260);

            Region spacer = new Region();
            VBox.setVgrow(spacer, Priority.ALWAYS);

            Button view = new Button("View Map");
            view.getStyleClass().add("primary-btn");
            view.setMinWidth(Region.USE_PREF_SIZE);
            view.setOnAction(e -> nav.showMapViewer(controller, m, city));

            VBox btnStack = new VBox(8);
            btnStack.setFillWidth(true);

            if (controller.isContentEmployee() || controller.isContentManager()) {
                Button editPois = new Button("Edit POIs");
                editPois.getStyleClass().add("secondary-btn");
                editPois.setMinWidth(Region.USE_PREF_SIZE);
                editPois.setOnAction(e -> nav.showMapEditor(controller, m));

                HBox row1 = new HBox(8, view, editPois);
                row1.setAlignment(Pos.CENTER_LEFT);

                Button editMap = new Button("Edit Map");
                editMap.getStyleClass().add("icon-btn");
                editMap.setMinWidth(Region.USE_PREF_SIZE);
                editMap.setOnAction(e -> nav.showEditMap(controller, m));

                Button reqDel = new Button("Request map removal…");
                reqDel.getStyleClass().add("icon-btn");
                reqDel.setMinWidth(Region.USE_PREF_SIZE);
                reqDel.setOnAction(e -> {
                    Alert confirm = new Alert(Alert.AlertType.CONFIRMATION,
                            "Request company approval to remove this map from the system? "
                                    + "Customers will not see it while the request is pending.",
                            ButtonType.YES, ButtonType.NO);
                    confirm.setHeaderText("Request map removal");
                    Optional<ButtonType> r = confirm.showAndWait();
                    if (r.isPresent() && r.get() == ButtonType.YES) {
                        controller.requestMapDelete(m.getId());
                    }
                });

                HBox row2 = new HBox(8, editMap, reqDel);
                row2.setAlignment(Pos.CENTER_LEFT);
                btnStack.getChildren().addAll(row1, row2);
            } else {
                HBox row1 = new HBox(8, view);
                row1.setAlignment(Pos.CENTER_LEFT);
                btnStack.getChildren().add(row1);
            }

            card.getChildren().addAll(heroWrap, title, spacer);
            if (controller.isCompanyManager()) {
                CheckBox hideMap = new CheckBox("Hide this map from customers");
                hideMap.setSelected(m.isHiddenFromCustomers());
                hideMap.setOnAction(e ->
                        controller.setMapCustomerVisibility(m.getId(), hideMap.isSelected()));
                card.getChildren().add(hideMap);
            }
            if (m.isPendingDeletionRequest()) {
                Label pend = new Label("Removal pending company approval");
                pend.setStyle("-fx-text-fill: #b91c1c; -fx-font-weight: bold; -fx-font-size: 11px;");
                card.getChildren().add(pend);
            }
            card.getChildren().add(btnStack);
            mapsRow.getChildren().add(card);
        }
    }

    private void renderTourCards(List<Tour> tours) {
        toursContainer.getChildren().clear();
        toursContainer.setPadding(new Insets(8));

        if (tours.isEmpty()) {
            VBox empty = new VBox(10);
            empty.setPadding(new Insets(20));
            empty.setMaxWidth(Double.MAX_VALUE);
            empty.setStyle("-fx-background-color: #f8fafc; -fx-background-radius: 10; -fx-border-color: #e2e8f0; "
                    + "-fx-border-radius: 10;");
            if (controller.isContentEmployee() || controller.isContentManager()) {
                Label msg = new Label(
                        "No tours yet. After you add maps and POIs, create a tour to sequence stops for visitors.");
                msg.setWrapText(true);
                msg.getStyleClass().add("status-label");
                Button add = new Button("+ Add tour");
                add.getStyleClass().add("primary-btn");
                add.setOnAction(e -> nav.showAddTour(controller, city.getId()));
                empty.getChildren().addAll(msg, add);
            } else {
                empty.getChildren().add(new Label("No tours for this city."));
            }
            toursContainer.getChildren().add(empty);
            return;
        }

        for (Tour t : tours) {
            VBox card = new VBox(10);
            card.getStyleClass().add("map-card");
            if (!city.isApproved() && controller.isEmployee()) {
                card.getStyleClass().add("draft-muted-card");
            }
            card.setPadding(new Insets(16));
            card.setMaxWidth(Double.MAX_VALUE);

            if (t.hasCoverImage()) {
                ImageView cover = new ImageView(new Image(
                        new ByteArrayInputStream(t.getCoverImageData()), 640, 200, true, true));
                cover.setFitWidth(640);
                cover.setFitHeight(200);
                cover.setPreserveRatio(true);
                StackPane coverWrap = new StackPane(cover);
                coverWrap.setMaxWidth(Double.MAX_VALUE);
                coverWrap.setStyle("-fx-background-color: #e2e8f0; -fx-background-radius: 8;");
                card.getChildren().add(coverWrap);
            }

            // Tour header
            Label title = new Label(t.getDescription());
            title.setStyle("-fx-font-size: 16px; -fx-font-weight: bold;");
            title.setWrapText(true);

            int totalDuration = t.getStops().stream()
                    .mapToInt(TourStop::getDurationMinutes).sum();
            Label summary = new Label(t.getStops().size() + " places  |  ~" + totalDuration + " min total");
            summary.setStyle("-fx-font-size: 12px; -fx-text-fill: #2563eb; -fx-font-weight: bold;");

            // Horizontal scrollable list of POI cards for this tour
            HBox stopsRow = new HBox(12);
            stopsRow.setAlignment(Pos.CENTER_LEFT);

            for (TourStop s : t.getStops()) {
                VBox stopCard = new VBox(6);
                stopCard.setPadding(new Insets(8));
                stopCard.setPrefWidth(148);
                stopCard.setMinWidth(148);
                stopCard.setMaxWidth(148);
                stopCard.setStyle("-fx-background-color: #f8fafc; -fx-background-radius: 8; "
                        + "-fx-border-color: #e2e8f0; -fx-border-radius: 8;");

                PointOfInterest matchedPoi = null;
                for (PointOfInterest p : cityPois) {
                    if (p.getId() == s.getPoiId()) {
                        matchedPoi = p;
                        break;
                    }
                }

                Label orderLabel = new Label("#" + s.getStopOrder());
                orderLabel.setStyle("-fx-font-size: 10px; -fx-text-fill: #94a3b8; -fx-font-weight: bold;");

                Label stopName = new Label(s.getPoiName());
                stopName.setStyle("-fx-font-weight: bold; -fx-font-size: 12px;");
                stopName.setWrapText(true);

                Label dur = new Label(s.getDurationMinutes() + " min");
                dur.setStyle("-fx-font-size: 10px; -fx-text-fill: #64748b;");

                if (matchedPoi != null && matchedPoi.getDescription() != null) {
                    Label desc = new Label(matchedPoi.getDescription());
                    desc.setWrapText(true);
                    desc.setMaxHeight(32);
                    desc.setStyle("-fx-font-size: 10px; -fx-text-fill: #475569;");
                    stopCard.getChildren().addAll(orderLabel, stopName, dur, desc);
                } else {
                    stopCard.getChildren().addAll(orderLabel, stopName, dur);
                }

                stopsRow.getChildren().add(stopCard);
            }

            ScrollPane stopsScroll = new ScrollPane(stopsRow);
            stopsScroll.setFitToHeight(true);
            stopsScroll.setPrefHeight(140);
            stopsScroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.AS_NEEDED);
            stopsScroll.setVbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
            stopsScroll.setStyle("-fx-background-color: transparent; -fx-background: transparent;");

            HBox btns = new HBox(8);
            if (controller.isContentEmployee() || controller.isContentManager()) {
                Button edit = new Button("Edit");
                edit.getStyleClass().add("secondary-btn");
                edit.setOnAction(e -> nav.showEditTour(controller, t));

                Button delete = new Button("Delete");
                delete.getStyleClass().add("icon-btn");
                delete.setOnAction(e -> {
                    Alert confirm = new Alert(Alert.AlertType.CONFIRMATION,
                            "Delete tour \"" + t.getDescription() + "\"?", ButtonType.YES, ButtonType.NO);
                    confirm.setHeaderText("Confirm Delete");
                    Optional<ButtonType> result = confirm.showAndWait();
                    if (result.isPresent() && result.get() == ButtonType.YES) {
                        controller.deleteTour(t.getId());
                        controller.requestTours(city.getId());
                    }
                });
                btns.getChildren().addAll(edit, delete);
            }

            card.getChildren().addAll(title, summary, stopsScroll, btns);
            toursContainer.getChildren().add(card);
        }
    }

    private void applyCustomerPurchaseState(List<Purchase> purchases) {
        if (purchaseBtn == null) return;
        Purchase activeSub = null;
        Purchase activeOneTime = null;
        if (purchases != null) {
            for (Purchase p : purchases) {
                if (p.getCityId() != city.getId() || !p.isActive()) continue;
                if ("SUBSCRIPTION".equals(p.getPurchaseType())) activeSub = p;
                else if ("ONE_TIME".equals(p.getPurchaseType())) activeOneTime = p;
            }
        }

        if (activeSub != null) {
            purchaseBtn.setDisable(true);
            purchaseBtn.setText("Subscribed");
            if (subscribeBtn != null) {
                subscribeBtn.setVisible(false);
                subscribeBtn.setManaged(false);
            }
        } else if (activeOneTime != null) {
            purchaseBtn.setDisable(true);
            purchaseBtn.setText("Purchased (One-time)");
            if (subscribeBtn != null) {
                subscribeBtn.setVisible(true);
                subscribeBtn.setManaged(true);
            }
        } else {
            purchaseBtn.setDisable(false);
            purchaseBtn.setText("Purchase this City");
            if (subscribeBtn != null) {
                subscribeBtn.setVisible(false);
                subscribeBtn.setManaged(false);
            }
        }
    }

    private void applyCitySnapshot(City updated) {
        headerName = updated.getName();
        headerDescription = updated.getDescription() != null ? updated.getDescription() : "";
        city.setVersion(updated.getVersion());
        city.setApproved(updated.isApproved());
        city.setOneTimePrice(updated.getOneTimePrice());
        city.setSubscriptionPrice(updated.getSubscriptionPrice());
        refreshHeader();
    }

    private void refreshHeader() {
        long mc = mapsLoaded ? maps.size() : city.getMapCount();
        long tc = toursLoaded ? displayedTourCount : city.getTourCount();
        long pc = poisLoaded ? cityPois.size() : city.getPoiCount();
        String state = city.isApproved() ? "" : "  |  Draft";
        infoLabel.setText(headerName + "  |  v" + city.getVersion() + state +
                "  |  Maps: " + mc +
                "  |  Tours: " + tc +
                "  |  POIs: " + pc +
                "  |  One-time: $" + String.format("%.2f", city.getOneTimePrice()) +
                "  |  Subscription: $" + String.format("%.2f", city.getSubscriptionPrice()) + "/mo");
    }

    public Parent getRoot() {
        if (controller.isCustomer() && !city.isApproved()) {
            Label msg = new Label("This city is not published. You can only open cities from the catalog or search.");
            msg.setWrapText(true);
            msg.setMaxWidth(420);
            msg.getStyleClass().add("status-label");
            Button back = new Button("Back");
            back.getStyleClass().add("primary-btn");
            back.setOnAction(e -> nav.back());
            VBox box = new VBox(16, msg, back);
            box.setPadding(new Insets(24));
            return new BaseLayout(nav, controller, "Unavailable", BaseLayout.wrapScrollable(box, false)).getRoot();
        }
        return new BaseLayout(nav, controller, city.getName(), content).getRoot();
    }
}
