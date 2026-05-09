package client;

import common.City;
import common.MessageType;
import javafx.animation.PauseTransition;
import javafx.application.Platform;
import javafx.collections.FXCollections;
import javafx.concurrent.Task;
import javafx.geometry.Insets;
import javafx.scene.Parent;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.Label;
import javafx.scene.control.ListView;
import javafx.scene.control.Separator;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.util.Duration;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.stage.FileChooser;
import javafx.stage.Window;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.util.List;
import java.util.function.Consumer;

/**
 * Staff screen to define a new city: name, optional region for map lookup, hero image (file, OSM, or tiny PNG),
 * description, and catalog prices. On submit, the server creates a draft city and may fetch a map raster for {@code hero_image}.
 */
public class CreateCityView {

    private final Navigator nav;
    private final ClientController controller;

    public CreateCityView(Navigator nav, ClientController controller) {
        this.nav = nav;
        this.controller = controller;
    }

    public Parent getRoot() {
        Label title = new Label("Create city");
        title.getStyleClass().add("title-label");

        Label subtitle = new Label(
                "Set identity, customer-facing copy, list pricing, and the first map sheet. The city is created as a draft—"
                        + "you can add more maps and tours next, then submit a version for company approval.");
        subtitle.setWrapText(true);
        subtitle.setMaxWidth(560);
        subtitle.getStyleClass().add("status-label");

        Label status = new Label();
        status.getStyleClass().add("status-label");

        Label sectionIdentity = new Label("Identity");
        sectionIdentity.setStyle("-fx-font-weight: bold; -fx-font-size: 13px; -fx-text-fill: #334155;");

        TextField nameField = new TextField();
        nameField.setPromptText("City name (used to look up map preview)");
        nameField.setMaxWidth(560);

        TextField regionField = new TextField();
        regionField.setPromptText("Country or region (optional, improves map search)");
        regionField.setMaxWidth(560);

        Label mapHint = new Label(
                "Hero image is stored like SQL seeds: PNG/JPEG bytes in cities.hero_image. "
                        + "Use a suggestion (internet), Choose file, or tiny PNG (offline). If download fails, we still "
                        + "save a minimal PNG so the city has real image data.");
        mapHint.setWrapText(true);
        mapHint.setMaxWidth(560);
        mapHint.getStyleClass().add("status-label");

        final PlaceSearchSuggest.Pick[] chosenHeroPick = { null };
        final byte[][] heroFileBytes = { null };
        Label heroFileLabel = new Label("No hero file — optional; uses map fetch or catalog placeholder.");
        heroFileLabel.setWrapText(true);
        heroFileLabel.setMaxWidth(560);
        heroFileLabel.setStyle("-fx-font-size: 11px; -fx-text-fill: #64748b;");

        Button chooseHeroBtn = new Button("Choose hero image file…");
        chooseHeroBtn.getStyleClass().add("secondary-btn");
        Button tinyHeroBtn = new Button("Use tiny hero PNG (seed style)");
        tinyHeroBtn.getStyleClass().add("secondary-btn");
        tinyHeroBtn.setOnAction(e -> {
            heroFileBytes[0] = UIImages.tinyHeroPngBytes();
            chosenHeroPick[0] = null;
            heroFileLabel.setText("Using minimal hero PNG (placeholder BLOB pattern).");
            status.setText("Hero image bytes set — Create will not need map download.");
        });

        chooseHeroBtn.setOnAction(e -> {
            FileChooser fc = new FileChooser();
            fc.setTitle("Hero image for new city");
            fc.getExtensionFilters().addAll(
                    new FileChooser.ExtensionFilter("Images", "*.png", "*.jpg", "*.jpeg", "*.gif", "*.webp"),
                    new FileChooser.ExtensionFilter("All files", "*.*"));
            Window owner = fileChooserOwner(nav, chooseHeroBtn);
            File file = fc.showOpenDialog(owner);
            if (file == null) {
                return;
            }
            try {
                byte[] data = Files.readAllBytes(file.toPath());
                heroFileBytes[0] = data;
                chosenHeroPick[0] = null;
                heroFileLabel.setText("Hero from file: " + file.getName() + " (" + (data.length / 1024) + " KB)");
                status.setText("Hero image will be uploaded from file (no map download).");
            } catch (IOException ex) {
                status.setText("Could not read hero file: " + ex.getMessage());
            }
        });

        Button clearHeroFileBtn = new Button("Clear hero file");
        clearHeroFileBtn.getStyleClass().add("secondary-btn");
        clearHeroFileBtn.setOnAction(e -> {
            heroFileBytes[0] = null;
            chosenHeroPick[0] = null;
            heroFileLabel.setText("No hero file — optional; uses map fetch or tiny PNG fallback.");
            status.setText("");
        });

        ListView<PlaceSearchSuggest.Pick> mapSuggestList = new ListView<>();
        mapSuggestList.setPlaceholder(new Label("Type at least 2 letters in name (or name + region) for suggestions."));
        mapSuggestList.setPrefHeight(120);
        mapSuggestList.setMaxWidth(560);

        Runnable runMapSuggest = () -> {
            String q = combinedPlaceQuery(nameField, regionField);
            if (q.length() < 2) {
                Platform.runLater(() -> mapSuggestList.getItems().clear());
                chosenHeroPick[0] = null;
                return;
            }
            chosenHeroPick[0] = null;
            String qq = q;
            Task<List<PlaceSearchSuggest.Pick>> t = new Task<>() {
                @Override
                protected List<PlaceSearchSuggest.Pick> call() {
                    return PlaceSearchSuggest.search(qq, 12);
                }
            };
            t.setOnSucceeded(ev -> Platform.runLater(() ->
                    mapSuggestList.setItems(FXCollections.observableArrayList(t.getValue()))));
            t.setOnFailed(ev -> Platform.runLater(() -> mapSuggestList.getItems().clear()));
            new Thread(t, "create-city-suggest").start();
        };

        PauseTransition mapSuggestDebounce = new PauseTransition(Duration.millis(380));
        mapSuggestDebounce.setOnFinished(ev -> runMapSuggest.run());
        Runnable restartSuggestDebounce = () -> {
            mapSuggestDebounce.stop();
            mapSuggestDebounce.playFromStart();
        };
        nameField.textProperty().addListener((obs, o, n) -> restartSuggestDebounce.run());
        regionField.textProperty().addListener((obs, o, n) -> restartSuggestDebounce.run());

        mapSuggestList.setOnMouseClicked(ev -> {
            PlaceSearchSuggest.Pick p = mapSuggestList.getSelectionModel().getSelectedItem();
            if (p == null) {
                return;
            }
            chosenHeroPick[0] = p;
            heroFileBytes[0] = null;
            heroFileLabel.setText("Hero from map pick — download runs when you create (unless you choose a file).");
            status.setText("Hero map will use: " + p.label());
        });

        TextArea descField = new TextArea();
        descField.setPromptText("Short description for the catalog and city page (what visitors get, highlights)…");
        descField.setMaxWidth(560);
        descField.setPrefRowCount(5);
        descField.setWrapText(true);

        Label sectionFirstMap = new Label("First map sheet (saved with the city)");
        sectionFirstMap.setStyle("-fx-font-weight: bold; -fx-font-size: 13px; -fx-text-fill: #334155;");

        TextField firstMapDescField = new TextField();
        firstMapDescField.setPromptText("e.g. Downtown walking map (required — same transaction as new city)");
        firstMapDescField.setMaxWidth(560);

        CheckBox separateFirstMapImage = new CheckBox("Use a different image file for the first map (otherwise uses hero / OSM image)");
        separateFirstMapImage.setWrapText(true);
        separateFirstMapImage.setMaxWidth(560);

        final byte[][] firstMapFileOnly = {null};
        Label firstMapFileLabel = new Label("First map uses the same raster as the hero when unchecked.");
        firstMapFileLabel.setWrapText(true);
        firstMapFileLabel.setMaxWidth(560);
        firstMapFileLabel.setStyle("-fx-font-size: 11px; -fx-text-fill: #64748b;");

        Button chooseFirstMapBtn = new Button("Choose first map image…");
        chooseFirstMapBtn.getStyleClass().add("secondary-btn");
        chooseFirstMapBtn.setDisable(true);
        separateFirstMapImage.selectedProperty().addListener((obs, o, n) -> {
            chooseFirstMapBtn.setDisable(!Boolean.TRUE.equals(n));
            if (!Boolean.TRUE.equals(n)) {
                firstMapFileOnly[0] = null;
                firstMapFileLabel.setText("First map uses the same raster as the hero when unchecked.");
            }
        });
        chooseFirstMapBtn.setOnAction(e -> {
            FileChooser fc = new FileChooser();
            fc.setTitle("First map image");
            fc.getExtensionFilters().addAll(
                    new FileChooser.ExtensionFilter("Images", "*.png", "*.jpg", "*.jpeg", "*.gif", "*.webp"),
                    new FileChooser.ExtensionFilter("All files", "*.*"));
            Window owner = fileChooserOwner(nav, chooseFirstMapBtn);
            File file = fc.showOpenDialog(owner);
            if (file == null) {
                return;
            }
            try {
                byte[] data = Files.readAllBytes(file.toPath());
                firstMapFileOnly[0] = data;
                firstMapFileLabel.setText("First map file: " + file.getName() + " (" + (data.length / 1024) + " KB)");
            } catch (IOException ex) {
                status.setText("Could not read map file: " + ex.getMessage());
            }
        });

        Label sectionPricing = new Label("List pricing");
        sectionPricing.setStyle("-fx-font-weight: bold; -fx-font-size: 13px; -fx-text-fill: #334155;");

        Label pricingHint = new Label(
                "Shown to customers for this city in GCM. You can request price changes for company approval later from "
                        + "city tools if your role allows.");
        pricingHint.setWrapText(true);
        pricingHint.setMaxWidth(560);
        pricingHint.getStyleClass().add("status-label");

        TextField oneTimeField = new TextField();
        oneTimeField.setPromptText("0.00");
        oneTimeField.setMaxWidth(200);

        TextField subField = new TextField();
        subField.setPromptText("0.00");
        subField.setMaxWidth(200);

        GridPane priceGrid = new GridPane();
        priceGrid.setHgap(12);
        priceGrid.setVgap(8);
        priceGrid.add(new Label("One-time purchase ($)"), 0, 0);
        priceGrid.add(oneTimeField, 1, 0);
        priceGrid.add(new Label("Subscription ($ / month)"), 0, 1);
        priceGrid.add(subField, 1, 1);

        Label workflow = new Label("Next: open the city hub to add more maps (and POIs), build tours, edit details, and "
                + "use “Submit version for approval” when ready.");
        workflow.setWrapText(true);
        workflow.setMaxWidth(560);
        workflow.setStyle("-fx-font-size: 12px; -fx-text-fill: #475569;");

        Button cancelBtn = new Button("Cancel");
        cancelBtn.getStyleClass().add("secondary-btn");
        cancelBtn.setOnAction(e -> nav.back());

        Button createBtn = new Button("Create draft city & save to server");
        createBtn.getStyleClass().add("primary-btn");

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);

        HBox actions = new HBox(12, cancelBtn, spacer, createBtn);
        actions.setPadding(new Insets(8, 0, 0, 0));

        createBtn.setOnAction(e -> {
            String name = nameField.getText().trim();
            if (name.isBlank()) {
                status.setText("City name is required.");
                return;
            }
            double otp;
            double sub;
            try {
                otp = parseMoney(oneTimeField.getText());
                sub = parseMoney(subField.getText());
            } catch (NumberFormatException ex) {
                status.setText("Enter valid numbers for prices (e.g. 9.99 or 0).");
                return;
            }
            if (otp < 0 || sub < 0) {
                status.setText("Prices cannot be negative.");
                return;
            }
            String fMapDesc = firstMapDescField.getText() != null ? firstMapDescField.getText().trim() : "";
            if (fMapDesc.isBlank()) {
                status.setText("First map description is required (lecturer flow: city + first map together).");
                return;
            }
            if (separateFirstMapImage.isSelected()
                    && (firstMapFileOnly[0] == null || firstMapFileOnly[0].length == 0)) {
                status.setText("Choose a first map image file, or uncheck “different image”.");
                return;
            }
            createBtn.setDisable(true);
            final String desc = descField.getText().trim();
            final String placeQuery = regionField.getText().isBlank()
                    ? name
                    : name + ", " + regionField.getText().trim();
            final PlaceSearchSuggest.Pick mapPick = chosenHeroPick[0];
            final byte[] fromFile = heroFileBytes[0];
            final boolean sepMap = separateFirstMapImage.isSelected();
            final byte[] mapOnlyBytes = firstMapFileOnly[0];
            final String mapDescFinal = fMapDesc;

            Consumer<byte[]> finish = (heroRaster) -> {
                byte[] h = heroRaster;
                if (h == null || h.length == 0) {
                    h = UIImages.tinyHeroPngBytes();
                }
                byte[] mapImg = sepMap && mapOnlyBytes != null && mapOnlyBytes.length > 0 ? mapOnlyBytes : h;
                Double mLat = mapPick != null ? mapPick.lat() : null;
                Double mLon = mapPick != null ? mapPick.lon() : null;
                Integer mZoom = mapPick != null ? 11 : null;
                status.setText("Saving city and first map to server…");
                controller.createCity(name, desc, otp, sub, h, mapDescFinal, mapImg, mLat, mLon, mZoom);
            };

            if (fromFile != null && fromFile.length > 0) {
                status.setText("Creating city with uploaded hero image…");
                finish.accept(fromFile);
                return;
            }

            status.setText("Fetching map preview from OpenStreetMap…");

            Task<byte[]> fetchTask = new Task<>() {
                @Override
                protected byte[] call() {
                    if (mapPick != null) {
                        CityImageFetcher.MapFromPlace m = CityImageFetcher.fetchMapAtLatLon(
                                mapPick.lat(), mapPick.lon(), 11, 640, 320);
                        return m != null ? m.png() : null;
                    }
                    return CityImageFetcher.fetchHeroMapPng(placeQuery);
                }
            };

            fetchTask.setOnSucceeded(ev -> {
                byte[] hero = fetchTask.getValue();
                if (hero == null || hero.length == 0) {
                    status.setText("Could not download map — saving with tiny PNG hero (placeholder BLOB). "
                            + "You can replace the image later.");
                } else {
                    status.setText("Creating city…");
                }
                finish.accept(hero);
            });

            fetchTask.setOnFailed(ev -> Platform.runLater(() -> {
                status.setText("Map lookup failed — creating with tiny PNG hero (seed-style placeholder).");
                finish.accept(UIImages.tinyHeroPngBytes());
            }));

            new Thread(fetchTask, "city-hero-fetch").start();
        });

        controller.addListener("CREATE_CITY", MessageType.CREATE_CITY, resp -> {
            createBtn.setDisable(false);
            status.setText(resp.getMessage());
            if (resp.isSuccess()) {
                City created = resp.getDataAs();
                if (created != null) {
                    nav.goToCity(controller, created);
                } else {
                    nameField.clear();
                    descField.clear();
                    regionField.clear();
                    oneTimeField.clear();
                    subField.clear();
                }
            }
        });
        controller.setOnStatus("CREATE_CITY", status::setText);

        VBox form = new VBox(14,
                title,
                subtitle,
                new Separator(),
                sectionIdentity,
                new Label("Name"), nameField,
                new Label("Region (optional)"), regionField,
                mapHint,
                new Label("Map suggestions — click to use that location for the hero image"), mapSuggestList,
                new Label("Or upload / placeholder hero (works offline)"),
                new HBox(10, chooseHeroBtn, clearHeroFileBtn, tinyHeroBtn),
                heroFileLabel,
                new Label("Description"), descField,
                new Separator(),
                sectionFirstMap,
                new Label("First map description"), firstMapDescField,
                separateFirstMapImage,
                new HBox(10, chooseFirstMapBtn),
                firstMapFileLabel,
                new Separator(),
                sectionPricing,
                pricingHint,
                priceGrid,
                workflow,
                actions,
                status);
        form.setPadding(new Insets(24));
        form.setMaxWidth(620);

        return new BaseLayout(nav, controller, "New City", BaseLayout.wrapScrollable(form, false)).getRoot();
    }

    private static double parseMoney(String raw) {
        if (raw == null || raw.isBlank()) return 0.0;
        return Double.parseDouble(raw.trim().replace(",", "."));
    }

    private static Window fileChooserOwner(Navigator nav, javafx.scene.control.Control anchor) {
        if (nav != null && nav.getStage() != null) {
            return nav.getStage();
        }
        return anchor != null && anchor.getScene() != null ? anchor.getScene().getWindow() : null;
    }

    /** Query string for Photon from identity fields (name required for non-empty result). */
    private static String combinedPlaceQuery(TextField nameField, TextField regionField) {
        String name = nameField.getText() != null ? nameField.getText().trim() : "";
        String reg = regionField.getText() != null ? regionField.getText().trim() : "";
        if (name.isBlank()) {
            return "";
        }
        return reg.isBlank() ? name : name + ", " + reg;
    }
}
