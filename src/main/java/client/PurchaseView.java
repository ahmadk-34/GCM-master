package client;

import common.City;
import common.MessageType;
import common.Purchase;
import javafx.geometry.Insets;
import javafx.scene.Parent;
import javafx.scene.control.*;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;

import java.util.List;

/**
 * Customer purchase options: one-time or subscription.
 * Checks existing access and adjusts UI accordingly.
 */
public class PurchaseView {

    private final Navigator nav;
    private final ClientController controller;
    private final City city;

    public PurchaseView(Navigator nav, ClientController controller, City city) {
        this.nav = nav;
        this.controller = controller;
        this.city = city;
    }

    public Parent getRoot() {
        Label title = new Label("Purchase: " + city.getName());
        title.getStyleClass().add("title-label");

        Label status = new Label();
        status.getStyleClass().add("status-label");

        Label info = new Label(String.format(
                "Maps: %d  |  POIs: %d  |  Tours: %d\n" +
                "Version: %d  |  One-time price: $%.2f  |  Subscription: $%.2f/month",
                city.getMapCount(), city.getPoiCount(), city.getTourCount(),
                city.getVersion(), city.getOneTimePrice(), city.getSubscriptionPrice()));
        info.setWrapText(true);

        Label tourNote = new Label(
                "You do not buy tours separately: guided tours on the city page are included with "
                        + "either a one-time purchase or an active subscription.");
        tourNote.setWrapText(true);
        tourNote.setStyle("-fx-font-size: 12px; -fx-text-fill: #475569;");

        // ── One-time purchase ──
        Label otTitle = new Label("One-Time Purchase");
        otTitle.setStyle("-fx-font-size: 16px; -fx-font-weight: bold;");
        Label otDesc = new Label(String.format(
                "One-time purchase (5.1): $%.2f for access to this city’s maps, POIs, and guided tours while active. "
                        + "Catalog version %d is recorded at purchase. "
                        + "Download limits: one archive and one visit-list per map (not unlimited). "
                        + "Former subscribers (expired sub for this city) get 10%% off this price.",
                city.getOneTimePrice(), city.getVersion()));
        otDesc.setWrapText(true);

        Button buyOnce = new Button(String.format("Buy One-Time ($%.2f)", city.getOneTimePrice()));
        buyOnce.getStyleClass().add("primary-btn");
        buyOnce.setOnAction(e -> controller.purchaseOneTime(city.getId()));

        // ── Subscription purchase ──
        Label subTitle = new Label("Subscription Purchase");
        subTitle.setStyle("-fx-font-size: 16px; -fx-font-weight: bold;");
        Label subDesc = new Label(String.format(
                "Subscription (5.2): 1–6 months at $%.2f/month. "
                        + "View all city maps, POIs, and guided tours; unlimited archive and visit-list downloads for the term; "
                        + "receive map updates published while subscribed.\n"
                        + "Three days before expiry you get an in-app reminder at the top of the screen; "
                        + "renewal is 10%% off for the same period length.",
                city.getSubscriptionPrice()));
        subDesc.setWrapText(true);

        Spinner<Integer> monthSpinner = new Spinner<>(1, 6, 1);
        monthSpinner.setMaxWidth(100);

        Label totalLabel = new Label(String.format("Total: $%.2f", city.getSubscriptionPrice()));
        monthSpinner.valueProperty().addListener((obs, o, n) ->
                totalLabel.setText(String.format("Total: $%.2f", city.getSubscriptionPrice() * n)));

        Button buySub = new Button("Subscribe");
        buySub.getStyleClass().add("primary-btn");
        buySub.setOnAction(e -> controller.purchaseSubscription(city.getId(), monthSpinner.getValue()));

        HBox subRow = new HBox(10, new Label("Months:"), monthSpinner, totalLabel, buySub);

        Label subExpiryLabel = new Label();
        subExpiryLabel.setStyle("-fx-text-fill: #2563eb; -fx-font-style: italic;");
        subExpiryLabel.setVisible(false);
        subExpiryLabel.setManaged(false);

        // ── Check existing access ──
        controller.addListener("PURCHASE", MessageType.CHECK_ACCESS, resp -> {
            if (resp.isSuccess()) {
                Boolean hasAccess = resp.getDataAs();
                if (Boolean.TRUE.equals(hasAccess)) {
                    buyOnce.setDisable(true);
                    buyOnce.setText("Already Purchased");
                }
            }
        });

        controller.addListener("PURCHASE", MessageType.GET_PURCHASE_HISTORY, resp -> {
            if (!controller.isCustomer()) return;
            if (resp.isSuccess()) {
                List<Purchase> purchases = resp.getDataAs();
                for (Purchase p : purchases) {
                    if (p.getCityId() == city.getId()) {
                        if ("ONE_TIME".equals(p.getPurchaseType()) && p.isActive()) {
                            buyOnce.setDisable(true);
                            buyOnce.setText("Already Purchased");
                        }
                        if ("SUBSCRIPTION".equals(p.getPurchaseType()) && p.isActive()) {
                            subExpiryLabel.setVisible(true);
                            subExpiryLabel.setManaged(true);
                            if (p.isCancelled()) {
                                subExpiryLabel.setText(
                                        "Subscription active until " + p.getExpiryDate()
                                                + " (cancelled — you can buy a new subscription after it expires)");
                                buySub.setDisable(true);
                                buySub.setText("Subscription cancelled");
                            } else {
                                subExpiryLabel.setText("Active subscription expires: " + p.getExpiryDate());
                                buySub.setText("Renew (10% discount)");
                                buySub.setOnAction(e -> controller.renewSubscription(p.getId()));
                            }
                        }
                    }
                }
            }
        });

        // ── Purchase response listeners ──
        controller.addListener("PURCHASE", MessageType.PURCHASE_ONE_TIME, resp -> {
            if (resp.isSuccess()) {
                javafx.stage.Window w = buyOnce.getScene() != null ? buyOnce.getScene().getWindow() : null;
                nav.back();
                Toast.show(w, resp.getMessage(), true);
            } else {
                status.setText(resp.getMessage());
            }
        });

        controller.addListener("PURCHASE", MessageType.PURCHASE_SUBSCRIPTION, resp -> {
            if (resp.isSuccess()) {
                javafx.stage.Window w = buySub.getScene() != null ? buySub.getScene().getWindow() : null;
                nav.back();
                Toast.show(w, "Subscription activated!", true);
            } else {
                status.setText(resp.getMessage());
            }
        });

        controller.addListener("PURCHASE", MessageType.RENEW_SUBSCRIPTION, resp -> {
            if (resp.isSuccess()) {
                javafx.stage.Window w = buySub.getScene() != null ? buySub.getScene().getWindow() : null;
                nav.back();
                Toast.show(w, "Subscription renewed!", true);
            } else {
                status.setText(resp.getMessage());
            }
        });

        controller.setOnStatus("PURCHASE", status::setText);

        controller.checkAccess(city.getId());
        controller.requestPurchaseHistory();

        VBox content = new VBox(16, title, status, info, tourNote,
                new Separator(),
                otTitle, otDesc, buyOnce,
                new Separator(),
                subTitle, subDesc, subExpiryLabel, subRow);
        content.setPadding(new Insets(24));

        return new BaseLayout(nav, controller, "Purchase", BaseLayout.wrapScrollable(content, false)).getRoot();
    }
}
