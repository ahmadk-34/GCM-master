package client;

import common.Customer;
import common.InputValidation;
import common.MessageType;
import common.Purchase;
import javafx.geometry.Insets;
import javafx.scene.Parent;
import javafx.scene.control.*;
import javafx.scene.control.cell.PropertyValueFactory;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.VBox;

import java.util.List;

/**
 * Customer profile: editable personal fields and a table of past purchases (cities, types, amounts, active state).
 */
public class ProfileView {

    private final Navigator nav;
    private final ClientController controller;

    public ProfileView(Navigator nav, ClientController controller) {
        this.nav = nav;
        this.controller = controller;
    }

    public Parent getRoot() {
        Label title = new Label("My customer card");
        title.getStyleClass().add("title-label");

        Label intro = new Label(
                "Your account details and purchase history. Staff maintain a full customer card in the system.");
        intro.setWrapText(true);
        intro.getStyleClass().add("status-label");

        Label status = new Label();
        status.getStyleClass().add("status-label");

        Label userLabel = new Label();
        userLabel.getStyleClass().add("status-label");

        TextField fn = new TextField();
        TextField ln = new TextField();
        TextField email = new TextField();
        TextField phone = new TextField();
        TextArea payment = new TextArea();
        payment.setPromptText("Payment terms (e.g. card on file)");
        payment.setPrefRowCount(2);
        payment.setWrapText(true);

        Button save = new Button("Save changes");
        save.getStyleClass().add("primary-btn");

        GridPane grid = new GridPane();
        grid.setHgap(10);
        grid.setVgap(8);
        grid.addRow(0, new Label("First name:"), fn);
        grid.addRow(1, new Label("Last name:"), ln);
        grid.addRow(2, new Label("Email:"), email);
        grid.addRow(3, new Label("Mobile phone:"), phone);
        grid.addRow(4, new Label("Payment terms:"), payment);

        Label pwTitle = new Label("Change password");
        pwTitle.setStyle("-fx-font-weight: bold;");

        PasswordField currentPw = new PasswordField();
        currentPw.setPromptText("Current password");
        PasswordField newPw = new PasswordField();
        newPw.setPromptText("New password (min. 4 characters)");
        PasswordField confirmPw = new PasswordField();
        confirmPw.setPromptText("Confirm new password");

        Label pwStatus = new Label();
        pwStatus.setWrapText(true);
        pwStatus.setStyle("-fx-text-fill: #c0392b;");

        Button changePwBtn = new Button("Change password");
        changePwBtn.getStyleClass().add("secondary-btn");

        GridPane pwGrid = new GridPane();
        pwGrid.setHgap(10);
        pwGrid.setVgap(8);
        pwGrid.addRow(0, new Label("Current:"), currentPw);
        pwGrid.addRow(1, new Label("New:"), newPw);
        pwGrid.addRow(2, new Label("Confirm:"), confirmPw);

        changePwBtn.setOnAction(e -> {
            pwStatus.setText("");
            String cur = currentPw.getText();
            String nw = newPw.getText();
            String cf = confirmPw.getText();
            if (cur == null || cur.isBlank()) {
                pwStatus.setText("Enter your current password");
                return;
            }
            if (nw == null || nw.length() < 4) {
                pwStatus.setText("New password must be at least 4 characters");
                return;
            }
            if (!nw.equals(cf)) {
                pwStatus.setText("New password and confirmation do not match");
                return;
            }
            controller.changeMyPassword(cur, nw);
        });

        Label histTitle = new Label("Purchase history");
        histTitle.getStyleClass().add("title-label");

        TableView<Purchase> histTable = new TableView<>();
        histTable.setPlaceholder(new Label("No purchases yet"));
        histTable.getStyleClass().add("pretty-table");
        histTable.setPrefHeight(220);

        TableColumn<Purchase, String> cityCol = new TableColumn<>("City");
        cityCol.setCellValueFactory(new PropertyValueFactory<>("cityName"));
        cityCol.setPrefWidth(140);

        TableColumn<Purchase, String> typeCol = new TableColumn<>("Type");
        typeCol.setCellValueFactory(new PropertyValueFactory<>("purchaseType"));
        typeCol.setPrefWidth(110);

        TableColumn<Purchase, String> dateCol = new TableColumn<>("Purchase date");
        dateCol.setCellValueFactory(new PropertyValueFactory<>("purchaseDate"));
        dateCol.setPrefWidth(110);

        TableColumn<Purchase, String> expCol = new TableColumn<>("Expiry");
        expCol.setCellValueFactory(new PropertyValueFactory<>("expiryDate"));
        expCol.setPrefWidth(100);

        TableColumn<Purchase, Double> priceCol = new TableColumn<>("Price");
        priceCol.setCellValueFactory(new PropertyValueFactory<>("pricePaid"));
        priceCol.setPrefWidth(70);

        TableColumn<Purchase, Boolean> actCol = new TableColumn<>("Active");
        actCol.setCellValueFactory(new PropertyValueFactory<>("active"));
        actCol.setPrefWidth(60);

        histTable.getColumns().addAll(cityCol, typeCol, dateCol, expCol, priceCol, actCol);

        Runnable fill = () -> controller.requestMyProfile();

        save.setOnAction(e -> {
            String em = email.getText().trim();
            String ph = phone.getText().trim();
            String emailErr = InputValidation.validateEmail(em);
            if (emailErr != null) {
                status.setText(emailErr);
                return;
            }
            String phoneErr = InputValidation.validatePhone(ph, true);
            if (phoneErr != null) {
                status.setText(phoneErr);
                return;
            }
            controller.updateMyProfile(
                    fn.getText().trim(), ln.getText().trim(),
                    em, ph, payment.getText().trim());
        });

        controller.addListener("PROFILE", MessageType.GET_MY_PROFILE, resp -> {
            if (resp.isSuccess()) {
                Customer c = resp.getDataAs();
                if (c == null) {
                    return;
                }
                userLabel.setText("Username: " + c.getUsername() + "  |  Member since " + c.getRegistrationDate());
                fn.setText(c.getFirstName());
                ln.setText(c.getLastName());
                email.setText(c.getEmail());
                phone.setText(c.getPhone() != null ? c.getPhone() : "");
                payment.setText(c.getPaymentTerms() != null ? c.getPaymentTerms() : "");
                status.setText("Customer card loaded");
                controller.requestPurchaseHistory();
            } else {
                status.setText(resp.getMessage());
            }
        });

        controller.addListener("PROFILE", MessageType.GET_PURCHASE_HISTORY, resp -> {
            if (!resp.isSuccess()) {
                histTable.getItems().clear();
                return;
            }
            List<Purchase> list = resp.getDataAs();
            List<Purchase> visible = list.stream().filter(Purchase::isCityApproved).toList();
            histTable.getItems().setAll(visible);
        });

        controller.addListener("PROFILE", MessageType.UPDATE_MY_PROFILE, resp -> {
            if (resp.isSuccess()) {
                Toast.show(save.getScene() != null ? save.getScene().getWindow() : null,
                        resp.getMessage(), true);
                status.setText("Saved");
                fill.run();
            } else {
                status.setText(resp.getMessage());
            }
        });

        controller.addListener("PROFILE", MessageType.CHANGE_MY_PASSWORD, resp -> {
            if (resp.isSuccess()) {
                Toast.show(changePwBtn.getScene() != null ? changePwBtn.getScene().getWindow() : null,
                        resp.getMessage(), true);
                pwStatus.setText("");
                status.setText("Password updated");
                currentPw.clear();
                newPw.clear();
                confirmPw.clear();
            } else {
                pwStatus.setText(resp.getMessage());
            }
        });

        controller.setOnStatus("PROFILE", status::setText);
        fill.run();

        Separator sep = new Separator();

        Separator sepPw = new Separator();

        VBox content = new VBox(16, title, intro, userLabel, status, grid, save,
                sepPw, pwTitle, pwGrid, changePwBtn, pwStatus,
                sep, histTitle, histTable);
        content.setPadding(new Insets(24));
        content.setFillWidth(true);

        ScrollPane scroll = new ScrollPane(content);
        scroll.setFitToWidth(true);
        // Let content use its preferred height so a vertical scrollbar appears when it exceeds the window.
        scroll.setFitToHeight(false);
        scroll.setPannable(true);
        scroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.AS_NEEDED);
        scroll.setVbarPolicy(ScrollPane.ScrollBarPolicy.AS_NEEDED);
        scroll.setStyle("-fx-background-color: transparent; -fx-background: transparent;");

        return new BaseLayout(nav, controller, "Profile", scroll).getRoot();
    }
}
