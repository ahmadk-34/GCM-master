package client;

import common.City;
import common.MessageType;
import javafx.geometry.Insets;
import javafx.scene.Parent;
import javafx.scene.control.*;
import javafx.scene.layout.VBox;

/**
 * Staff: update city name, description, and approval-related fields sent as an update request to the server.
 */
public class EditCityView {

    private final Navigator nav;
    private final ClientController controller;
    private final City city;

    public EditCityView(Navigator nav, ClientController controller, City city) {
        this.nav = nav;
        this.controller = controller;
        this.city = city;
    }

    public Parent getRoot() {
        Label title = new Label("Edit City: " + city.getName());
        title.getStyleClass().add("title-label");

        Label status = new Label();
        status.getStyleClass().add("status-label");

        TextField nameField = new TextField(city.getName());
        nameField.setMaxWidth(500);

        TextArea descField = new TextArea(city.getDescription());
        descField.setMaxWidth(500);
        descField.setPrefRowCount(4);

        Button saveBtn = new Button("Save Changes");
        saveBtn.getStyleClass().add("primary-btn");

        saveBtn.setOnAction(e -> {
            String name = nameField.getText().trim();
            if (name.isBlank()) { status.setText("Name is required"); return; }
            controller.updateCity(city.getId(), name, descField.getText().trim());
        });

        controller.addListener("EDIT_CITY", MessageType.UPDATE_CITY, resp -> {
            if (resp.isSuccess()) {
                String msg = resp.getMessage() != null ? resp.getMessage() : "City saved.";
                controller.refreshCityHub(city.getId());
                javafx.stage.Window w = saveBtn.getScene() != null ? saveBtn.getScene().getWindow() : null;
                nav.back();
                Toast.show(w, msg, true);
            } else {
                status.setText(resp.getMessage());
            }
        });
        controller.setOnStatus("EDIT_CITY", status::setText);

        VBox form = new VBox(12, title, status,
                new Label("Name"), nameField,
                new Label("Description"), descField,
                saveBtn);
        form.setPadding(new Insets(24));

        return new BaseLayout(nav, controller, "Edit City", BaseLayout.wrapScrollable(form, false)).getRoot();
    }
}
