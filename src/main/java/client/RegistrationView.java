package client;

import common.InputValidation;
import common.MessageType;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Parent;
import javafx.scene.control.*;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;

/**
 * New customer self-registration form; submits credentials and profile fields to the server.
 */
public class RegistrationView {

    private final Navigator nav;
    private final ClientController controller;

    public RegistrationView(Navigator nav, ClientController controller) {
        this.nav = nav;
        this.controller = controller;
    }

    public Parent getRoot() {
        Label title = new Label("Customer Registration");
        title.getStyleClass().add("title-label");

        Label status = new Label();
        status.getStyleClass().add("status-label");

        Label errorLabel = new Label();
        errorLabel.setStyle("-fx-text-fill: red;");

        TextField usernameField = new TextField(); usernameField.setPromptText("Username"); usernameField.setMaxWidth(400);
        PasswordField passField = new PasswordField(); passField.setPromptText("Password"); passField.setMaxWidth(400);
        PasswordField confirmField = new PasswordField(); confirmField.setPromptText("Confirm Password"); confirmField.setMaxWidth(400);
        TextField firstNameField = new TextField(); firstNameField.setPromptText("First Name"); firstNameField.setMaxWidth(400);
        TextField lastNameField = new TextField(); lastNameField.setPromptText("Last Name"); lastNameField.setMaxWidth(400);
        TextField emailField = new TextField(); emailField.setPromptText("Email"); emailField.setMaxWidth(400);
        TextField phoneField = new TextField(); phoneField.setPromptText("10-digit phone number"); phoneField.setMaxWidth(400);
        TextField paymentField = new TextField();
        paymentField.setPromptText("e.g. Credit card, company invoice, prepaid");
        paymentField.setMaxWidth(400);

        Button registerBtn = new Button("Register");
        registerBtn.getStyleClass().add("primary-btn");
        registerBtn.setMaxWidth(400);

        Button backToLogin = new Button("Back to Login");
        backToLogin.getStyleClass().add("secondary-btn");
        backToLogin.setMaxWidth(400);
        backToLogin.setOnAction(e -> nav.showLogin(controller));

        registerBtn.setOnAction(e -> {
            errorLabel.setText("");
            if (!controller.isSocketConnected()) {
                errorLabel.setText("Not connected to the server. Go back to Login and click Retry connection.");
                return;
            }
            String username = usernameField.getText().trim();
            String pass = passField.getText();
            String confirm = confirmField.getText();
            String firstName = firstNameField.getText().trim();
            String lastName = lastNameField.getText().trim();
            String email = emailField.getText().trim();
            String phone = phoneField.getText().trim();
            String payment = paymentField.getText().trim();

            if (username.isBlank() || pass.isBlank() || firstName.isBlank() ||
                    lastName.isBlank() || email.isBlank() || phone.isBlank() || payment.isBlank()) {
                errorLabel.setText("Please fill all required fields");
                return;
            }
            if (!pass.equals(confirm)) {
                errorLabel.setText("Passwords do not match");
                return;
            }
            String emailErr = InputValidation.validateEmail(email);
            if (emailErr != null) {
                errorLabel.setText(emailErr);
                return;
            }
            String phoneErr = InputValidation.validatePhone(phone, true);
            if (phoneErr != null) {
                errorLabel.setText(phoneErr);
                return;
            }

            controller.register(username, pass, firstName, lastName, email, phone, payment);
        });

        controller.addListener("REGISTER", MessageType.REGISTER_CUSTOMER, resp -> {
            if (resp.isSuccess()) {
                status.setText("Registration successful! Please login.");
                // Auto-navigate to login after short delay
                nav.showLogin(controller);
            } else {
                errorLabel.setText(resp.getMessage());
            }
        });

        controller.setOnStatus("REGISTER", status::setText);

        VBox form = new VBox(10, title, status,
                new Label("Username *"), usernameField,
                new Label("Password *"), passField,
                new Label("Confirm Password *"), confirmField,
                new Label("First Name *"), firstNameField,
                new Label("Last Name *"), lastNameField,
                new Label("Email *"), emailField,
                new Label("Phone *"), phoneField,
                new Label("Payment terms *"), paymentField,
                registerBtn, errorLabel,
                new Separator(), backToLogin);
        form.setAlignment(Pos.CENTER);
        form.setPadding(new Insets(24));

        ScrollPane scroll = new ScrollPane(form);
        scroll.setFitToWidth(true);

        StackPane root = new StackPane(scroll);
        root.setStyle("-fx-background-color: #f5f6fa;");
        return root;
    }
}
