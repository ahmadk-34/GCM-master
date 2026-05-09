package client;

import common.Category;
import common.MessageType;
import javafx.geometry.Insets;
import javafx.scene.Parent;
import javafx.scene.control.*;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;

import java.util.List;

/**
 * Content staff: add, rename, or delete POI categories used when placing points of interest on maps.
 */
public class ManageCategoriesView {

    private final Navigator nav;
    private final ClientController controller;

    public ManageCategoriesView(Navigator nav, ClientController controller) {
        this.nav = nav;
        this.controller = controller;
    }

    public Parent getRoot() {
        Label title = new Label("POI Categories");
        title.getStyleClass().add("title-label");

        Label status = new Label();
        status.getStyleClass().add("status-label");

        ListView<Category> listView = new ListView<>();
        listView.setPrefHeight(400);
        listView.setCellFactory(lv -> new ListCell<>() {
            @Override
            protected void updateItem(Category cat, boolean empty) {
                super.updateItem(cat, empty);
                setText(empty || cat == null ? null : cat.getId() + ". " + cat.getName());
            }
        });

        TextField nameField = new TextField();
        nameField.setPromptText("New category name");
        nameField.setMaxWidth(300);

        Button addBtn = new Button("Add Category");
        addBtn.getStyleClass().add("primary-btn");
        addBtn.setOnAction(e -> {
            String name = nameField.getText().trim();
            if (name.isBlank()) { status.setText("Enter a category name"); return; }
            controller.addCategory(name);
        });

        controller.addListener("CATEGORIES", MessageType.GET_CATEGORIES, resp -> {
            if (resp.isSuccess()) {
                List<Category> cats = resp.getDataAs();
                listView.getItems().setAll(cats);
            }
        });

        controller.addListener("CATEGORIES", MessageType.ADD_CATEGORY, resp -> {
            status.setText(resp.getMessage());
            if (resp.isSuccess()) {
                nameField.clear();
                controller.requestCategories();
            }
        });

        controller.setOnStatus("CATEGORIES", status::setText);
        controller.requestCategories();

        HBox addRow = new HBox(10, nameField, addBtn);
        VBox content = new VBox(12, title, status, listView, addRow);
        content.setPadding(new Insets(24));

        return new BaseLayout(nav, controller, "Categories", BaseLayout.wrapScrollable(content, false)).getRoot();
    }
}
