package client;

import common.City;
import common.MessageType;
import javafx.geometry.Insets;
import javafx.scene.Parent;
import javafx.scene.control.*;
import javafx.scene.layout.*;

import java.util.List;

/**
 * Content manager sets prices; Company manager approves pending prices.
 */
public class SetPricesView {

    private final Navigator nav;
    private final ClientController controller;

    public SetPricesView(Navigator nav, ClientController controller) {
        this.nav = nav;
        this.controller = controller;
    }

    public Parent getRoot() {
        Label title = new Label("Price Management");
        title.getStyleClass().add("title-label");

        Label status = new Label();
        status.getStyleClass().add("status-label");

        // ── Set prices (Content Manager) ──
        Label setTitle = new Label("Set Prices for a City");
        setTitle.setStyle("-fx-font-weight: bold; -fx-font-size: 14px;");

        ComboBox<City> cityBox = new ComboBox<>();
        cityBox.setPromptText("Select City");
        cityBox.setPrefWidth(300);
        DraftUi.applyCityComboDraftAware(cityBox);

        TextField otpField = new TextField();
        otpField.setPromptText("One-time price");
        otpField.setMaxWidth(200);

        TextField subpField = new TextField();
        subpField.setPromptText("Subscription price/month");
        subpField.setMaxWidth(200);

        Button submitBtn = new Button("Submit for Approval");
        submitBtn.getStyleClass().add("primary-btn");
        submitBtn.setOnAction(e -> {
            City sel = cityBox.getValue();
            if (sel == null) { status.setText("Select a city"); return; }
            try {
                double otp = Double.parseDouble(otpField.getText().trim());
                double subp = Double.parseDouble(subpField.getText().trim());
                controller.setPrices(sel.getId(), otp, subp);
            } catch (NumberFormatException ex) {
                status.setText("Invalid price values");
            }
        });

        // ── Pending prices (Company Manager) ──
        Label pendTitle = new Label("Pending Price Approvals");
        pendTitle.setStyle("-fx-font-weight: bold; -fx-font-size: 14px;");

        ListView<City> pendingList = new ListView<>();
        pendingList.setPrefHeight(200);
        pendingList.setCellFactory(lv -> new ListCell<>() {
            @Override
            protected void updateItem(City c, boolean empty) {
                super.updateItem(c, empty);
                if (empty || c == null) { setText(null); return; }
                setText(c.getName() + String.format(" — One-time: $%.2f  |  Sub: $%.2f/mo",
                        c.getOneTimePrice(), c.getSubscriptionPrice()));
            }
        });

        Button approveBtn = new Button("Approve Price");
        approveBtn.getStyleClass().add("primary-btn");
        approveBtn.setOnAction(e -> {
            City sel = pendingList.getSelectionModel().getSelectedItem();
            if (sel == null) { status.setText("Select a pending price"); return; }
            controller.approvePrice(sel.getId());
        });

        // ── Listeners ──
        controller.addListener("PRICES", MessageType.GET_CITIES, resp -> {
            if (resp.isSuccess()) cityBox.getItems().setAll(resp.<List<City>>getDataAs());
        });

        controller.addListener("PRICES", MessageType.SET_PRICES, resp -> {
            status.setText(resp.getMessage());
            controller.requestPendingPrices();
        });

        controller.addListener("PRICES", MessageType.APPROVE_PRICE, resp -> {
            status.setText(resp.getMessage());
            controller.requestPendingPrices();
        });

        controller.addListener("PRICES", MessageType.GET_PENDING_PRICES, resp -> {
            if (resp.isSuccess()) pendingList.getItems().setAll(resp.<List<City>>getDataAs());
        });

        controller.setOnStatus("PRICES", status::setText);
        controller.requestCities();
        controller.requestPendingPrices();

        VBox content = new VBox(16, title, status);
        if (controller.isContentManager()) {
            content.getChildren().addAll(setTitle,
                    new HBox(10, cityBox, otpField, subpField, submitBtn));
        }
        if (controller.isCompanyManager()) {
            content.getChildren().addAll(new Separator(), pendTitle, pendingList, approveBtn);
        }
        content.setPadding(new Insets(24));

        return new BaseLayout(nav, controller, "Prices", BaseLayout.wrapScrollable(content, false)).getRoot();
    }
}
