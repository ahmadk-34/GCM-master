package client;

import common.*;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.geometry.Insets;
import javafx.scene.Parent;
import javafx.scene.control.*;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;

import java.util.ArrayList;
import java.util.List;

/**
 * Staff: edit tour description and stop order/durations for an existing city tour.
 */
public class EditTourView {

    private final Navigator nav;
    private final ClientController controller;
    private final Tour tour;
    private final ObservableList<PointOfInterest> availablePois = FXCollections.observableArrayList();
    private final ObservableList<TourStop> selectedStops = FXCollections.observableArrayList();

    public EditTourView(Navigator nav, ClientController controller, Tour tour) {
        this.nav = nav;
        this.controller = controller;
        this.tour = tour;
    }

    public Parent getRoot() {
        Label title = new Label("Edit Tour");
        title.getStyleClass().add("title-label");

        Label status = new Label();
        status.getStyleClass().add("status-label");

        TextArea descField = new TextArea(tour.getDescription());
        descField.setPrefRowCount(3);
        descField.setMaxWidth(500);

        // Pre-populate stops
        selectedStops.addAll(tour.getStops());

        ListView<PointOfInterest> poiListView = new ListView<>(availablePois);
        poiListView.setPrefHeight(150);
        poiListView.setCellFactory(lv -> new ListCell<>() {
            @Override
            protected void updateItem(PointOfInterest poi, boolean empty) {
                super.updateItem(poi, empty);
                setText(empty || poi == null ? null : poi.getName() + " [" + poi.getCategoryName() + "]");
            }
        });

        TextField durationField = new TextField();
        durationField.setPromptText("Duration (min)");
        durationField.setMaxWidth(120);

        Button addStopBtn = new Button("Add Stop");
        addStopBtn.getStyleClass().add("secondary-btn");
        addStopBtn.setOnAction(e -> {
            PointOfInterest sel = poiListView.getSelectionModel().getSelectedItem();
            if (sel == null) return;
            try {
                int duration = Integer.parseInt(durationField.getText().trim());
                int order = selectedStops.size() + 1;
                selectedStops.add(new TourStop(0, tour.getId(), sel.getId(), sel.getName(), order, duration));
                durationField.clear();
            } catch (NumberFormatException ex) {
                status.setText("Duration must be a number");
            }
        });

        ListView<TourStop> stopsListView = new ListView<>(selectedStops);
        stopsListView.setPrefHeight(200);

        Button removeStop = new Button("Remove Selected");
        removeStop.getStyleClass().add("icon-btn");
        removeStop.setOnAction(e -> {
            TourStop sel = stopsListView.getSelectionModel().getSelectedItem();
            if (sel != null) selectedStops.remove(sel);
            for (int i = 0; i < selectedStops.size(); i++) {
                selectedStops.get(i).setStopOrder(i + 1);
            }
            stopsListView.refresh();
        });

        Button saveBtn = new Button("Save Changes");
        saveBtn.getStyleClass().add("primary-btn");
        saveBtn.setOnAction(e -> {
            String desc = descField.getText().trim();
            if (desc.isBlank()) { status.setText("Description required"); return; }
            controller.updateTour(tour.getId(), desc, new ArrayList<>(selectedStops));
        });

        controller.addListener("EDIT_TOUR", MessageType.GET_POIS_BY_CITY, resp -> {
            if (resp.isSuccess()) availablePois.setAll(resp.<List<PointOfInterest>>getDataAs());
        });

        controller.addListener("EDIT_TOUR", MessageType.UPDATE_TOUR, resp -> {
            if (resp.isSuccess()) {
                String msg = resp.getMessage() != null ? resp.getMessage() : "Tour saved.";
                controller.refreshCityHub(tour.getCityId());
                javafx.stage.Window w = saveBtn.getScene() != null ? saveBtn.getScene().getWindow() : null;
                nav.back();
                Toast.show(w, msg, true);
            } else {
                status.setText(resp.getMessage());
            }
        });

        controller.setOnStatus("EDIT_TOUR", status::setText);
        controller.requestPoisByCity(tour.getCityId());

        HBox addRow = new HBox(10, durationField, addStopBtn);
        VBox content = new VBox(12, title, status,
                new Label("Description"), descField,
                new Label("Available POIs"), poiListView, addRow,
                new Label("Stops"), stopsListView, removeStop, saveBtn);
        content.setPadding(new Insets(24));

        return new BaseLayout(nav, controller, "Edit Tour", BaseLayout.wrapScrollable(content, false)).getRoot();
    }
}
