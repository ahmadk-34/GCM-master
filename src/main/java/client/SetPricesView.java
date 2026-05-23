package client;

import common.City;
import common.MessageType;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Parent;
import javafx.scene.control.*;
import javafx.scene.layout.*;

import java.util.List;

/**
 * Content manager sets prices; company manager approves or denies pending prices (same actions as {@link HomeView}).
 */
public class SetPricesView {

    private final Navigator nav;
    private final ClientController controller;

    private final VBox pendingCardsBox = new VBox(10);
    private Label status;

    public SetPricesView(Navigator nav, ClientController controller) {
        this.nav = nav;
        this.controller = controller;
    }

    public Parent getRoot() {
        Label title = new Label("Price Management");
        title.getStyleClass().add("title-label");

        status = new Label();
        status.getStyleClass().add("status-label");

        VBox content = new VBox(16, title, status);

        if (controller.isContentManager()) {
            content.getChildren().add(buildSubmitSection());
        }
        if (controller.isCompanyManager()) {
            if (controller.isContentManager()) {
                content.getChildren().add(new Separator());
            }
            content.getChildren().add(buildPendingSection());
        }

        registerListeners();
        content.setPadding(new Insets(24));

        controller.requestCities();
        controller.requestPendingPrices();

        return new BaseLayout(nav, controller, "Prices", BaseLayout.wrapScrollable(content, false)).getRoot();
    }

    private VBox buildSubmitSection() {
        Label setTitle = new Label("Set prices for a city (content manager)");
        setTitle.setStyle("-fx-font-weight: bold; -fx-font-size: 14px;");

        ComboBox<City> cityBox = new ComboBox<>();
        cityBox.setPromptText("Select city");
        cityBox.setPrefWidth(300);
        DraftUi.applyCityComboDraftAware(cityBox);

        TextField otpField = new TextField();
        otpField.setPromptText("One-time price");
        otpField.setMaxWidth(200);

        TextField subpField = new TextField();
        subpField.setPromptText("Subscription price / month");
        subpField.setMaxWidth(200);

        Button submitBtn = new Button("Submit for approval");
        submitBtn.getStyleClass().add("primary-btn");
        submitBtn.setOnAction(e -> {
            City sel = cityBox.getValue();
            if (sel == null) {
                status.setText("Select a city");
                return;
            }
            try {
                double otp = Double.parseDouble(otpField.getText().trim());
                double subp = Double.parseDouble(subpField.getText().trim());
                controller.setPrices(sel.getId(), otp, subp);
            } catch (NumberFormatException ex) {
                status.setText("Invalid price values");
            }
        });

        controller.addListener("PRICES", MessageType.GET_CITIES, resp -> {
            if (resp.isSuccess()) {
                List<City> cities = resp.getDataAs();
                if (cities != null) {
                    cityBox.getItems().setAll(cities);
                }
            }
        });

        controller.addListener("PRICES", MessageType.SET_PRICES, resp -> {
            status.setText(resp.getMessage());
            if (resp.isSuccess()) {
                controller.requestPendingPrices();
            }
        });

        return new VBox(10, setTitle,
                new HBox(10, cityBox, otpField, subpField, submitBtn));
    }

    private VBox buildPendingSection() {
        Label pendTitle = new Label("Pending price approvals (company manager)");
        pendTitle.setStyle("-fx-font-weight: bold; -fx-font-size: 14px;");

        Label pendHelp = new Label(
                "Approve to publish the proposed one-time and subscription prices to customers. "
                        + "Deny to discard this proposal — the city keeps its current published prices.");
        pendHelp.setWrapText(true);
        pendHelp.setMaxWidth(640);
        pendHelp.getStyleClass().add("status-label");

        pendingCardsBox.setPadding(new Insets(4, 0, 4, 0));

        ScrollPane scroll = new ScrollPane(pendingCardsBox);
        scroll.setFitToWidth(true);
        scroll.setPrefHeight(320);
        scroll.setStyle("-fx-background-color: transparent; -fx-background: transparent;");

        Button refreshBtn = new Button("Refresh list");
        refreshBtn.getStyleClass().add("secondary-btn");
        refreshBtn.setOnAction(e -> controller.requestPendingPrices());

        return new VBox(10, pendTitle, pendHelp, scroll, refreshBtn);
    }

    private void renderPendingPrices(List<City> pendingCities) {
        pendingCardsBox.getChildren().clear();
        if (pendingCities == null || pendingCities.isEmpty()) {
            Label empty = new Label("No pending price approvals");
            empty.setStyle("-fx-text-fill: #64748b; -fx-font-style: italic;");
            pendingCardsBox.getChildren().add(empty);
            return;
        }
        for (City c : pendingCities) {
            VBox card = new VBox(8);
            card.setPadding(new Insets(12));
            card.setMaxWidth(Double.MAX_VALUE);
            card.setStyle("-fx-background-color: #fffbeb; -fx-background-radius: 10; "
                    + "-fx-border-color: #fbbf24; -fx-border-radius: 10;");

            Label name = new Label(c.getName());
            name.setStyle("-fx-font-weight: bold; -fx-font-size: 14px;");

            Label prices = new Label(String.format("Proposed — One-time: $%.2f  |  Subscription: $%.2f / month",
                    c.getOneTimePrice(), c.getSubscriptionPrice()));
            prices.setWrapText(true);
            prices.setStyle("-fx-font-size: 12px; -fx-text-fill: #92400e;");

            Button approveBtn = new Button("Approve");
            approveBtn.setStyle("-fx-background-color: #16a34a; -fx-text-fill: white; "
                    + "-fx-background-radius: 6; -fx-cursor: hand; -fx-font-size: 12px;");
            approveBtn.setOnAction(e -> controller.approvePrice(c.getId()));

            Button denyBtn = new Button("Deny");
            denyBtn.setStyle("-fx-background-color: #dc2626; -fx-text-fill: white; "
                    + "-fx-background-radius: 6; -fx-cursor: hand; -fx-font-size: 12px;");
            denyBtn.setOnAction(e -> controller.rejectPendingPrice(c.getId()));

            HBox actions = new HBox(10, approveBtn, denyBtn);
            actions.setAlignment(Pos.CENTER_LEFT);
            card.getChildren().addAll(name, prices, actions);
            pendingCardsBox.getChildren().add(card);
        }
    }

    private void registerListeners() {
        controller.addListener("PRICES", MessageType.GET_PENDING_PRICES, resp -> {
            if (resp.isSuccess()) {
                renderPendingPrices(resp.getDataAs());
            }
        });

        if (controller.isCompanyManager()) {
            controller.addListener("PRICES", MessageType.APPROVE_PRICE, resp -> {
                javafx.stage.Window w = pendingCardsBox.getScene() != null
                        ? pendingCardsBox.getScene().getWindow() : null;
                Toast.show(w, resp.getMessage(), resp.isSuccess());
                status.setText(resp.getMessage());
                if (resp.isSuccess()) {
                    controller.requestPendingPrices();
                }
            });

            controller.addListener("PRICES", MessageType.REJECT_PENDING_PRICE, resp -> {
                javafx.stage.Window w = pendingCardsBox.getScene() != null
                        ? pendingCardsBox.getScene().getWindow() : null;
                Toast.show(w, resp.getMessage(), resp.isSuccess());
                status.setText(resp.getMessage());
                if (resp.isSuccess()) {
                    controller.requestPendingPrices();
                }
            });
        }

        controller.setOnStatus("PRICES", status::setText);
    }
}
