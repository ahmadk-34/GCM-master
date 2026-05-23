package client;

import common.Notification;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Hyperlink;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TitledPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Top-of-app alerts: customers see individual strips; managers see grouped panels for
 * many pending version/price approvals so the home screen stays usable.
 */
public final class TopNotificationBanner {

    private static final int LIST_MAX_HEIGHT = 140;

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
                .filter(n -> shouldShowInBanner(n, controller))
                .toList();

        if (toShow.isEmpty()) {
            container.setVisible(false);
            container.setManaged(false);
            return;
        }

        container.setVisible(true);
        container.setManaged(true);

        if (controller.isCompanyManager() || controller.isContentManager()) {
            renderStaffAlerts(container, toShow, nav, controller);
        } else {
            for (Notification n : toShow) {
                container.getChildren().add(singleAlertRow(n, nav, controller));
            }
        }
    }

    private static void renderStaffAlerts(VBox container, List<Notification> toShow,
                                          Navigator nav, ClientController controller) {
        Map<String, List<Notification>> byType = new LinkedHashMap<>();
        for (Notification n : toShow) {
            byType.computeIfAbsent(n.getType(), k -> new ArrayList<>()).add(n);
        }

        List<Notification> prices = byType.getOrDefault("PENDING_PRICE_APPROVAL", List.of());
        if (!prices.isEmpty() && controller.isCompanyManager()) {
            container.getChildren().add(groupedPanel(
                    "Pending price approvals",
                    prices.size() + " cities need price approval",
                    "Review and approve list prices before they go live.",
                    prices,
                    "Approve prices",
                    () -> nav.showSetPrices(controller),
                    null,
                    nav,
                    controller));
        }

        List<Notification> versions = byType.getOrDefault("PENDING_VERSION_APPROVAL", List.of());
        if (!versions.isEmpty()) {
            long uniqueVersions = versions.stream()
                    .filter(n -> "VERSION".equals(n.getRefType()) && n.getRefId() != null)
                    .map(Notification::getRefId)
                    .distinct()
                    .count();
            String headline = uniqueVersions <= 1
                    ? versions.size() + " alert(s) for 1 version waiting for approval"
                    : versions.size() + " alert(s) for " + uniqueVersions + " versions waiting for approval";
            container.getChildren().add(groupedPanel(
                    "Pending version approvals",
                    headline,
                    "Open the approval queue or expand the list to review a specific city.",
                    versions,
                    "Version approval",
                    () -> nav.showVersionApproval(controller),
                    n -> {
                        if ("VERSION".equals(n.getRefType()) && n.getRefId() != null) {
                            nav.showVersionReview(controller, n.getRefId());
                        }
                    },
                    nav,
                    controller));
        }

        List<Notification> external = byType.getOrDefault("EXTERNAL_MAP_REVISION", List.of());
        if (external.size() == 1) {
            container.getChildren().add(singleAlertRow(external.get(0), nav, controller));
        } else if (external.size() > 1) {
            container.getChildren().add(groupedPanel(
                    "External map updates",
                    external.size() + " basemap updates from cartography",
                    "Editors should review map images and POI alignment.",
                    external,
                    null,
                    null,
                    null,
                    nav,
                    controller));
        }

        for (Map.Entry<String, List<Notification>> e : byType.entrySet()) {
            String type = e.getKey();
            if ("PENDING_PRICE_APPROVAL".equals(type) || "PENDING_VERSION_APPROVAL".equals(type)
                    || "EXTERNAL_MAP_REVISION".equals(type)) {
                continue;
            }
            for (Notification n : e.getValue()) {
                container.getChildren().add(singleAlertRow(n, nav, controller));
            }
        }
    }

    private static VBox groupedPanel(String panelTitle, String headline, String hint,
                                     List<Notification> items,
                                     String primaryActionLabel,
                                     Runnable primaryAction,
                                     java.util.function.Consumer<Notification> perItemReview,
                                     Navigator nav,
                                     ClientController controller) {
        VBox panel = new VBox(8);
        panel.getStyleClass().add("top-notification-group");
        panel.setPadding(new Insets(10, 14, 12, 14));

        Label title = new Label(panelTitle);
        title.getStyleClass().add("top-notification-group-title");

        Label head = new Label(headline);
        head.getStyleClass().add("top-notification-group-headline");
        head.setWrapText(true);

        Label sub = new Label(hint);
        sub.getStyleClass().add("top-notification-group-hint");
        sub.setWrapText(true);

        HBox actions = new HBox(10);
        actions.setAlignment(Pos.CENTER_LEFT);
        if (primaryActionLabel != null && primaryAction != null) {
            Button primary = new Button(primaryActionLabel);
            primary.getStyleClass().add("primary-btn");
            primary.setOnAction(e -> primaryAction.run());
            actions.getChildren().add(primary);
        }
        Button dismissAll = new Button("Dismiss all");
        dismissAll.getStyleClass().add("secondary-btn");
        dismissAll.setOnAction(e -> dismissAll(items, controller));
        actions.getChildren().add(dismissAll);
        HBox.setHgrow(actions, Priority.NEVER);

        VBox listBox = new VBox(4);
        for (Notification n : items) {
            listBox.getChildren().add(compactListRow(n, perItemReview, nav, controller));
        }

        ScrollPane scroll = new ScrollPane(listBox);
        scroll.setFitToWidth(true);
        scroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        scroll.setPrefViewportHeight(Math.min(LIST_MAX_HEIGHT, 28 * items.size()));
        scroll.setMaxHeight(LIST_MAX_HEIGHT);
        scroll.getStyleClass().add("top-notification-group-scroll");

        TitledPane expand = new TitledPane("Show details (" + items.size() + ")", scroll);
        expand.setExpanded(false);
        expand.getStyleClass().add("top-notification-group-expand");

        panel.getChildren().addAll(title, head, sub, actions, expand);
        return panel;
    }

    private static HBox compactListRow(Notification n,
                                       java.util.function.Consumer<Notification> perItemReview,
                                       Navigator nav,
                                       ClientController controller) {
        Label msg = new Label(n.getMessage());
        msg.getStyleClass().add("top-notification-group-item-text");
        msg.setWrapText(true);
        HBox.setHgrow(msg, Priority.ALWAYS);

        HBox right = new HBox(8);
        right.setAlignment(Pos.CENTER_RIGHT);
        if (perItemReview != null) {
            Hyperlink review = new Hyperlink("Review");
            review.getStyleClass().add("top-notification-link");
            review.setOnAction(e -> {
                perItemReview.accept(n);
                controller.requestNotifications();
            });
            right.getChildren().add(review);
        } else {
            Hyperlink link = actionLink(n, nav, controller);
            if (link != null) {
                right.getChildren().add(link);
            }
        }
        Button close = new Button("×");
        close.getStyleClass().add("top-notification-close");
        close.setMinSize(28, 28);
        close.setOnAction(e -> {
            controller.markNotificationRead(n.getId());
            controller.requestNotifications();
        });
        right.getChildren().add(close);

        HBox row = new HBox(10, msg, right);
        row.setAlignment(Pos.CENTER_LEFT);
        row.getStyleClass().add("top-notification-group-item");
        return row;
    }

    private static HBox singleAlertRow(Notification n, Navigator nav, ClientController controller) {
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
        Hyperlink action = actionLink(n, nav, controller);
        if (action != null) {
            right.getChildren().add(action);
        }
        right.getChildren().add(close);

        row.getChildren().addAll(msg, right);
        return row;
    }

    private static void dismissAll(List<Notification> items, ClientController controller) {
        List<Integer> ids = items.stream().map(Notification::getId).toList();
        controller.markNotificationsRead(ids);
    }

    public static void clear(VBox container) {
        Objects.requireNonNull(container).getChildren().clear();
        container.setVisible(false);
        container.setManaged(false);
    }

    private static boolean shouldShowInBanner(Notification n, ClientController controller) {
        String t = n.getType();
        if (controller.isCustomer()) {
            return "EXPIRY_REMINDER".equals(t)
                    || "NEW_VERSION".equals(t)
                    || "PRICE_CHANGE".equals(t);
        }
        if (controller.isCompanyManager()) {
            return "EXTERNAL_MAP_REVISION".equals(t)
                    || "PENDING_VERSION_APPROVAL".equals(t)
                    || "PENDING_PRICE_APPROVAL".equals(t);
        }
        if (controller.isContentManager()) {
            return "EXTERNAL_MAP_REVISION".equals(t)
                    || "PENDING_VERSION_APPROVAL".equals(t);
        }
        return "EXTERNAL_MAP_REVISION".equals(t);
    }

    private static Hyperlink actionLink(Notification n, Navigator nav, ClientController controller) {
        String type = n.getType();
        if ("EXPIRY_REMINDER".equals(type) && controller.isCustomer()) {
            Hyperlink go = new Hyperlink("My Purchases");
            go.getStyleClass().add("top-notification-link");
            go.setOnAction(ev -> {
                controller.markNotificationRead(n.getId());
                nav.showMyPurchases(controller);
                controller.requestNotifications();
            });
            return go;
        }
        if (("NEW_VERSION".equals(type) || "PRICE_CHANGE".equals(type))
                && "CITY".equals(n.getRefType()) && n.getRefId() != null) {
            int cityId = n.getRefId();
            Hyperlink go = new Hyperlink("View city");
            go.getStyleClass().add("top-notification-link");
            go.setOnAction(ev -> {
                controller.markNotificationRead(n.getId());
                controller.fetchCityAndGo(nav, cityId);
                controller.requestNotifications();
            });
            return go;
        }
        if ("PENDING_VERSION_APPROVAL".equals(type)
                && "VERSION".equals(n.getRefType()) && n.getRefId() != null
                && (controller.isContentManager() || controller.isCompanyManager())) {
            int versionId = n.getRefId();
            Hyperlink go = new Hyperlink("Review version");
            go.getStyleClass().add("top-notification-link");
            go.setOnAction(ev -> {
                controller.markNotificationRead(n.getId());
                nav.showVersionReview(controller, versionId);
                controller.requestNotifications();
            });
            return go;
        }
        if ("PENDING_PRICE_APPROVAL".equals(type) && controller.isCompanyManager()) {
            Hyperlink go = new Hyperlink("Approve prices");
            go.getStyleClass().add("top-notification-link");
            go.setOnAction(ev -> {
                controller.markNotificationRead(n.getId());
                nav.showSetPrices(controller);
                controller.requestNotifications();
            });
            return go;
        }
        return null;
    }
}
