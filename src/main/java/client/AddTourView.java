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
 * Create a new tour for a city. Select POIs from any map of the city.
 */
public class AddTourView {

    private final Navigator nav;
    private final ClientController controller;
    private final int cityId;
    private final ObservableList<PointOfInterest> availablePois = FXCollections.observableArrayList();
    private final ObservableList<TourStopEntry> selectedStops = FXCollections.observableArrayList();

    public AddTourView(Navigator nav, ClientController controller, int cityId) {
        this.nav = nav;
        this.controller = controller;
        this.cityId = cityId;
    }

    public Parent getRoot() {
        Label title = new Label("Create Tour");
        title.getStyleClass().add("title-label");

        Label status = new Label();
        status.getStyleClass().add("status-label");

        TextArea descField = new TextArea();
        descField.setPromptText("Tour description");
        descField.setPrefRowCount(3);
        descField.setMaxWidth(500);

        // Available POIs (from all maps of this city)
        Label poisLabel = new Label("Available POIs (from all maps)");
        poisLabel.getStyleClass().add("title-label");

        ListView<PointOfInterest> poiListView = new ListView<>(availablePois);
        poiListView.setPrefHeight(200);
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

        Button addStopBtn = new Button("Add to Tour");
        addStopBtn.getStyleClass().add("secondary-btn");
        addStopBtn.setOnAction(e -> {
            PointOfInterest sel = poiListView.getSelectionModel().getSelectedItem();
            if (sel == null) { status.setText("Select a POI first"); return; }
            try {
                int duration = Integer.parseInt(durationField.getText().trim());
                int order = selectedStops.size() + 1;
                selectedStops.add(new TourStopEntry(sel, order, duration));
                durationField.clear();
            } catch (NumberFormatException ex) {
                status.setText("Duration must be a number");
            }
        });

        // Selected stops
        Label stopsLabel = new Label("Tour Stops (in order)");
        stopsLabel.getStyleClass().add("title-label");

        ListView<TourStopEntry> stopsListView = new ListView<>(selectedStops);
        stopsListView.setPrefHeight(200);

        Button removeStop = new Button("Remove Selected Stop");
        removeStop.getStyleClass().add("icon-btn");
        removeStop.setOnAction(e -> {
            TourStopEntry sel = stopsListView.getSelectionModel().getSelectedItem();
            if (sel != null) selectedStops.remove(sel);
            // Reorder
            for (int i = 0; i < selectedStops.size(); i++)
                selectedStops.get(i).order = i + 1;
            stopsListView.refresh();
        });

        Button createBtn = new Button("Create Tour");
        createBtn.getStyleClass().add("primary-btn");
        createBtn.setOnAction(e -> {
            String desc = descField.getText().trim();
            if (desc.isBlank()) { status.setText("Description is required"); return; }
            if (selectedStops.isEmpty()) { status.setText("Add at least one stop"); return; }

            List<TourStop> stops = new ArrayList<>();
            for (TourStopEntry entry : selectedStops) {
                stops.add(new TourStop(0, 0, entry.poi.getId(), entry.poi.getName(),
                        entry.order, entry.duration));
            }
            controller.addTour(cityId, desc, stops);
        });

        controller.addListener("ADD_TOUR", MessageType.GET_POIS_BY_CITY, resp -> {
            if (resp.isSuccess()) {
                List<PointOfInterest> pois = resp.getDataAs();
                availablePois.setAll(pois);
            }
        });

        controller.addListener("ADD_TOUR", MessageType.ADD_TOUR, resp -> {
            if (resp.isSuccess()) {
                String msg = resp.getMessage() != null ? resp.getMessage() : "Tour created.";
                controller.refreshCityHub(cityId);
                javafx.stage.Window w = createBtn.getScene() != null ? createBtn.getScene().getWindow() : null;
                nav.back();
                Toast.show(w, msg, true);
            } else {
                status.setText(resp.getMessage());
            }
        });

        controller.setOnStatus("ADD_TOUR", status::setText);
        controller.requestPoisByCity(cityId);

        HBox addStopRow = new HBox(10, durationField, addStopBtn);

        VBox content = new VBox(12, title, status,
                new Label("Description"), descField,
                poisLabel, poiListView, addStopRow,
                stopsLabel, stopsListView, removeStop,
                createBtn);
        content.setPadding(new Insets(24));

        return new BaseLayout(nav, controller, "New Tour", BaseLayout.wrapScrollable(content, false)).getRoot();
    }

    /** Helper class for displaying tour stops being composed */
    private static class TourStopEntry {
        PointOfInterest poi;
        int order;
        int duration;

        TourStopEntry(PointOfInterest poi, int order, int duration) {
            this.poi = poi; this.order = order; this.duration = duration;
        }

        @Override
        public String toString() {
            return order + ". " + poi.getName() + " (" + duration + " min)";
        }
    }
}
