package client;

import common.MessageType;
import javafx.animation.PauseTransition;
import javafx.collections.FXCollections;
import javafx.concurrent.Task;
import javafx.geometry.Insets;
import javafx.util.Duration;
import javafx.scene.Parent;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Control;
import javafx.scene.control.Label;
import javafx.scene.control.ListView;
import javafx.scene.control.Separator;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.control.Tooltip;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.util.StringConverter;
import javafx.scene.input.DragEvent;
import javafx.scene.input.TransferMode;
import javafx.application.Platform;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import javafx.stage.FileChooser;
import javafx.stage.Window;

import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.List;

/**
 * Staff add map: description + image from file or from OpenStreetMap (Nominatim + static map PNG),
 * same pipeline as {@link CreateCityView} hero images. Geo is stored on the map for the viewer OSM link.
 */
public class AddMapView {

    private final Navigator nav;
    private final ClientController controller;
    private final int cityId;
    private final String cityNameHint;

    private byte[] selectedImage = null;
    private Double osmLat = null;
    private Double osmLon = null;
    private Integer osmZoom = null;

    public AddMapView(Navigator nav, ClientController controller, int cityId) {
        this(nav, controller, cityId, null);
    }

    public AddMapView(Navigator nav, ClientController controller, int cityId, String cityNameHint) {
        this.nav = nav;
        this.controller = controller;
        this.cityId = cityId;
        this.cityNameHint = cityNameHint;
    }

    public Parent getRoot() {
        Label title = new Label("Add Map to City");
        title.getStyleClass().add("title-label");

        Label help = new Label(
                "Maps are stored on the server as PNG/JPEG bytes (message ADD_MAP).\n\n"
                        + "Type a place name — suggestions appear from Photon (OpenStreetMap data). "
                        + "Click a row to load the map preview, or use “Get map from OpenStreetMap” with your text. "
                        + "Coordinates are saved so customers can open the same area in OpenStreetMap. "
                        + "Academic / light use only; use your own tile host in production.\n\n"
                        + "Or use a bundled sample map (PNG files shipped in the app under resources/images), "
                        + "pick a file — the dialog starts in your project’s resources/images when you run from the repo — "
                        + "or drag-and-drop. Uploading a file clears the OSM anchor unless you fetch again.");
        help.setWrapText(true);
        help.setMaxWidth(560);
        help.setStyle("-fx-font-size: 12px; -fx-text-fill: #475569;");

        Label status = new Label();
        status.getStyleClass().add("status-label");

        Label sectionOsm = new Label("Get raster from OpenStreetMap (recommended)");
        sectionOsm.setStyle("-fx-font-weight: bold; -fx-font-size: 13px; -fx-text-fill: #334155;");

        TextField osmPlaceField = new TextField();
        osmPlaceField.setPromptText("Start typing — pick a suggestion, or enter full “City, Country” and click Get map");
        osmPlaceField.setMaxWidth(520);
        if (cityNameHint != null && !cityNameHint.isBlank()) {
            osmPlaceField.setText(cityNameHint);
        }

        ListView<PlaceSearchSuggest.Pick> suggestList = new ListView<>();
        suggestList.setPlaceholder(new Label("Type at least 2 characters to see place suggestions."));
        suggestList.setPrefHeight(140);
        suggestList.setMaxWidth(520);

        PauseTransition suggestDebounce = new PauseTransition(Duration.millis(380));
        suggestDebounce.setOnFinished(ev ->
                runPlaceSuggest(osmPlaceField.getText(), suggestList));
        osmPlaceField.textProperty().addListener((obs, o, n) -> {
            suggestDebounce.stop();
            suggestDebounce.playFromStart();
        });

        ComboBox<Integer> zoomBox = new ComboBox<>(FXCollections.observableArrayList(10, 11, 12, 13, 14, 15));
        zoomBox.setValue(12);
        zoomBox.setPrefWidth(80);

        Button fetchOsmBtn = new Button("Get map from OpenStreetMap");
        fetchOsmBtn.getStyleClass().add("primary-btn");

        Label osmGeoLabel = new Label("No OSM center stored yet — use the button above or upload a file only.");
        osmGeoLabel.setWrapText(true);
        osmGeoLabel.setMaxWidth(520);
        osmGeoLabel.setStyle("-fx-font-size: 11px; -fx-text-fill: #64748b;");

        Label fileLabel = new Label("No file loaded — use OSM above or choose a file");
        fileLabel.setWrapText(true);
        fileLabel.setMaxWidth(520);

        ImageView preview = new ImageView();
        preview.setPreserveRatio(true);
        preview.setFitWidth(400);
        preview.setFitHeight(280);

        fetchOsmBtn.setOnAction(e -> {
            String q = osmPlaceField.getText() != null ? osmPlaceField.getText().trim() : "";
            if (q.isBlank()) {
                status.setText("Enter a place name to look up on OpenStreetMap.");
                return;
            }
            int z = zoomBox.getValue() != null ? zoomBox.getValue() : 12;
            fetchOsmBtn.setDisable(true);
            status.setText("Geocoding (Nominatim/Photon) and downloading a map tile (may take a few seconds)…");

            Task<CityImageFetcher.MapFromPlace> task = new Task<>() {
                @Override
                protected CityImageFetcher.MapFromPlace call() {
                    return CityImageFetcher.fetchMapForPlace(q, z, 800, 480);
                }
            };

            task.setOnSucceeded(ev -> {
                fetchOsmBtn.setDisable(false);
                CityImageFetcher.MapFromPlace m = task.getValue();
                pendingOsmUi(m, q, z, status, osmGeoLabel, fileLabel, preview);
            });
            task.setOnFailed(ev -> {
                fetchOsmBtn.setDisable(false);
                Throwable t = task.getException();
                status.setText("OSM fetch failed: " + (t != null ? t.getMessage() : "unknown error"));
            });

            new Thread(task, "add-map-osm-fetch").start();
        });

        suggestList.setOnMouseClicked(ev -> {
            PlaceSearchSuggest.Pick p = suggestList.getSelectionModel().getSelectedItem();
            if (p == null) {
                return;
            }
            int z = zoomBox.getValue() != null ? zoomBox.getValue() : 12;
            fetchOsmBtn.setDisable(true);
            status.setText("Downloading map for selected place…");
            Task<CityImageFetcher.MapFromPlace> pickTask = new Task<>() {
                @Override
                protected CityImageFetcher.MapFromPlace call() {
                    return CityImageFetcher.fetchMapAtLatLon(p.lat(), p.lon(), z, 800, 480);
                }
            };
            pickTask.setOnSucceeded(e -> {
                fetchOsmBtn.setDisable(false);
                pendingOsmUi(pickTask.getValue(), p.label(), z, status, osmGeoLabel, fileLabel, preview);
            });
            pickTask.setOnFailed(e -> {
                fetchOsmBtn.setDisable(false);
                Throwable t = pickTask.getException();
                status.setText("Map download failed: " + (t != null ? t.getMessage() : "unknown error"));
            });
            new Thread(pickTask, "add-map-pick-osm").start();
        });

        Label sectionFile = new Label("Map image (required — pick one)");
        sectionFile.setStyle("-fx-font-weight: bold; -fx-font-size: 13px; -fx-text-fill: #334155;");

        TextArea descField = new TextArea();
        descField.setPromptText("Map description (e.g. “Downtown walking map”, required)");
        descField.setMaxWidth(520);
        descField.setPrefRowCount(3);

        Button chooseFile = new Button("Choose map image…");
        chooseFile.getStyleClass().add("secondary-btn");

        ComboBox<BundledMapSample> sampleCombo = new ComboBox<>(
                FXCollections.observableArrayList(BundledMapSample.BUNDLED));
        sampleCombo.setPromptText("Bundled sample map…");
        sampleCombo.setPrefWidth(220);
        sampleCombo.setTooltip(new Tooltip("PNG maps packaged with the app (same as src/main/resources/images in dev)"));
        sampleCombo.setConverter(new StringConverter<>() {
            @Override
            public String toString(BundledMapSample m) {
                return m == null ? "" : m.label();
            }

            @Override
            public BundledMapSample fromString(String s) {
                return null;
            }
        });
        sampleCombo.valueProperty().addListener((obs, oldV, newV) -> {
            if (newV == null) {
                return;
            }
            byte[] data = readBundledMapBytes(newV.resourcePath());
            Platform.runLater(() -> sampleCombo.getSelectionModel().clearSelection());
            if (data == null || data.length == 0) {
                status.setText("Could not load bundled map: " + newV.resourcePath());
                return;
            }
            selectedImage = data;
            clearOsmAnchor(osmGeoLabel);
            fileLabel.setText("Bundled: " + newV.label() + " (" + (data.length / 1024) + " KB)");
            status.setText("Sample map loaded — add description, then Save map to server.");
            try {
                preview.setImage(new Image(new ByteArrayInputStream(data), 800, 600, true, true));
            } catch (Exception ex) {
                preview.setImage(null);
            }
        });

        Button tinyPngBtn = new Button("Use tiny PNG (seed style, offline)");
        tinyPngBtn.getStyleClass().add("secondary-btn");
        tinyPngBtn.setOnAction(e -> {
            selectedImage = UIImages.tinyMapPngBytes();
            clearOsmAnchor(osmGeoLabel);
            fileLabel.setText("Using minimal PNG (placeholder BLOB pattern — swap for a real map anytime).");
            try {
                preview.setImage(new Image(new ByteArrayInputStream(selectedImage), 400, 280, true, true));
            } catch (Exception ex) {
                preview.setImage(null);
            }
            status.setText("Minimal map image set — add description, then Save map to server.");
        });

        chooseFile.setOnAction(e -> {
            FileChooser fc = new FileChooser();
            fc.setTitle("Select map image");
            fc.getExtensionFilters().addAll(
                    new FileChooser.ExtensionFilter("Images", "*.png", "*.jpg", "*.jpeg", "*.gif", "*.webp"),
                    new FileChooser.ExtensionFilter("All files", "*.*"));
            File startDir = preferredMapImagesDirectory();
            if (startDir != null && startDir.isDirectory()) {
                fc.setInitialDirectory(startDir);
            }
            Window owner = fileChooserOwner(nav, chooseFile);
            File file = fc.showOpenDialog(owner);
            if (file != null) {
                if (loadFile(file, status, fileLabel, preview)) {
                    clearOsmAnchor(osmGeoLabel);
                }
            }
        });

        Label dropHint = new Label("Or drop an image file here");
        dropHint.setStyle("-fx-text-fill: #64748b;");
        VBox dropZone = new VBox(8, dropHint);
        dropZone.setPadding(new Insets(20));
        dropZone.setStyle("-fx-border-color: #94a3b8; -fx-border-style: dashed; -fx-border-radius: 10; "
                + "-fx-background-color: #f8fafc;");
        dropZone.setMaxWidth(520);

        dropZone.setOnDragOver((DragEvent ev) -> {
            if (ev.getDragboard().hasFiles()) {
                ev.acceptTransferModes(TransferMode.COPY);
            }
            ev.consume();
        });
        dropZone.setOnDragDropped(ev -> {
            var db = ev.getDragboard();
            boolean ok = false;
            if (db.hasFiles() && !db.getFiles().isEmpty()) {
                File f = db.getFiles().getFirst();
                ok = loadFile(f, status, fileLabel, preview);
                if (ok) {
                    clearOsmAnchor(osmGeoLabel);
                }
            }
            ev.setDropCompleted(ok);
            ev.consume();
        });

        Label stepDesc = new Label("Description");
        stepDesc.setStyle("-fx-font-weight: bold; -fx-font-size: 13px; -fx-text-fill: #334155;");

        Label stepSave = new Label("Save to database");
        stepSave.setStyle("-fx-font-weight: bold; -fx-font-size: 13px; -fx-text-fill: #334155;");

        Button saveBtn = new Button("Save map to server");
        saveBtn.getStyleClass().add("primary-btn");
        saveBtn.setMaxWidth(Double.MAX_VALUE);

        saveBtn.setOnAction(e -> {
            String desc = descField.getText().trim();
            if (desc.isBlank()) {
                status.setText("Description is required.");
                return;
            }
            if (selectedImage == null || selectedImage.length == 0) {
                status.setText("Add a map image first: OpenStreetMap, Choose file, drop a file here, or Tiny PNG.");
                return;
            }
            status.setText("Sending ADD_MAP…");
            controller.addMap(cityId, desc, selectedImage, osmLat, osmLon, osmZoom);
        });

        controller.addListener("ADD_MAP", MessageType.ADD_MAP, resp -> {
            if (resp.isSuccess()) {
                String msg = resp.getMessage() != null ? resp.getMessage() : "Map added.";
                controller.refreshCityHub(cityId);
                javafx.stage.Window w = saveBtn.getScene() != null ? saveBtn.getScene().getWindow() : null;
                nav.back();
                Toast.show(w, msg, true);
            } else {
                status.setText(resp.getMessage());
            }
        });
        controller.setOnStatus("ADD_MAP", status::setText);

        HBox osmRow = new HBox(10, new Label("Zoom:"), zoomBox, fetchOsmBtn);
        osmRow.setAlignment(javafx.geometry.Pos.CENTER_LEFT);

        Platform.runLater(() -> {
            String hint = osmPlaceField.getText();
            if (hint != null && hint.trim().length() >= 2) {
                runPlaceSuggest(hint, suggestList);
            }
        });

        VBox form = new VBox(14, title, help, status,
                sectionOsm,
                new Label("Place name"), osmPlaceField,
                new Label("Suggestions — click a row to load the map"), suggestList,
                osmRow,
                osmGeoLabel,
                new Separator(),
                sectionFile,
                dropZone, preview,
                new HBox(10, sampleCombo, chooseFile, tinyPngBtn),
                fileLabel,
                new Separator(),
                stepDesc, descField,
                new Separator(),
                stepSave, saveBtn);
        form.setPadding(new Insets(24));

        return new BaseLayout(nav, controller, "Add Map", BaseLayout.wrapScrollable(form, false)).getRoot();
    }

    private static Window fileChooserOwner(Navigator nav, Control anchor) {
        if (nav != null && nav.getStage() != null) {
            return nav.getStage();
        }
        return anchor != null && anchor.getScene() != null ? anchor.getScene().getWindow() : null;
    }

    private void pendingOsmUi(CityImageFetcher.MapFromPlace m, String query, int zoom,
                              Label status, Label osmGeoLabel, Label fileLabel, ImageView preview) {
        if (m == null) {
            status.setText("Could not download a map tile for \"" + query + "\" (no results, blocked network, "
                    + "or OSM/Carto tile hosts unreachable). Try another place or zoom, use a bundled/file image "
                    + "below, or check VPN/firewall.");
            return;
        }
        selectedImage = m.png();
        osmLat = m.lat();
        osmLon = m.lon();
        osmZoom = zoom;
        fileLabel.setText("Image from OpenStreetMap static map (" + (m.png().length / 1024) + " KB)");
        osmGeoLabel.setText(String.format(
                "Stored center for OSM link: %.5f, %.5f — zoom %d (matches the fetched image).",
                m.lat(), m.lon(), zoom));
        status.setText("Map image loaded from OpenStreetMap. Add description, then Save map to server.");
        try {
            preview.setImage(new Image(new ByteArrayInputStream(m.png()), 800, 600, true, true));
        } catch (Exception ex) {
            preview.setImage(null);
        }
    }

    private void clearOsmAnchor(Label osmGeoLabel) {
        osmLat = null;
        osmLon = null;
        osmZoom = null;
        osmGeoLabel.setText("No OSM center stored — upload only, or fetch from OSM again.");
    }

    private static void runPlaceSuggest(String q, ListView<PlaceSearchSuggest.Pick> list) {
        if (q == null || q.trim().length() < 2) {
            Platform.runLater(() -> list.getItems().clear());
            return;
        }
        String qq = q.trim();
        Task<List<PlaceSearchSuggest.Pick>> t = new Task<>() {
            @Override
            protected List<PlaceSearchSuggest.Pick> call() {
                return PlaceSearchSuggest.search(qq, 12);
            }
        };
        t.setOnSucceeded(ev -> Platform.runLater(() ->
                list.setItems(FXCollections.observableArrayList(t.getValue()))));
        t.setOnFailed(ev -> Platform.runLater(() -> list.getItems().clear()));
        new Thread(t, "add-map-suggest").start();
    }

    /**
     * When developing from the repo root, “Choose map image” opens here first so you can grab the same PNGs
     * as the bundled samples without hunting the disk. Falls back to {@code ~/Pictures} when that path
     * does not exist.
     */
    private static File preferredMapImagesDirectory() {
        Path dev = Paths.get(System.getProperty("user.dir", "."))
                .resolve("src")
                .resolve("main")
                .resolve("resources")
                .resolve("images");
        if (Files.isDirectory(dev)) {
            return dev.toFile();
        }
        Path pictures = Paths.get(System.getProperty("user.home", ".")).resolve("Pictures");
        return Files.isDirectory(pictures) ? pictures.toFile() : null;
    }

    private static byte[] readBundledMapBytes(String classpathResource) {
        try (InputStream in = AddMapView.class.getResourceAsStream(classpathResource)) {
            if (in == null) {
                return null;
            }
            return in.readAllBytes();
        } catch (IOException e) {
            return null;
        }
    }

    private record BundledMapSample(String label, String resourcePath) {
        static final List<BundledMapSample> BUNDLED = List.of(
                new BundledMapSample("Tel Aviv (bundled PNG)", "/images/city_tel_aviv.png"),
                new BundledMapSample("Jerusalem (bundled PNG)", "/images/city_jerusalem.png"),
                new BundledMapSample("Haifa (bundled PNG)", "/images/city_haifa.png"),
                new BundledMapSample("Eilat (bundled PNG)", "/images/city_eilat.png"));
    }

    private boolean loadFile(File file, Label status, Label fileLabel, ImageView preview) {
        try {
            byte[] data = Files.readAllBytes(file.toPath());
            long mb15 = 15L * 1024 * 1024;
            if (data.length > mb15) {
                status.setText("Warning: file is very large (" + (data.length / (1024 * 1024)) + " MB). "
                        + "Upload may be slow; consider compressing.");
            } else {
                status.setText("");
            }
            selectedImage = data;
            fileLabel.setText("Selected: " + file.getName() + " (" + (data.length / 1024) + " KB)");
            try {
                preview.setImage(new Image(new ByteArrayInputStream(data), 800, 600, true, true));
            } catch (Exception ex) {
                preview.setImage(null);
                status.setText("Could not show preview; file will still be sent if you click Add map.");
            }
            return true;
        } catch (IOException ex) {
            status.setText("Error reading file: " + ex.getMessage());
            return false;
        }
    }
}
