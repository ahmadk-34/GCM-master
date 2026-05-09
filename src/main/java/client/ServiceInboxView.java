package client;

import common.CustomerRequestDTO;
import common.MessageType;
import javafx.geometry.Insets;
import javafx.scene.Parent;
import javafx.scene.control.*;
import javafx.scene.layout.*;

import java.util.ArrayList;
import java.util.List;

/**
 * Employee-side view: see all customer requests, respond to them.
 */
public class ServiceInboxView {

    private final Navigator nav;
    private final ClientController controller;

    public ServiceInboxView(Navigator nav, ClientController controller) {
        this.nav = nav;
        this.controller = controller;
    }

    public Parent getRoot() {
        Label title = new Label("Service Inbox");
        title.getStyleClass().add("title-label");

        Label status = new Label();
        status.getStyleClass().add("status-label");

        // ── Requests list ──
        TableView<CustomerRequestDTO> table = new TableView<>();
        table.getStyleClass().add("pretty-table");

        TableColumn<CustomerRequestDTO, Integer> idCol = new TableColumn<>("ID");
        idCol.setCellValueFactory(cd ->
                new javafx.beans.property.SimpleIntegerProperty(cd.getValue().getId()).asObject());
        idCol.setPrefWidth(50);

        TableColumn<CustomerRequestDTO, String> custCol = new TableColumn<>("Customer");
        custCol.setCellValueFactory(cd ->
                new javafx.beans.property.SimpleStringProperty(cd.getValue().getCustomerName()));

        TableColumn<CustomerRequestDTO, String> subjCol = new TableColumn<>("Subject");
        subjCol.setCellValueFactory(cd ->
                new javafx.beans.property.SimpleStringProperty(cd.getValue().getSubject()));
        subjCol.setPrefWidth(200);

        TableColumn<CustomerRequestDTO, String> statusCol = new TableColumn<>("Status");
        statusCol.setCellValueFactory(cd ->
                new javafx.beans.property.SimpleStringProperty(cd.getValue().getStatus()));

        TableColumn<CustomerRequestDTO, String> dateCol = new TableColumn<>("Date");
        dateCol.setCellValueFactory(cd ->
                new javafx.beans.property.SimpleStringProperty(cd.getValue().getCreatedAt()));

        table.getColumns().addAll(idCol, custCol, subjCol, statusCol, dateCol);
        table.setRowFactory(tv -> new javafx.scene.control.TableRow<>() {
            @Override
            protected void updateItem(CustomerRequestDTO item, boolean empty) {
                super.updateItem(item, empty);
                if (empty || item == null) {
                    setStyle("");
                } else if ("OPEN".equals(item.getStatus())) {
                    setStyle("-fx-background-color: #fff7ed;");
                } else {
                    setStyle("");
                }
            }
        });
        VBox.setVgrow(table, Priority.ALWAYS);

        // ── Detail panel ──
        Label detailTitle = new Label("Request Details");
        detailTitle.setStyle("-fx-font-weight: bold;");

        TextArea messageArea = new TextArea();
        messageArea.setEditable(false);
        messageArea.setPrefRowCount(4);

        Label botLabel = new Label();
        botLabel.setWrapText(true);

        TextArea responseArea = new TextArea();
        responseArea.setPromptText("Write your response...");
        responseArea.setPrefRowCount(3);

        Button respondBtn = new Button("Send Response");
        respondBtn.getStyleClass().add("primary-btn");

        table.getSelectionModel().selectedItemProperty().addListener((obs, old, sel) -> {
            if (sel == null) return;
            messageArea.setText("Subject: " + sel.getSubject() + "\n\n" + sel.getMessage());
            botLabel.setText(sel.getBotResponse() != null ?
                    "Bot response: " + sel.getBotResponse() : "No bot response");
        });

        respondBtn.setOnAction(e -> {
            CustomerRequestDTO sel = table.getSelectionModel().getSelectedItem();
            if (sel == null) { status.setText("Select a request first"); return; }
            String resp = responseArea.getText().trim();
            if (resp.isBlank()) { status.setText("Write a response first"); return; }
            controller.respondToServiceRequest(sel.getId(), resp);
        });

        // ── Listeners ──
        controller.addListener("INBOX", MessageType.GET_ALL_REQUESTS, resp -> {
            if (resp.isSuccess()) {
                List<CustomerRequestDTO> list = resp.getDataAs();
                List<CustomerRequestDTO> sorted = new ArrayList<>(list);
                sorted.sort(CustomerRequestDTO.openFirstNewestFirstComparator());
                table.getItems().setAll(sorted);
                status.setText(sorted.size() + " requests");
            }
        });

        controller.addListener("INBOX", MessageType.RESPOND_TO_REQUEST, resp -> {
            status.setText(resp.getMessage());
            if (resp.isSuccess()) {
                responseArea.clear();
                controller.requestAllServiceRequests();
            }
        });

        controller.setOnStatus("INBOX", status::setText);
        controller.requestAllServiceRequests();

        VBox detail = new VBox(8, detailTitle, messageArea, botLabel, responseArea, respondBtn);
        detail.setPadding(new Insets(12));

        SplitPane split = new SplitPane(table, detail);
        split.setDividerPositions(0.6);
        split.setMinHeight(420);

        VBox content = new VBox(12, title, status, split);
        content.setPadding(new Insets(24));

        return new BaseLayout(nav, controller, "Service Inbox", BaseLayout.wrapScrollable(content, true)).getRoot();
    }
}
