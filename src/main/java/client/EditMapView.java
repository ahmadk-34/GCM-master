package client;

import common.CityMap;
import common.MessageType;
import javafx.geometry.Insets;
import javafx.scene.Parent;
import javafx.scene.control.*;
import javafx.scene.layout.VBox;
import javafx.stage.FileChooser;

import java.io.File;
import java.nio.file.Files;

/**
 * Staff: change map description/replace raster and notify staff when external basemap metadata should be refreshed.
 */
public class EditMapView {

    private final Navigator nav;
    private final ClientController controller;
    private final CityMap map;

    public EditMapView(Navigator nav, ClientController controller, CityMap map) {
        this.nav = nav;
        this.controller = controller;
        this.map = map;
    }

    public Parent getRoot() {
        Label title = new Label("Edit Map");
        title.getStyleClass().add("title-label");

        Label status = new Label();
        status.getStyleClass().add("status-label");

        TextArea descField = new TextArea(map.getDescription());
        descField.setPromptText("Map description");
        descField.setPrefRowCount(3);

        Label fileLabel = new Label("Current image will be kept unless you select a new one.");
        fileLabel.setWrapText(true);

        final byte[][] selectedImage = {null};

        Button chooseFile = new Button("Choose New Image...");
        chooseFile.getStyleClass().add("secondary-btn");
        chooseFile.setOnAction(e -> {
            FileChooser fc = new FileChooser();
            fc.setTitle("Select Map Image");
            fc.getExtensionFilters().add(
                    new FileChooser.ExtensionFilter("Images", "*.png", "*.jpg", "*.jpeg", "*.gif"));
            File file = fc.showOpenDialog(chooseFile.getScene().getWindow());
            if (file != null) {
                try {
                    selectedImage[0] = Files.readAllBytes(file.toPath());
                    fileLabel.setText("Selected: " + file.getName() + " (" + selectedImage[0].length / 1024 + " KB)");
                } catch (Exception ex) {
                    status.setText("Error reading file: " + ex.getMessage());
                }
            }
        });

        Button saveBtn = new Button("Save Changes");
        saveBtn.getStyleClass().add("primary-btn");
        saveBtn.setOnAction(e -> {
            String desc = descField.getText().trim();
            if (desc.isBlank()) {
                status.setText("Description cannot be empty");
                return;
            }
            byte[] imgData = selectedImage[0] != null ? selectedImage[0] : map.getImageData();
            controller.updateMap(map.getId(), desc, imgData);
        });

        controller.addListener("EDIT_MAP", MessageType.UPDATE_MAP, resp -> {
            if (resp.isSuccess()) {
                String msg = "Map updated.";
                controller.refreshCityHub(map.getCityId());
                javafx.stage.Window w = saveBtn.getScene() != null ? saveBtn.getScene().getWindow() : null;
                nav.back();
                Toast.show(w, msg, true);
            } else {
                status.setText(resp.getMessage());
            }
        });

        controller.addListener("EDIT_MAP", MessageType.NOTIFY_EXTERNAL_MAP_UPDATE, resp -> {
            if (resp.isSuccess()) {
                status.setText(resp.getMessage());
                controller.requestNotifications();
            } else {
                status.setText(resp.getMessage());
            }
        });

        controller.setOnStatus("EDIT_MAP", status::setText);

        VBox mainFields = new VBox(12,
                new Label("Description:"), descField,
                new Label("Image:"), fileLabel, chooseFile,
                saveBtn);

        if (!controller.isCustomer()) {
            Separator sep = new Separator();
            Label extTitle = new Label("External cartography system");
            extTitle.getStyleClass().add("title-label");
            Label extHelp = new Label(
                    "When the company's map-production system publishes a new basemap for this sheet, "
                            + "record it here so all editors get an in-app alert to refresh the image and check POI positions.");
            extHelp.setWrapText(true);
            TextField extNote = new TextField();
            extNote.setPromptText("Optional reference (ticket id, file name, …)");
            extNote.setMaxWidth(480);
            Button notifyEditors = new Button("Notify editorial staff");
            notifyEditors.getStyleClass().add("secondary-btn");
            notifyEditors.setOnAction(e -> controller.notifyExternalMapUpdate(
                    map.getCityId(), map.getId(), extNote.getText()));
            mainFields.getChildren().addAll(sep, extTitle, extHelp, extNote, notifyEditors);
        }

        VBox content = new VBox(12, title, status, mainFields);
        content.setPadding(new Insets(24));

        return new BaseLayout(nav, controller, "Edit Map", BaseLayout.wrapScrollable(content, false)).getRoot();
    }
}
