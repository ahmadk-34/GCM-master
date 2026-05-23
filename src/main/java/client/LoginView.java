package client;

import common.MessageType;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Parent;
import javafx.scene.control.*;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;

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

        Label connectionChip = new Label();
        connectionChip.getStyleClass().add("connection-chip");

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

        Button retryBtn = new Button("Retry connection");
        retryBtn.getStyleClass().add("secondary-btn");
        retryBtn.setMaxWidth(400);
        retryBtn.setVisible(false);
        retryBtn.setManaged(false);

        Runnable refreshConnectionUi = () -> {
            ClientController.ConnectionPhase phase = controller.getConnectionPhase();
            if (phase == ClientController.ConnectionPhase.CONNECTED || controller.isSocketConnected()) {
                loginBtn.setDisable(false);
                retryBtn.setVisible(false);
                retryBtn.setManaged(false);
                statusLabel.setText("");
                connectionChip.setText("● Connected to " + controller.getServerEndpoint());
                connectionChip.getStyleClass().setAll("connection-chip", "connection-chip-on");
                return;
            }
            loginBtn.setDisable(true);
            if (phase == ClientController.ConnectionPhase.CONNECTING) {
                retryBtn.setVisible(false);
                retryBtn.setManaged(false);
                statusLabel.setText("Connecting to server…");
                connectionChip.setText("… Connecting to " + controller.getServerEndpoint());
                connectionChip.getStyleClass().setAll("connection-chip", "connection-chip-wait");
            } else {
                retryBtn.setVisible(true);
                retryBtn.setManaged(true);
                String err = controller.getLastConnectionError();
                statusLabel.setText(err != null && !err.isBlank()
                        ? "Cannot reach server: " + err
                        : "Not connected to server. Start the GCM server, then click Retry connection.");
                connectionChip.setText("○ Server offline — start ./scripts/run-server.sh");
                connectionChip.getStyleClass().setAll("connection-chip", "connection-chip-off");
            }
        };

        retryBtn.setOnAction(e -> {
            errorLabel.setText("");
            controller.retryConnection();
            refreshConnectionUi.run();
        });

        controller.setConnectionPhaseListener(phase -> refreshConnectionUi.run());
        refreshConnectionUi.run();

        loginBtn.setOnAction(e -> {
            errorLabel.setText("");
            if (!controller.isSocketConnected()) {
                errorLabel.setText("Not connected — click Retry connection after the server is running.");
                refreshConnectionUi.run();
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
                title, subtitle, connectionChip, statusLabel,
                new Label("Email or Username"), emailField,
                new Label("Password"), passwordField,
                loginBtn, retryBtn, errorLabel,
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
