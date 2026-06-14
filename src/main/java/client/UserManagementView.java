package client;

import common.InputValidation;
import common.MessageType;
import common.Purchase;
import common.UserDTO;
import javafx.geometry.Insets;
import javafx.scene.Parent;
import javafx.scene.control.*;
import javafx.scene.control.cell.PropertyValueFactory;
import javafx.scene.layout.*;

import java.util.List;

/**
 * Company manager: browse users in a table, edit customer fields, register new customers, and view a customer's purchase list.
 */
public class UserManagementView {

    private final Navigator nav;
    private final ClientController controller;

    public UserManagementView(Navigator nav, ClientController controller) {
        this.nav = nav;
        this.controller = controller;
    }

    @SuppressWarnings("unchecked")
    public Parent getRoot() {
        Label status = new Label();
        status.getStyleClass().add("status-label");

        // ══════════════ Users Table (left side) ══════════════

        TableView<UserDTO> table = new TableView<>();
        table.getStyleClass().add("pretty-table");
        table.setPlaceholder(new Label("No users loaded"));

        TableColumn<UserDTO, Integer> idCol = new TableColumn<>("ID");
        idCol.setCellValueFactory(new PropertyValueFactory<>("id"));
        idCol.setPrefWidth(50);

        TableColumn<UserDTO, String> usernameCol = new TableColumn<>("Username");
        usernameCol.setCellValueFactory(new PropertyValueFactory<>("username"));
        usernameCol.setPrefWidth(110);

        TableColumn<UserDTO, String> nameCol = new TableColumn<>("Name");
        nameCol.setCellValueFactory(new PropertyValueFactory<>("fullName"));
        nameCol.setPrefWidth(150);

        TableColumn<UserDTO, String> emailCol = new TableColumn<>("Email");
        emailCol.setCellValueFactory(new PropertyValueFactory<>("email"));
        emailCol.setPrefWidth(200);

        TableColumn<UserDTO, String> phoneCol = new TableColumn<>("Phone");
        phoneCol.setCellValueFactory(new PropertyValueFactory<>("phone"));
        phoneCol.setPrefWidth(110);

        TableColumn<UserDTO, String> roleCol = new TableColumn<>("Role");
        roleCol.setCellValueFactory(new PropertyValueFactory<>("role"));
        roleCol.setPrefWidth(150);

        TableColumn<UserDTO, String> empIdCol = new TableColumn<>("Employee ID");
        empIdCol.setCellValueFactory(new PropertyValueFactory<>("employeeId"));
        empIdCol.setPrefWidth(100);

        table.getColumns().addAll(idCol, usernameCol, nameCol, emailCol, phoneCol, roleCol, empIdCol);

        // ══════════════ Edit User Tab ══════════════

        Label editTitle = new Label("Edit User");
        editTitle.getStyleClass().add("title-label");

        TextField editFn = new TextField();    editFn.setPromptText("First Name");
        TextField editLn = new TextField();    editLn.setPromptText("Last Name");
        TextField editEmail = new TextField(); editEmail.setPromptText("Email");
        TextField editPhone = new TextField(); editPhone.setPromptText("Phone");
        ComboBox<String> editRole = new ComboBox<>();
        editRole.getItems().addAll("CUSTOMER", "CONTENT_EMPLOYEE", "CONTENT_MANAGER", "COMPANY_MANAGER");
        editRole.setPromptText("Role");
        editRole.setMaxWidth(Double.MAX_VALUE);

        Label editInfo = new Label("Select a user from the table to edit.");
        editInfo.setWrapText(true);
        editInfo.setStyle("-fx-text-fill: #666;");

        Button saveBtn = new Button("Save Changes");
        saveBtn.getStyleClass().add("primary-btn");
        saveBtn.setMaxWidth(Double.MAX_VALUE);
        saveBtn.setDisable(true);

        Button clearEditBtn = new Button("Clear Selection");
        clearEditBtn.getStyleClass().add("secondary-btn");
        clearEditBtn.setMaxWidth(Double.MAX_VALUE);

        Button viewPurchasesBtn = new Button("Customer purchases");
        viewPurchasesBtn.getStyleClass().add("secondary-btn");
        viewPurchasesBtn.setMaxWidth(Double.MAX_VALUE);
        viewPurchasesBtn.setVisible(false);
        viewPurchasesBtn.setManaged(false);

        final int[] selectedUserId = {-1};

        table.getSelectionModel().selectedItemProperty().addListener((obs, oldVal, user) -> {
            if (user == null) {
                saveBtn.setDisable(true);
                selectedUserId[0] = -1;
                editInfo.setText("Select a user from the table to edit.");
                viewPurchasesBtn.setVisible(false);
                viewPurchasesBtn.setManaged(false);
                editFn.setEditable(true);
                editLn.setEditable(true);
                editEmail.setEditable(true);
                editPhone.setEditable(true);
                editRole.setDisable(false);
                editRole.getItems().setAll("CUSTOMER", "CONTENT_EMPLOYEE", "CONTENT_MANAGER", "COMPANY_MANAGER");
                return;
            }
            selectedUserId[0] = user.getId();
            boolean isCust = user.getRole() != null && "CUSTOMER".equalsIgnoreCase(user.getRole().trim());
            editFn.setEditable(isCust);
            editLn.setEditable(isCust);
            editEmail.setEditable(isCust);
            editPhone.setEditable(isCust);
            editRole.setDisable(!isCust);
            if (isCust) {
                editRole.getItems().setAll("CUSTOMER");
                editRole.setValue("CUSTOMER");
            } else {
                editRole.getItems().setAll("CUSTOMER", "CONTENT_EMPLOYEE", "CONTENT_MANAGER", "COMPANY_MANAGER");
                editRole.setValue(user.getRole());
            }
            editFn.setText(user.getFirstName());
            editLn.setText(user.getLastName());
            editEmail.setText(user.getEmail());
            editPhone.setText(user.getPhone() != null ? user.getPhone() : "");
            saveBtn.setDisable(!isCust);
            if (!isCust) {
                editInfo.setText(
                        "Read-only — employee profiles and execution permissions are maintained outside GCM.\n"
                                + "Selected: " + user.getUsername() + " (" + user.getRole() + ")");
            } else {
                editInfo.setText("Editing customer: " + user.getUsername() + " (ID " + user.getId() + ")");
            }
            boolean showPurch = controller.isCompanyManager() && isCust;
            viewPurchasesBtn.setVisible(showPurch);
            viewPurchasesBtn.setManaged(showPurch);
        });

        viewPurchasesBtn.setOnAction(e -> {
            if (selectedUserId[0] < 0) return;
            controller.requestPurchaseHistoryForUser(selectedUserId[0]);
        });

        saveBtn.setOnAction(e -> {
            if (selectedUserId[0] < 0) return;
            String em = editEmail.getText().trim();
            String ph = editPhone.getText().trim();
            String emailErr = InputValidation.validateEmail(em);
            if (emailErr != null) {
                editInfo.setText(emailErr);
                return;
            }
            String phoneErr = InputValidation.validatePhone(ph, true);
            if (phoneErr != null) {
                editInfo.setText(phoneErr);
                return;
            }
            controller.updateUser(selectedUserId[0],
                    editFn.getText().trim(), editLn.getText().trim(),
                    em, ph, editRole.getValue());
        });

        clearEditBtn.setOnAction(e -> {
            table.getSelectionModel().clearSelection();
            editFn.clear(); editLn.clear(); editEmail.clear(); editPhone.clear();
            editRole.setValue(null);
            selectedUserId[0] = -1;
            saveBtn.setDisable(true);
            viewPurchasesBtn.setVisible(false);
            viewPurchasesBtn.setManaged(false);
            editInfo.setText("Select a user from the table to edit.");
        });

        VBox editForm = new VBox(8,
                editTitle, editInfo,
                new Label("First Name:"), editFn,
                new Label("Last Name:"), editLn,
                new Label("Email:"), editEmail,
                new Label("Phone:"), editPhone,
                new Label("Role:"), editRole,
                saveBtn, viewPurchasesBtn, clearEditBtn);
        editForm.setPadding(new Insets(12));

        ScrollPane editScroll = new ScrollPane(editForm);
        editScroll.setFitToWidth(true);

        Tab editTab = new Tab("Edit User", editScroll);
        editTab.setClosable(false);

        // ══════════════ Register customer Tab ══════════════

        Label addTitle = new Label("Register new customer");
        addTitle.getStyleClass().add("title-label");

        Label addRoleNote = new Label(
                "Role is CUSTOMER only. Staff accounts are provisioned in the external user-management system.");
        addRoleNote.setWrapText(true);
        addRoleNote.setStyle("-fx-text-fill: #666;");

        TextField addUsername = new TextField(); addUsername.setPromptText("Username");
        PasswordField addPassword = new PasswordField(); addPassword.setPromptText("Password");
        TextField addFn = new TextField();       addFn.setPromptText("First Name");
        TextField addLn = new TextField();       addLn.setPromptText("Last Name");
        TextField addEmail = new TextField();    addEmail.setPromptText("Email");
        TextField addPhone = new TextField();    addPhone.setPromptText("10-digit mobile phone");

        Button createBtn = new Button("Create customer");
        createBtn.getStyleClass().add("primary-btn");
        createBtn.setMaxWidth(Double.MAX_VALUE);

        Label addStatus = new Label();
        addStatus.getStyleClass().add("status-label");
        addStatus.setWrapText(true);

        createBtn.setOnAction(e -> {
            String un = addUsername.getText().trim();
            String pw = addPassword.getText();
            String fn = addFn.getText().trim();
            String ln = addLn.getText().trim();
            String em = addEmail.getText().trim();
            String ph = addPhone.getText().trim();

            if (un.isEmpty() || pw.isEmpty() || fn.isEmpty() || ln.isEmpty() || em.isEmpty() || ph.isEmpty()) {
                addStatus.setText("All fields are required, including a 10-digit phone number.");
                return;
            }
            String emailErr = InputValidation.validateEmail(em);
            if (emailErr != null) {
                addStatus.setText(emailErr);
                return;
            }
            String phoneErr = InputValidation.validatePhone(ph, true);
            if (phoneErr != null) {
                addStatus.setText(phoneErr);
                return;
            }

            controller.addUser(un, pw, fn, ln, em, ph, "CUSTOMER", null);
        });

        VBox addForm = new VBox(8,
                addTitle, addRoleNote, addStatus,
                new Label("Username:"), addUsername,
                new Label("Password:"), addPassword,
                new Label("First Name:"), addFn,
                new Label("Last Name:"), addLn,
                new Label("Email:"), addEmail,
                new Label("Phone:"), addPhone,
                createBtn);
        addForm.setPadding(new Insets(12));

        ScrollPane addScroll = new ScrollPane(addForm);
        addScroll.setFitToWidth(true);

        Tab addTab = new Tab("Register customer", addScroll);
        addTab.setClosable(false);

        // ══════════════ Right Panel (TabPane) ══════════════

        TabPane tabs = new TabPane(editTab, addTab);
        tabs.setMinWidth(300);
        tabs.setPrefWidth(320);

        // ══════════════ SplitPane Layout ══════════════

        SplitPane split = new SplitPane(table, tabs);
        split.setDividerPositions(0.65);
        split.setMinHeight(440);

        // ══════════════ Listeners ══════════════

        controller.addListener("USERS", MessageType.GET_ALL_USERS, resp -> {
            if (resp.isSuccess()) {
                List<UserDTO> users = resp.getDataAs();
                table.getItems().setAll(users);
                status.setText(users.size() + " users loaded");
            }
        });

        controller.addListener("USERS", MessageType.UPDATE_USER, resp -> {
            status.setText(resp.getMessage());
            if (resp.isSuccess()) {
                Toast.show(table.getScene().getWindow(), "User updated successfully", true);
                controller.requestAllUsers();
            }
        });

        controller.addListener("USERS", MessageType.GET_PURCHASE_HISTORY, resp -> {
            if (!controller.isCompanyManager()) return;
            if (!resp.isSuccess()) {
                Toast.show(table.getScene().getWindow(), resp.getMessage(), false);
                return;
            }
            List<Purchase> purchases = resp.getDataAs();
            ListView<String> lv = new ListView<>();
            for (Purchase p : purchases) {
                String exp = p.getExpiryDate() != null ? " exp " + p.getExpiryDate() : "";
                lv.getItems().add(String.format("%s | %s | %s | $%.2f | %s%s",
                        p.getCityName(), p.getPurchaseType(), p.getPurchaseDate(),
                        p.getPricePaid(), p.isActive() ? "ACTIVE" : "inactive", exp));
            }
            lv.setPrefHeight(Math.min(360, 28 + purchases.size() * 28));
            Dialog<Void> dlg = new Dialog<>();
            dlg.setTitle("Customer purchase history");
            dlg.getDialogPane().getButtonTypes().add(ButtonType.CLOSE);
            dlg.getDialogPane().setContent(lv);
            dlg.showAndWait();
        });

        controller.addListener("USERS", MessageType.ADD_USER, resp -> {
            addStatus.setText(resp.getMessage());
            if (resp.isSuccess()) {
                Toast.show(table.getScene().getWindow(), "User created successfully", true);
                addUsername.clear(); addPassword.clear();
                addFn.clear(); addLn.clear();
                addEmail.clear(); addPhone.clear();
                controller.requestAllUsers();
            }
        });

        controller.setOnStatus("USERS", status::setText);
        controller.requestAllUsers();

        // ══════════════ Root ══════════════

        Label heading = new Label("User Management");
        heading.getStyleClass().add("title-label");

        Label policy = new Label(
                "All users are loaded from the system database. Employee registration and execution permissions "
                        + "are handled by the separate corporate user-management system (not GCM); staff rows here "
                        + "are read-only. You can register new customers and update customer accounts.");
        policy.setWrapText(true);
        policy.setStyle("-fx-text-fill: #555;");

        VBox content = new VBox(12, heading, policy, status, split);
        content.setPadding(new Insets(24));

        return new BaseLayout(nav, controller, "Users", BaseLayout.wrapScrollable(content, true)).getRoot();
    }
}
