package client;

import common.*;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Parent;
import javafx.scene.control.*;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.*;
import javafx.stage.FileChooser;

import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.util.List;
import java.util.Optional;

/**
 * Staff: click map to set coordinates, add/edit/delete POIs, link placements to shared {@code PoiPlace} records, and upload POI images.
 */
public class MapEditorView {

    private final Navigator nav;
    private final ClientController controller;
    private final CityMap map;

    private final Pane mapOverlay = new Pane();
    private final Label status = new Label("Click on the map to set coordinates");
    private final ListView<PointOfInterest> poiList = new ListView<>();
    private List<Category> categories = List.of();

    private PointOfInterest editingPoi = null;
    private byte[] selectedPoiImage = null;

    public MapEditorView(Navigator nav, ClientController controller, CityMap map) {
        this.nav = nav;
        this.controller = controller;
        this.map = map;
    }

    public Parent getRoot() {
        Label title = new Label("Map Editor: " + map.getDescription());
        title.getStyleClass().add("title-label");
        status.getStyleClass().add("status-label");

        // ── Map area (left side) ──
        StackPane mapArea = new StackPane();
        mapArea.setStyle("-fx-border-color: #ccc; -fx-background-color: #eee;");
        mapArea.setMinSize(600, 400);
        mapArea.getChildren().add(mapOverlay);

        // ── POI list (text only; no thumbnails) ──
        Label poiTitle = new Label("Points of Interest");
        poiTitle.getStyleClass().add("title-label");

        poiList.setPrefHeight(300);
        poiList.setCellFactory(lv -> new ListCell<>() {
            @Override
            protected void updateItem(PointOfInterest poi, boolean empty) {
                super.updateItem(poi, empty);
                if (empty || poi == null) {
                    setGraphic(null);
                    setText(null);
                } else {
                    setGraphic(null);
                    setText(poi.getName() + " [" + poi.getCategoryName() + "] - " + poi.getDescription());
                }
            }
        });

        Button deleteBtn = new Button("Delete Selected POI");
        deleteBtn.getStyleClass().add("secondary-btn");
        deleteBtn.setOnAction(e -> {
            PointOfInterest sel = poiList.getSelectionModel().getSelectedItem();
            if (sel == null) return;
            Alert confirm = new Alert(Alert.AlertType.CONFIRMATION,
                    "Delete POI \"" + sel.getName() + "\"?", ButtonType.YES, ButtonType.NO);
            confirm.setHeaderText("Confirm Delete");
            Optional<ButtonType> result = confirm.showAndWait();
            if (result.isPresent() && result.get() == ButtonType.YES) {
                controller.deletePoi(sel.getId());
                controller.requestPoisByMap(map.getId());
            }
        });

        // ── POI form (Add / Edit) ──
        Label formTitle = new Label("Add Point of Interest");
        formTitle.getStyleClass().add("title-label");

        TextField nameField = new TextField();
        nameField.setPromptText("POI Name");
        TextField xField = new TextField();
        xField.setPromptText("X coordinate");
        TextField yField = new TextField();
        yField.setPromptText("Y coordinate");

        ComboBox<Category> catBox = new ComboBox<>();
        catBox.setPromptText("Category");
        catBox.setCellFactory(lv -> new ListCell<>() {
            @Override
            protected void updateItem(Category c, boolean empty) {
                super.updateItem(c, empty);
                setText(empty || c == null ? null : c.getName());
            }
        });
        catBox.setButtonCell(new ListCell<>() {
            @Override
            protected void updateItem(Category c, boolean empty) {
                super.updateItem(c, empty);
                setText(empty || c == null ? null : c.getName());
            }
        });

        TextArea descField = new TextArea();
        descField.setPromptText("Description");
        descField.setPrefRowCount(2);
        TextField accessField = new TextField();
        accessField.setPromptText("Accessibility for special needs (e.g. Yes / No, wheelchair, details)");

        // ── POI image chooser ──
        Label imgLabel = new Label("No image selected");
        Button chooseImgBtn = new Button("Choose POI Image");
        chooseImgBtn.getStyleClass().add("secondary-btn");
        chooseImgBtn.setOnAction(e -> {
            FileChooser fc = new FileChooser();
            fc.setTitle("Select POI Image");
            fc.getExtensionFilters().add(
                    new FileChooser.ExtensionFilter("Images", "*.png", "*.jpg", "*.jpeg"));
            File file = fc.showOpenDialog(null);
            if (file != null) {
                try {
                    selectedPoiImage = Files.readAllBytes(file.toPath());
                    imgLabel.setText("Selected: " + file.getName() +
                            " (" + (selectedPoiImage.length / 1024) + " KB)");
                } catch (IOException ex) {
                    status.setText("Error reading image: " + ex.getMessage());
                }
            }
        });

        Button clearImgBtn = new Button("Clear Image");
        clearImgBtn.getStyleClass().add("secondary-btn");
        clearImgBtn.setOnAction(e -> {
            selectedPoiImage = null;
            imgLabel.setText("No image selected");
        });

        HBox imgRow = new HBox(8, chooseImgBtn, clearImgBtn);

        Button saveBtn = new Button("Add POI");
        saveBtn.getStyleClass().add("primary-btn");

        Button cancelEditBtn = new Button("Cancel Edit");
        cancelEditBtn.getStyleClass().add("secondary-btn");
        cancelEditBtn.setVisible(false);
        cancelEditBtn.setManaged(false);

        Runnable clearForm = () -> {
            editingPoi = null;
            selectedPoiImage = null;
            formTitle.setText("Add Point of Interest");
            saveBtn.setText("Add POI");
            cancelEditBtn.setVisible(false);
            cancelEditBtn.setManaged(false);
            nameField.clear();
            xField.clear();
            yField.clear();
            descField.clear();
            accessField.clear();
            catBox.getSelectionModel().clearSelection();
            imgLabel.setText("No image selected");
        };

        cancelEditBtn.setOnAction(e -> clearForm.run());

        // ── Edit button: populate form from selected POI ──
        Button editBtn = new Button("Edit Selected POI");
        editBtn.getStyleClass().add("secondary-btn");
        editBtn.setOnAction(e -> {
            PointOfInterest sel = poiList.getSelectionModel().getSelectedItem();
            if (sel == null) {
                status.setText("Select a POI to edit");
                return;
            }
            editingPoi = sel;
            formTitle.setText("Edit: " + sel.getName());
            saveBtn.setText("Update POI");
            cancelEditBtn.setVisible(true);
            cancelEditBtn.setManaged(true);
            nameField.setText(sel.getName());
            xField.setText(String.valueOf(sel.getX()));
            yField.setText(String.valueOf(sel.getY()));
            descField.setText(sel.getDescription());
            accessField.setText(sel.getAccessibility() != null ? sel.getAccessibility() : "");
            for (Category c : categories) {
                if (c.getId() == sel.getCategoryId()) {
                    catBox.getSelectionModel().select(c);
                    break;
                }
            }
            if (sel.hasImage()) {
                selectedPoiImage = sel.getImageData();
                imgLabel.setText("Current image (" + (selectedPoiImage.length / 1024) + " KB)");
            } else {
                selectedPoiImage = null;
                imgLabel.setText("No image");
            }
            status.setText("Editing POI: " + sel.getName());
        });

        // ── Save (Add / Update) ──
        saveBtn.setOnAction(e -> {
            try {
                String name = nameField.getText().trim();
                double x = Double.parseDouble(xField.getText().trim());
                double y = Double.parseDouble(yField.getText().trim());
                Category cat = catBox.getValue();
                if (name.isBlank() || cat == null) {
                    status.setText("Fill all required fields");
                    return;
                }

                if (editingPoi != null) {
                    controller.updatePoi(editingPoi.getId(), name, x, y, cat.getId(),
                            descField.getText().trim(), accessField.getText().trim(), selectedPoiImage);
                } else {
                    controller.addPoi(map.getId(), name, x, y, cat.getId(),
                            descField.getText().trim(), accessField.getText().trim(), selectedPoiImage);
                }
            } catch (NumberFormatException ex) {
                status.setText("X and Y must be numbers");
            }
        });

        // ── Click on map to set coordinates ──
        mapOverlay.setOnMouseClicked(e -> {
            xField.setText(String.format("%.1f", e.getX()));
            yField.setText(String.format("%.1f", e.getY()));
            status.setText("Coordinates set: " + xField.getText() + ", " + yField.getText());
        });

        // ── Layout assembly ──
        HBox poiBtns = new HBox(8, editBtn, deleteBtn);

        Label linkTitle = new Label("Same POI on multiple maps");
        linkTitle.getStyleClass().add("title-label");
        Label linkHint = new Label(
                "POIs you add below are shared per city. Pick an existing one, click the map to set X/Y, then place it on this map.");
        linkHint.setWrapText(true);
        linkHint.setMaxWidth(360);
        linkHint.setStyle("-fx-font-size: 11px; -fx-text-fill: #64748b;");
        ComboBox<PoiPlaceSummary> placePick = new ComboBox<>();
        placePick.setPromptText("Existing city POI…");
        placePick.setMaxWidth(Double.MAX_VALUE);
        Button placeSharedBtn = new Button("Place selected POI at X/Y");
        placeSharedBtn.getStyleClass().add("primary-btn");
        placeSharedBtn.setOnAction(e -> {
            PoiPlaceSummary pl = placePick.getSelectionModel().getSelectedItem();
            if (pl == null) {
                status.setText("Select an existing POI first");
                return;
            }
            try {
                double px = Double.parseDouble(xField.getText().trim());
                double py = Double.parseDouble(yField.getText().trim());
                controller.addPoiPlacement(pl.getId(), map.getId(), px, py);
            } catch (NumberFormatException ex) {
                status.setText("Click the map (or enter numbers) for X and Y");
            }
        });
        Separator linkSep = new Separator();

        VBox addForm = new VBox(8, formTitle, nameField, xField, yField, catBox,
                descField, accessField, imgRow, imgLabel,
                new HBox(8, saveBtn, cancelEditBtn));
        VBox rightPanel = new VBox(12, poiTitle, poiList, poiBtns, linkSep, linkTitle, linkHint,
                placePick, placeSharedBtn, new Separator(), addForm);
        rightPanel.setPadding(new Insets(12));
        rightPanel.setPrefWidth(380);

        BorderPane main = new BorderPane();
        main.setTop(new VBox(8, title, status));
        main.setCenter(mapArea);
        main.setRight(rightPanel);
        main.setPadding(new Insets(12));

        // ── Listeners ──
        controller.addListener("MAP_EDITOR", MessageType.GET_POIS_BY_MAP, resp -> {
            if (resp.isSuccess()) {
                List<PointOfInterest> pois = resp.getDataAs();
                poiList.getItems().setAll(pois);
            }
        });

        controller.addListener("MAP_EDITOR", MessageType.GET_CATEGORIES, resp -> {
            if (resp.isSuccess()) {
                categories = resp.getDataAs();
                catBox.getItems().setAll(categories);
            }
        });

        controller.addListener("MAP_EDITOR", MessageType.ADD_POI, resp -> {
            status.setText(resp.getMessage());
            if (resp.isSuccess()) {
                clearForm.run();
                controller.requestPoisByMap(map.getId());
                controller.requestPoiPlacesByCity(map.getCityId());
            }
        });

        controller.addListener("MAP_EDITOR", MessageType.UPDATE_POI, resp -> {
            status.setText(resp.getMessage());
            if (resp.isSuccess()) {
                clearForm.run();
                controller.requestPoisByMap(map.getId());
                controller.requestPoiPlacesByCity(map.getCityId());
            }
        });

        controller.addListener("MAP_EDITOR", MessageType.DELETE_POI, resp -> {
            status.setText(resp.getMessage());
            controller.requestPoisByMap(map.getId());
            controller.requestPoiPlacesByCity(map.getCityId());
        });

        controller.addListener("MAP_EDITOR", MessageType.GET_POI_PLACES_BY_CITY, resp -> {
            if (resp.isSuccess()) {
                List<PoiPlaceSummary> places = resp.getDataAs();
                placePick.getItems().setAll(places != null ? places : List.of());
            }
        });

        controller.addListener("MAP_EDITOR", MessageType.ADD_POI_PLACEMENT, resp -> {
            status.setText(resp.getMessage());
            if (resp.isSuccess()) {
                controller.requestPoisByMap(map.getId());
            }
        });

        controller.addListener("MAP_EDITOR", MessageType.VIEW_MAP, resp -> {
            if (resp.isSuccess()) {
                CityMap fullMap = resp.getDataAs();
                if (fullMap != null && fullMap.getImageData() != null) {
                    Image img = new Image(new ByteArrayInputStream(fullMap.getImageData()));
                    ImageView iv = new ImageView(img);
                    iv.setFitWidth(600);
                    iv.setPreserveRatio(true);
                    mapOverlay.getChildren().add(0, iv);
                }
            }
        });

        controller.setOnStatus("MAP_EDITOR", status::setText);

        controller.requestPoisByMap(map.getId());
        controller.requestPoiPlacesByCity(map.getCityId());
        controller.requestCategories();
        controller.viewMap(map.getId());

        return new BaseLayout(nav, controller, "Map Editor", BaseLayout.wrapScrollable(main, true)).getRoot();
    }
}
