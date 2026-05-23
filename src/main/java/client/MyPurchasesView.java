package client;

import common.MessageType;
import common.Purchase;
import javafx.geometry.Insets;
import javafx.scene.Parent;
import javafx.scene.control.*;
import javafx.scene.layout.*;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.List;

/**
 * Lists the logged-in customer's purchases (one-time and subscriptions) as cards with renew/actions where allowed.
 */
public class MyPurchasesView {

    private final Navigator nav;
    private final ClientController controller;

    public MyPurchasesView(Navigator nav, ClientController controller) {
        this.nav = nav;
        this.controller = controller;
    }

    public Parent getRoot() {
        Label title = new Label("My Purchases");
        title.getStyleClass().add("title-label");

        Label status = new Label("Loading...");
        status.getStyleClass().add("status-label");

        TilePane purchasePane = new TilePane();
        purchasePane.setHgap(16); purchasePane.setVgap(16);
        purchasePane.setPadding(new Insets(8)); purchasePane.setPrefColumns(3);

        ScrollPane scroll = new ScrollPane(purchasePane);
        scroll.setFitToWidth(true);
        scroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        scroll.setMinHeight(280);

        controller.addListener("MY_PURCHASES", MessageType.GET_PURCHASE_HISTORY, resp -> {
            if (resp.isSuccess()) {
                List<Purchase> list = resp.getDataAs();
                List<Purchase> visible = controller.isCustomer()
                        ? list.stream().filter(Purchase::isCityApproved).toList()
                        : list;
                renderPurchases(purchasePane, visible);
                status.setText(visible.size() + " purchases");
            }
        });

        controller.addListener("MY_PURCHASES", MessageType.RENEW_SUBSCRIPTION, resp -> {
            if (resp.isSuccess()) {
                Toast.show(purchasePane.getScene().getWindow(), "Subscription renewed!", true);
            } else {
                Toast.show(purchasePane.getScene().getWindow(), resp.getMessage(), false);
            }
            controller.requestPurchaseHistory();
        });

        controller.addListener("MY_PURCHASES", MessageType.CANCEL_SUBSCRIPTION, resp -> {
            javafx.stage.Window w = purchasePane.getScene() != null ? purchasePane.getScene().getWindow() : null;
            Toast.show(w, resp.isSuccess() ? resp.getMessage() : resp.getMessage(), resp.isSuccess());
            controller.requestPurchaseHistory();
        });

        for (MessageType mt : new MessageType[]{
                MessageType.PURCHASE_ONE_TIME, MessageType.PURCHASE_SUBSCRIPTION}) {
            controller.addListener("MY_PURCHASES", mt, resp -> {
                if (resp.isSuccess()) controller.requestPurchaseHistory();
            });
        }

        controller.setOnStatus("MY_PURCHASES", status::setText);
        controller.requestPurchaseHistory();

        VBox content = new VBox(12, title, status, scroll);
        content.setPadding(new Insets(24));

        return new BaseLayout(nav, controller, "My Purchases", BaseLayout.wrapScrollable(content, false)).getRoot();
    }

    private void renderPurchases(TilePane pane, List<Purchase> purchases) {
        pane.getChildren().clear();
        for (Purchase p : purchases) {
            VBox card = new VBox(6);
            card.getStyleClass().add("map-card");
            card.setPadding(new Insets(14));
            card.setPrefSize(300, 200);

            Label cityName = new Label(p.getCityName());
            cityName.getStyleClass().add("city-title");

            Label type = new Label("Type: " + p.getPurchaseType());
            Label date = new Label("Purchased: " + p.getPurchaseDate());
            Label price = new Label(String.format("Paid: $%.2f", p.getPricePaid()));
            price.setStyle("-fx-text-fill: #2563eb;");

            String statusText = p.isActive()
                    ? (p.isCancelled() ? "ACTIVE (CANCELLED)" : "ACTIVE")
                    : "EXPIRED";
            Label statusLabel = new Label(statusText);
            statusLabel.setStyle(p.isActive() ? "-fx-text-fill: #16a34a; -fx-font-weight: bold;" :
                    "-fx-text-fill: #dc2626;");
            if (p.isActive() && p.isCancelled()) {
                statusLabel.setStyle("-fx-text-fill: #6b7280; -fx-font-weight: bold;");
            }

            card.getChildren().addAll(cityName, type, date, price, statusLabel);

            if ("SUBSCRIPTION".equals(p.getPurchaseType())) {
                Label expiry = new Label("Expires: " + p.getExpiryDate());
                card.getChildren().add(expiry);

                if (p.isActive() && p.getExpiryDate() != null) {
                    try {
                        LocalDate expiryDate = LocalDate.parse(p.getExpiryDate(),
                                DateTimeFormatter.ofPattern("yyyy-MM-dd"));
                        long daysLeft = ChronoUnit.DAYS.between(LocalDate.now(), expiryDate);
                        String timeText;
                        String timeColor;
                        if (daysLeft <= 3) {
                            timeText = daysLeft + " days left - Expiring soon!";
                            timeColor = "#dc2626";
                        } else if (daysLeft <= 14) {
                            timeText = daysLeft + " days remaining";
                            timeColor = "#d97706";
                        } else {
                            timeText = daysLeft + " days remaining";
                            timeColor = "#16a34a";
                        }
                        Label timeLeft = new Label(timeText);
                        timeLeft.setStyle("-fx-font-weight: bold; -fx-font-size: 12px; -fx-text-fill: " + timeColor + ";");
                        card.getChildren().add(timeLeft);
                    } catch (Exception ignored) {}
                }

                if (p.isCancelled()) {
                    Label cancelled = new Label("Cancelled — access until " + p.getExpiryDate());
                    cancelled.setStyle("-fx-text-fill: #6b7280; -fx-font-size: 12px;");
                    card.getChildren().add(cancelled);
                }

                if (p.isActive() && !p.isCancelled()) {
                    HBox actions = new HBox(8);
                    Button renewBtn = new Button("Renew (10% discount)");
                    renewBtn.getStyleClass().add("primary-btn");
                    renewBtn.setOnAction(e -> controller.renewSubscription(p.getId()));

                    Button cancelBtn = new Button("Cancel");
                    cancelBtn.getStyleClass().add("secondary-btn");
                    cancelBtn.setOnAction(e -> {
                        Alert confirm = new Alert(Alert.AlertType.CONFIRMATION);
                        confirm.setTitle("Cancel subscription");
                        confirm.setHeaderText("Cancel subscription for " + p.getCityName() + "?");
                        confirm.setContentText(
                                "You will keep access until " + p.getExpiryDate()
                                        + ". Renewal will not be available for this term.");
                        confirm.showAndWait().ifPresent(btn -> {
                            if (btn == ButtonType.OK) {
                                controller.cancelSubscription(p.getId());
                            }
                        });
                    });
                    actions.getChildren().addAll(renewBtn, cancelBtn);
                    card.getChildren().add(actions);
                }
            }

            if ("ONE_TIME".equals(p.getPurchaseType())) {
                Label ver = new Label("Version: " + p.getVersionAtPurchase());
                card.getChildren().add(ver);
            }

            pane.getChildren().add(card);
        }
    }
}
