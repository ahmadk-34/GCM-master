package client;

import common.Notification;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Hyperlink;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

import java.util.List;
import java.util.Objects;

/**
 * Full-width strips at the top of the app: important unread notifications stay until dismissed (×).
 * Types: subscription expiry reminder, new city map version (per product rules).
 */
public final class TopNotificationBanner {

    private TopNotificationBanner() {}

    public static void render(VBox container, List<Notification> all, Navigator nav, ClientController controller) {
        container.getChildren().clear();
        if (all == null || !controller.isLoggedIn()) {
            container.setVisible(false);
            container.setManaged(false);
            return;
        }

        List<Notification> toShow = all.stream()
                .filter(n -> !n.isRead())
                .filter(n -> {
                    String t = n.getType();
                    if (controller.isCustomer()) {
                        return "EXPIRY_REMINDER".equals(t) || "NEW_VERSION".equals(t);
                    }
                    return "EXTERNAL_MAP_REVISION".equals(t);
                })
                .toList();

        if (toShow.isEmpty()) {
            container.setVisible(false);
            container.setManaged(false);
            return;
        }

        container.setVisible(true);
        container.setManaged(true);

        for (Notification n : toShow) {
            HBox row = new HBox(12);
            row.setPadding(new Insets(10, 14, 10, 14));
            row.setAlignment(Pos.CENTER_LEFT);
            row.getStyleClass().add("top-notification-bar");

            Label msg = new Label(n.getMessage());
            msg.setWrapText(true);
            msg.setMaxWidth(Double.MAX_VALUE);
            msg.getStyleClass().add("top-notification-text");
            HBox.setHgrow(msg, Priority.ALWAYS);

            Button close = new Button("×");
            close.setMinSize(32, 32);
            close.getStyleClass().add("top-notification-close");
            close.setOnAction(e -> {
                controller.markNotificationRead(n.getId());
                controller.requestNotifications();
            });

            HBox right = new HBox(8);
            right.setAlignment(Pos.CENTER_RIGHT);
            if ("NEW_VERSION".equals(n.getType()) && "CITY".equals(n.getRefType()) && n.getRefId() != null) {
                int cityId = n.getRefId();
                Hyperlink go = new Hyperlink("View city");
                go.getStyleClass().add("top-notification-link");
                go.setOnAction(ev -> {
                    controller.markNotificationRead(n.getId());
                    controller.fetchCityAndGo(nav, cityId);
                    controller.requestNotifications();
                });
                right.getChildren().add(go);
            }
            right.getChildren().add(close);

            row.getChildren().addAll(msg, right);
            container.getChildren().add(row);
        }
    }

    public static void clear(VBox container) {
        Objects.requireNonNull(container).getChildren().clear();
        container.setVisible(false);
        container.setManaged(false);
    }
}
