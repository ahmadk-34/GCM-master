package client;

import common.City;
import common.CityMap;
import common.MessageType;
import common.PointOfInterest;
import common.Purchase;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Parent;
import javafx.scene.control.*;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.*;
import javafx.stage.FileChooser;

import java.awt.Desktop;
import java.io.ByteArrayInputStream;
import java.io.File;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

/**
 * Customer or staff: full map image, POI list, external OSM link, and download actions (visit list / archive) when entitled.
 */
public class MapViewerView {

    private final Navigator nav;
    private final ClientController controller;
    private final CityMap map;
    private final City cityContext;
    private final List<PointOfInterest> currentPois = new ArrayList<>();
    /** Track purchases for this city; server uses one-time per map first when both exist */
    private Purchase purchaseForCity;
    private Purchase purchaseSub;
    private Purchase purchaseOt;
    private boolean visitListRequested;

    public MapViewerView(Navigator nav, ClientController controller, CityMap map, City cityContext) {
        this.nav = nav;
        this.controller = controller;
        this.map = map;
        this.cityContext = cityContext;
    }

    public Parent getRoot() {
        Label title = new Label("Map: " + map.getDescription());
        title.getStyleClass().add("title-label");

        Label status = new Label("Loading map...");
        status.getStyleClass().add("status-label");

        // ── Map image (left side) ──
        ImageView mapImage = new ImageView();
        mapImage.setPreserveRatio(true);
        mapImage.setFitWidth(620);
        mapImage.setStyle("-fx-effect: dropshadow(three-pass-box, rgba(0,0,0,0.08), 6, 0, 0, 3);");

        StackPane mapContainer = new StackPane(mapImage);
        mapContainer.setStyle("-fx-background-color: #f1f5f9; -fx-background-radius: 10;");
        mapContainer.setPadding(new Insets(8));
        mapContainer.setAlignment(Pos.TOP_CENTER);

        ScrollPane mapScroll = new ScrollPane(mapContainer);
        mapScroll.setFitToWidth(true);
        mapScroll.setStyle("-fx-background-color: transparent; -fx-background: transparent;");

        Hyperlink osmLink = new Hyperlink("Open this area in OpenStreetMap (live map)");
        osmLink.setVisible(false);
        osmLink.setManaged(false);
        osmLink.setStyle("-fx-font-size: 11px;");
        Label mapNote = new Label(
                "Preview: stylized graphic or raster tiles from OpenStreetMap (academic use only).");
        mapNote.setWrapText(true);
        mapNote.setStyle("-fx-font-size: 10px; -fx-text-fill: #64748b;");
        mapNote.setVisible(false);
        mapNote.setManaged(false);

        // ── POI list (right side) ──
        Label poiTitle = new Label("Points of Interest");
        poiTitle.getStyleClass().add("title-label");

        VBox poiListContainer = new VBox(10);
        poiListContainer.setPadding(new Insets(4));

        ScrollPane poiScroll = new ScrollPane(poiListContainer);
        poiScroll.setFitToWidth(true);
        poiScroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        poiScroll.setStyle("-fx-background-color: transparent; -fx-background: transparent;");
        VBox.setVgrow(poiScroll, Priority.ALWAYS);

        // ── Download button ──
        Button downloadBtn = new Button("Download Visit List (.txt)");
        downloadBtn.getStyleClass().add("primary-btn");
        downloadBtn.setMaxWidth(Double.MAX_VALUE);
        downloadBtn.setOnAction(e -> {
            if (currentPois.isEmpty()) {
                Toast.show(downloadBtn.getScene().getWindow(),
                        "No places found yet for this map.", false);
                status.setText("No POIs available to export");
                return;
            }
            if (!controller.isCustomer()) {
                saveVisitListToFile(downloadBtn, status);
                return;
            }
            visitListRequested = true;
            controller.downloadVisitList(map.getId());
        });

        Label downloadHint = new Label("Exports a text itinerary/list of places");
        downloadHint.setStyle("-fx-font-size: 10px; -fx-text-fill: #94a3b8;");

        // ── Map archive download (server DOWNLOAD_MAP — one-time = single use; subscription = unlimited) ──
        Button archiveDownloadBtn = new Button("Download map archive");
        archiveDownloadBtn.getStyleClass().add("primary-btn");
        archiveDownloadBtn.setMaxWidth(Double.MAX_VALUE);
        Label archiveHint = new Label();
        archiveHint.setWrapText(true);
        archiveHint.setStyle("-fx-font-size: 10px; -fx-text-fill: #64748b;");

        Runnable refreshArchiveUi = () -> {
            if (!controller.isCustomer()) {
                archiveDownloadBtn.setDisable(false);
                archiveDownloadBtn.setText("Download map archive");
                archiveHint.setText("Staff: unlimited archive downloads.");
                return;
            }
            if (purchaseSub == null && purchaseOt == null) {
                archiveDownloadBtn.setDisable(true);
                archiveDownloadBtn.setText("Download map archive");
                archiveHint.setText("Purchase required to download the archive.");
                return;
            }
            boolean hasSub = purchaseSub != null;
            boolean hasOt = purchaseOt != null;
            if (hasSub && !hasOt) {
                archiveDownloadBtn.setDisable(false);
                archiveDownloadBtn.setText("Download map archive");
                archiveHint.setText(
                        "Subscription: unlimited archive and visit-list downloads for the term (maps and tours on the city page).");
                return;
            }
            if (hasOt && !hasSub) {
                archiveDownloadBtn.setDisable(false);
                archiveDownloadBtn.setText("Download map archive");
                archiveHint.setText("One-time: one archive download per map (this city’s version at purchase). "
                        + "Includes tours on the city page.");
                return;
            }
            archiveDownloadBtn.setDisable(false);
            archiveDownloadBtn.setText("Download map archive");
            archiveHint.setText(
                    "You have one-time and subscription: the server uses your one-time slot for each map first, "
                            + "then unlimited subscription downloads for the rest of the term.");
        };

        archiveDownloadBtn.setOnAction(e -> {
            if (controller.isCustomer() && purchaseOt != null && purchaseSub == null) {
                Alert confirm = new Alert(Alert.AlertType.CONFIRMATION);
                confirm.setTitle("Use your one-time download?");
                confirm.setHeaderText(null);
                confirm.setContentText(
                        "This will use your one-time archive download for this map (one per map). "
                                + "Other maps in the city can each be downloaded once.");
                confirm.getButtonTypes().setAll(ButtonType.OK, ButtonType.CANCEL);
                if (confirm.showAndWait().orElse(ButtonType.CANCEL) != ButtonType.OK) {
                    return;
                }
            }
            controller.downloadMap(map.getId());
        });

        // ── Listeners ──
        controller.addListener("MAP_VIEWER", MessageType.VIEW_MAP, resp -> {
            if (resp.isSuccess()) {
                CityMap fullMap = resp.getDataAs();
                osmLink.setVisible(false);
                osmLink.setManaged(false);
                mapNote.setVisible(false);
                mapNote.setManaged(false);
                if (fullMap != null && fullMap.hasGeo()) {
                    osmLink.setVisible(true);
                    osmLink.setManaged(true);
                    mapNote.setVisible(true);
                    mapNote.setManaged(true);
                    String url = fullMap.openStreetMapUrl();
                    osmLink.setOnAction(e -> {
                        try {
                            if (Desktop.isDesktopSupported()
                                    && Desktop.getDesktop().isSupported(Desktop.Action.BROWSE)) {
                                Desktop.getDesktop().browse(URI.create(url));
                                status.setText("Opened map in browser");
                            }
                        } catch (Exception ex) {
                            Toast.show(mapScroll.getScene().getWindow(),
                                    "Could not open browser: " + ex.getMessage(), false);
                        }
                    });
                }
                if (fullMap != null && fullMap.getImageData() != null && fullMap.getImageData().length > 0) {
                    Image img = new Image(new ByteArrayInputStream(fullMap.getImageData()));
                    mapImage.setImage(img);
                    status.setText("Map loaded (" + (fullMap.getImageData().length / 1024) + " KB)");
                } else {
                    Image fallback = UIImages.forCityId(map.getCityId(), 620, 360);
                    if (fallback != null) {
                        mapImage.setImage(fallback);
                    }
                    String msg = controller.isCustomer()
                            ? "Map preview is not available for this map yet."
                            : "No map image uploaded yet.\nYou can upload one from Edit Map.";
                    Label noImageLabel = new Label(msg);
                    noImageLabel.setStyle("-fx-font-size: 14px; -fx-text-fill: #94a3b8; -fx-text-alignment: center;");
                    noImageLabel.setAlignment(Pos.CENTER);
                    mapContainer.getChildren().add(noImageLabel);
                    status.setText("No map preview image for this map");
                }
            }
        });

        controller.addListener("MAP_VIEWER", MessageType.GET_POIS_BY_MAP, resp -> {
            if (resp.isSuccess()) {
                List<PointOfInterest> pois = resp.getDataAs();
                currentPois.clear();
                currentPois.addAll(pois);
                renderPoiCards(poiListContainer, pois);
                poiTitle.setText("Points of Interest (" + pois.size() + ")");
            }
        });

        controller.addListener("MAP_VIEWER", MessageType.GET_PURCHASE_HISTORY, resp -> {
            if (!controller.isCustomer()) return;
            if (resp.isSuccess()) {
                List<Purchase> list = resp.getDataAs();
                purchaseSub = null;
                purchaseOt = null;
                for (Purchase p : list) {
                    if (p.getCityId() != map.getCityId() || !p.isActive()) continue;
                    if ("SUBSCRIPTION".equals(p.getPurchaseType())) purchaseSub = p;
                    if ("ONE_TIME".equals(p.getPurchaseType())) purchaseOt = p;
                }
                purchaseForCity = purchaseSub != null ? purchaseSub : purchaseOt;
                refreshArchiveUi.run();
            }
        });

        controller.addListener("MAP_VIEWER", MessageType.DOWNLOAD_MAP, resp -> {
            if (!resp.isSuccess()) {
                Toast.show(archiveDownloadBtn.getScene().getWindow(), resp.getMessage(), false);
                status.setText(resp.getMessage());
                return;
            }
            CityMap full = resp.getDataAs();
            if (full == null || full.getImageData() == null || full.getImageData().length == 0) {
                Toast.show(archiveDownloadBtn.getScene().getWindow(),
                        "No image bytes available for this map.", false);
                return;
            }
            boolean wasOneTimePending = controller.isCustomer() && purchaseOt != null && purchaseSub == null;
            FileChooser fc = new FileChooser();
            fc.setTitle("Save map archive");
            String base = map.getDescription() != null && !map.getDescription().isBlank()
                    ? map.getDescription().replaceAll("[^a-zA-Z0-9]", "_")
                    : "map_" + map.getId();
            fc.setInitialFileName(base + "_archive.png");
            File downloadsDir = new File(System.getProperty("user.home"), "Downloads");
            if (downloadsDir.exists() && downloadsDir.isDirectory()) {
                fc.setInitialDirectory(downloadsDir);
            }
            fc.getExtensionFilters().addAll(
                    new FileChooser.ExtensionFilter("PNG Image", "*.png"),
                    new FileChooser.ExtensionFilter("All Files", "*.*"));
            File file = fc.showSaveDialog(archiveDownloadBtn.getScene().getWindow());
            if (file != null) {
                try {
                    Files.write(file.toPath(), full.getImageData());
                    Toast.show(archiveDownloadBtn.getScene().getWindow(),
                            "Map archive saved.", true);
                    status.setText("Saved: " + file.getAbsolutePath());
                    controller.requestPurchaseHistory();
                    if (wasOneTimePending) {
                        Alert info = new Alert(Alert.AlertType.INFORMATION);
                        info.setTitle("One-time download used");
                        info.setHeaderText(null);
                        info.setContentText(
                                "You have used your one-time archive download for this map.\n\n"
                                        + "You can still download each other map in this city once (one archive + one visit-list each).\n\n"
                                        + "A subscription adds unlimited downloads and includes newly published city versions for the term.");
                        ButtonType goSub = new ButtonType("View subscription options", ButtonBar.ButtonData.OK_DONE);
                        ButtonType close = new ButtonType("Close", ButtonBar.ButtonData.CANCEL_CLOSE);
                        info.getButtonTypes().setAll(goSub, close);
                        info.showAndWait().ifPresent(bt -> {
                            if (bt == goSub && cityContext != null) {
                                nav.showPurchase(controller, cityContext);
                            }
                        });
                    }
                } catch (Exception ex) {
                    Toast.show(archiveDownloadBtn.getScene().getWindow(),
                            "Could not save file: " + ex.getMessage(), false);
                }
            } else {
                controller.requestPurchaseHistory();
            }
        });

        controller.addListener("MAP_VIEWER", MessageType.DOWNLOAD_VISIT_LIST, resp -> {
            if (!visitListRequested) return;
            visitListRequested = false;
            if (!resp.isSuccess()) {
                Toast.show(downloadBtn.getScene().getWindow(), resp.getMessage(), false);
                status.setText(resp.getMessage());
                return;
            }
            saveVisitListToFile(downloadBtn, status);
        });

        controller.setOnStatus("MAP_VIEWER", status::setText);

        controller.viewMap(map.getId());
        controller.requestPoisByMap(map.getId());
        if (controller.isCustomer()) {
            controller.requestPurchaseHistory();
        } else {
            refreshArchiveUi.run();
        }

        // ── Layout ──
        Label archiveSection = new Label("Map archive");
        archiveSection.setStyle("-fx-font-weight: bold; -fx-font-size: 12px;");
        VBox rightPanel = new VBox(10, poiTitle, poiScroll, new Separator(),
                archiveSection, archiveDownloadBtn, archiveHint, new Separator(),
                downloadBtn, downloadHint);
        rightPanel.setPadding(new Insets(12));
        rightPanel.setPrefWidth(380);
        rightPanel.setMinWidth(350);

        VBox mapColumn = new VBox(6, mapScroll, osmLink, mapNote);

        BorderPane main = new BorderPane();
        main.setTop(new VBox(8, title, status));
        main.setCenter(mapColumn);
        main.setRight(rightPanel);
        main.setPadding(new Insets(12));

        return new BaseLayout(nav, controller, "Map Viewer", BaseLayout.wrapScrollable(main, true)).getRoot();
    }

    private String buildVisitListText() {
        StringBuilder sb = new StringBuilder();
        sb.append("GCM Visit List").append(System.lineSeparator());
        sb.append("Map: ").append(map.getDescription()).append(System.lineSeparator());
        sb.append("Generated: ")
                .append(LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")))
                .append(System.lineSeparator()).append(System.lineSeparator());

        for (int i = 0; i < currentPois.size(); i++) {
            PointOfInterest poi = currentPois.get(i);
            sb.append(i + 1).append(". ").append(poi.getName()).append(System.lineSeparator());
            sb.append("   Category: ").append(poi.getCategoryName()).append(System.lineSeparator());
            if (poi.getDescription() != null && !poi.getDescription().isBlank()) {
                sb.append("   Description: ").append(poi.getDescription()).append(System.lineSeparator());
            }
            if (poi.getAccessibility() != null && !poi.getAccessibility().isBlank()) {
                sb.append("   Accessibility: ").append(poi.getAccessibility()).append(System.lineSeparator());
            }
            sb.append("   Coordinates: (")
                    .append(String.format("%.0f", poi.getX()))
                    .append(", ")
                    .append(String.format("%.0f", poi.getY()))
                    .append(")")
                    .append(System.lineSeparator()).append(System.lineSeparator());
        }
        return sb.toString();
    }

    private void saveVisitListToFile(Button triggerBtn, Label status) {
        FileChooser fc = new FileChooser();
        fc.setTitle("Save Visit List");
        fc.setInitialFileName(map.getDescription().replaceAll("[^a-zA-Z0-9]", "_") + "_visit_list.txt");
        File downloadsDir = new File(System.getProperty("user.home"), "Downloads");
        if (downloadsDir.exists() && downloadsDir.isDirectory()) {
            fc.setInitialDirectory(downloadsDir);
        }
        fc.getExtensionFilters().addAll(
                new FileChooser.ExtensionFilter("Text Files", "*.txt"),
                new FileChooser.ExtensionFilter("All Files", "*.*"));
        File file = fc.showSaveDialog(triggerBtn.getScene().getWindow());
        if (file == null) return;
        try {
            String text = buildVisitListText();
            Files.writeString(file.toPath(), text, StandardCharsets.UTF_8);
            Toast.show(triggerBtn.getScene().getWindow(),
                    "Visit list saved to " + file.getAbsolutePath(), true);
            status.setText("Saved: " + file.getAbsolutePath());
            if (controller.isCustomer()) controller.requestPurchaseHistory();
        } catch (Exception ex) {
            Toast.show(triggerBtn.getScene().getWindow(),
                    "Failed to save: " + ex.getMessage(), false);
            status.setText("Failed to save list");
        }
    }

    private void renderPoiCards(VBox container, List<PointOfInterest> pois) {
        container.getChildren().clear();
        for (PointOfInterest poi : pois) {
            VBox card = new VBox(8);
            card.setPadding(new Insets(10));
            card.setStyle("-fx-background-color: white; -fx-background-radius: 10; "
                    + "-fx-border-color: #e2e8f0; -fx-border-radius: 10; "
                    + "-fx-effect: dropshadow(three-pass-box, rgba(0,0,0,0.04), 3, 0, 0, 1);");
            card.setAlignment(Pos.TOP_LEFT);

            Label nameLabel = new Label(poi.getName());
            nameLabel.setStyle("-fx-font-weight: bold; -fx-font-size: 13px;");
            nameLabel.setWrapText(true);

            Label catLabel = new Label(poi.getCategoryName());
            catLabel.setStyle("-fx-font-size: 10px; -fx-font-weight: bold; -fx-text-fill: white; "
                    + "-fx-background-color: #6366f1; -fx-background-radius: 4; -fx-padding: 1 6;");

            Label descLabel = new Label(poi.getDescription() != null ? poi.getDescription() : "");
            descLabel.setWrapText(true);
            descLabel.setMaxHeight(40);
            descLabel.setStyle("-fx-font-size: 11px; -fx-text-fill: #475569;");

            VBox infoBox = new VBox(4, nameLabel, catLabel, descLabel);

            if (poi.getAccessibility() != null && !poi.getAccessibility().isBlank()) {
                Label accLabel = new Label("Accessibility: " + poi.getAccessibility());
                accLabel.setWrapText(true);
                accLabel.setStyle("-fx-font-size: 10px; -fx-text-fill: #16a34a;");
                infoBox.getChildren().add(accLabel);
            }

            Label coordLabel = new Label(String.format("Location: (%.0f, %.0f)", poi.getX(), poi.getY()));
            coordLabel.setStyle("-fx-font-size: 9px; -fx-text-fill: #94a3b8;");
            infoBox.getChildren().add(coordLabel);

            card.getChildren().add(infoBox);
            container.getChildren().add(card);
        }
    }
}
