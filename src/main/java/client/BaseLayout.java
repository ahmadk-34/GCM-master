package client;

import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Parent;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.layout.*;
import javafx.scene.text.Font;

/**
 * Shared layout wrapper: top bar (back, home, role-based menus, logout) + content area.
 */
public class BaseLayout {

    private final BorderPane root = new BorderPane();

    public BaseLayout(Navigator nav, ClientController controller, String title, Parent content) {
        root.setPadding(new Insets(12));
        root.setMinSize(0, 0);
        if (content instanceof Region r) r.setMinSize(0, 0);

        Label titleLabel = new Label(title);
        titleLabel.setFont(Font.font(16));
        titleLabel.getStyleClass().add("title-label");

        Button backBtn = new Button("\u2190 Back");
        backBtn.getStyleClass().add("icon-btn");
        backBtn.setOnAction(e -> {
            if (nav.canGoBack()) nav.back();
            else if (controller.isLoggedIn()) nav.showHome(controller);
            else nav.showLogin(controller);
        });

        Button homeBtn = new Button("Home");
        homeBtn.getStyleClass().add("secondary-btn");
        homeBtn.setOnAction(e -> nav.showHome(controller));

        Button logoutBtn = new Button("Logout");
        logoutBtn.getStyleClass().add("secondary-btn");
        logoutBtn.setOnAction(e -> controller.logout());

        HBox left = new HBox(10, backBtn, titleLabel);
        HBox right = new HBox(10);

        // ── Role-based navigation buttons ──
        if (controller.isLoggedIn()) {
            if (controller.isCustomer()) {
                Button myPurchases = new Button("My Purchases");
                myPurchases.getStyleClass().add("icon-btn");
                myPurchases.setOnAction(e -> nav.showMyPurchases(controller));

                Button myProfile = new Button("My Profile");
                myProfile.getStyleClass().add("icon-btn");
                myProfile.setOnAction(e -> nav.showMyProfile(controller));

                Button support = new Button("Support");
                support.getStyleClass().add("icon-btn");
                support.setOnAction(e -> nav.showCustomerService(controller));

                right.getChildren().addAll(myPurchases, myProfile, support);
            }

            if (controller.isContentEmployee() || controller.isContentManager()) {
                Button categories = new Button("Categories");
                categories.getStyleClass().add("icon-btn");
                categories.setOnAction(e -> nav.showManageCategories(controller));
                right.getChildren().add(categories);
            }

            if (controller.isContentManager()) {
                Button versions = new Button("Versions");
                versions.getStyleClass().add("icon-btn");
                versions.setOnAction(e -> nav.showVersionApproval(controller));

                Button prices = new Button("Set Prices");
                prices.getStyleClass().add("icon-btn");
                prices.setOnAction(e -> nav.showSetPrices(controller));

                right.getChildren().addAll(versions, prices);
            }

            if (controller.isEmployee()) {
                Button inbox = new Button("Service Inbox");
                inbox.getStyleClass().add("icon-btn");
                inbox.setOnAction(e -> nav.showServiceInbox(controller));
                right.getChildren().add(inbox);
            }

            if (controller.isCompanyManager()) {
                Button dashboard = new Button("Dashboard");
                dashboard.getStyleClass().add("icon-btn");
                dashboard.setOnAction(e -> nav.showDashboard(controller));

                Button users = new Button("Users");
                users.getStyleClass().add("icon-btn");
                users.setOnAction(e -> nav.showUserManagement(controller));

                right.getChildren().addAll(dashboard, users);
            }

            if (controller.isManager()) {
                Button reports = new Button("Reports");
                reports.getStyleClass().add("icon-btn");
                reports.setOnAction(e -> nav.showCityReport(controller, null));
                right.getChildren().add(reports);
            }
        }

        right.getChildren().addAll(homeBtn, logoutBtn);

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);

        HBox topBar = new HBox(10, left, spacer, right);
        topBar.getStyleClass().add("topbar");

        root.setTop(topBar);
        root.setCenter(content);

        if (controller.isLoggedIn()) {
            Label footer = new Label(controller.getCurrentUsername() + " · "
                    + controller.getDisplayRole() + " · Server "
                    + controller.getServerEndpoint());
            footer.getStyleClass().add("session-footer");
            footer.setMaxWidth(Double.MAX_VALUE);
            BorderPane.setAlignment(footer, Pos.CENTER);
            root.setBottom(footer);
        }
    }

    /**
     * Page-level scroll when content is taller (and optionally wider) than the window center area.
     *
     * @param horizontalBar {@code true} for editors or tables that may exceed viewport width; {@code false} for typical forms.
     */
    public static ScrollPane wrapScrollable(Parent content, boolean horizontalBar) {
        ScrollPane sp = new ScrollPane(content);
        sp.setFitToWidth(true);
        if (content instanceof Region r) {
            r.setMinSize(0, 0);
        }
        sp.setHbarPolicy(horizontalBar ? ScrollPane.ScrollBarPolicy.AS_NEEDED : ScrollPane.ScrollBarPolicy.NEVER);
        sp.setVbarPolicy(ScrollPane.ScrollBarPolicy.AS_NEEDED);
        sp.setStyle("-fx-background-color: transparent; -fx-background: transparent;");
        return sp;
    }

    public Parent getRoot() { return root; }
}
