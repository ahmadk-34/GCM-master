package client;

import common.MessageType;
import javafx.animation.Animation;
import javafx.animation.KeyFrame;
import javafx.animation.Timeline;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Parent;
import javafx.scene.control.*;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.util.Duration;

/**
 * Username/password login and link to registration; on success the server returns session info held by {@link ClientController}.
 */
public class LoginView {

    private final Navigator nav;
    private final ClientController controller;

    public LoginView(Navigator nav, ClientController controller) {
        this.nav = nav;
        this.controller = controller;
    }

    public Parent getRoot() {
        Label title = new Label("GCM - Global City Map");
        title.getStyleClass().add("title-label");
        title.setStyle("-fx-font-size: 24px;");

        Label subtitle = new Label(
                "Log in for purchases, downloads, and staff tools. Browsing and searching the catalog does not require an account.");
        subtitle.setWrapText(true);
        subtitle.setMaxWidth(480);
        subtitle.getStyleClass().add("status-label");

        Label errorLabel = new Label();
        errorLabel.setStyle("-fx-text-fill: red;");

        Label statusLabel = new Label();
        statusLabel.getStyleClass().add("status-label");

        TextField emailField = new TextField();
        emailField.setPromptText("Email or Username");
        emailField.setMaxWidth(400);

        PasswordField passwordField = new PasswordField();
        passwordField.setPromptText("Password");
        passwordField.setMaxWidth(400);

        Button loginBtn = new Button("Login");
        loginBtn.getStyleClass().add("primary-btn");
        loginBtn.setMaxWidth(400);
        loginBtn.setDefaultButton(true);

        Button registerBtn = new Button("Register as Customer");
        registerBtn.getStyleClass().add("secondary-btn");
        registerBtn.setMaxWidth(400);

        Button browseBtn = new Button("Browse Catalog (no login needed)");
        browseBtn.getStyleClass().add("icon-btn");
        browseBtn.setMaxWidth(400);

        loginBtn.setOnAction(e -> {
            errorLabel.setText("");
            if (!controller.isSocketConnected()) {
                errorLabel.setText("Still connecting to the server — wait a moment and try again.");
                return;
            }
            String email = emailField.getText().trim();
            String pass = passwordField.getText();
            if (email.isBlank() || pass.isBlank()) {
                errorLabel.setText("Please enter email/username and password");
                return;
            }
            controller.login(email, pass);
        });

        // Socket is opened in a background thread; avoid sending LOGIN before connect completes.
        if (!controller.isSocketConnected()) {
            loginBtn.setDisable(true);
            statusLabel.setText("Connecting to server…");
            Timeline waitConnect = new Timeline(new KeyFrame(Duration.millis(250), ev -> {
                if (controller.isSocketConnected()) {
                    loginBtn.setDisable(false);
                    statusLabel.setText("");
                    ((Timeline) ev.getSource()).stop();
                }
            }));
            waitConnect.setCycleCount(Animation.INDEFINITE);
            waitConnect.play();
        }

        registerBtn.setOnAction(e -> nav.showRegistration(controller));
        browseBtn.setOnAction(e -> nav.showCatalog(controller));

        // Listen for login errors
        controller.addListener("LOGIN", MessageType.LOGIN, resp -> {
            if (!resp.isSuccess()) {
                errorLabel.setText(resp.getMessage());
            }
            // Success is handled in ClientController (navigates to Home)
        });
        controller.setOnStatus("LOGIN", statusLabel::setText);

        VBox form = new VBox(12);
        form.setAlignment(Pos.CENTER);
        form.setPadding(new Insets(24));
        form.getChildren().addAll(
                title, subtitle, statusLabel,
                new Label("Email or Username"), emailField,
                new Label("Password"), passwordField,
                loginBtn, errorLabel,
                new Separator(),
                registerBtn, browseBtn
        );

        StackPane root = new StackPane(form);
        root.setAlignment(Pos.CENTER);
        root.setPadding(new Insets(40));
        root.setStyle("-fx-background-color: #f5f6fa;");
        return root;
    }
}
