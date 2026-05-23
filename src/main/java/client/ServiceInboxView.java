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
                new javafx.beans.property.SimpleStringProperty(
                        prettyStatus(cd.getValue().getStatus())));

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

        TextArea botArea = new TextArea();
        botArea.setEditable(false);
        botArea.setPromptText("Automatic bot reply (if any)");
        botArea.setPrefRowCount(3);

        TextArea priorResponseArea = new TextArea();
        priorResponseArea.setEditable(false);
        priorResponseArea.setPromptText("Agent reply already sent");
        priorResponseArea.setPrefRowCount(2);
        priorResponseArea.setVisible(false);
        priorResponseArea.setManaged(false);

        TextArea responseArea = new TextArea();
        responseArea.setPromptText("Write your response...");
        responseArea.setPrefRowCount(3);

        Button respondBtn = new Button("Send Response");
        respondBtn.getStyleClass().add("primary-btn");

        table.getSelectionModel().selectedItemProperty().addListener((obs, old, sel) -> {
            if (sel == null) {
                messageArea.clear();
                botArea.clear();
                priorResponseArea.clear();
                priorResponseArea.setVisible(false);
                priorResponseArea.setManaged(false);
                respondBtn.setDisable(true);
                return;
            }
            messageArea.setText("Subject: " + safe(sel.getSubject())
                    + "\nStatus: " + prettyStatus(sel.getStatus())
                    + "\n\n" + safe(sel.getMessage()));
            if (hasText(sel.getBotResponse())) {
                botArea.setText(sel.getBotResponse());
            } else {
                botArea.setText("(No automatic bot reply recorded)");
            }
            if (hasText(sel.getResponse())) {
                priorResponseArea.setText(sel.getResponse());
                priorResponseArea.setVisible(true);
                priorResponseArea.setManaged(true);
            } else {
                priorResponseArea.clear();
                priorResponseArea.setVisible(false);
                priorResponseArea.setManaged(false);
            }
            boolean open = "OPEN".equals(sel.getStatus());
            respondBtn.setDisable(!open);
            responseArea.setDisable(!open);
            if (!open) {
                responseArea.clear();
            }
        });

        respondBtn.setDisable(true);
        responseArea.setDisable(true);

        respondBtn.setOnAction(e -> {
            CustomerRequestDTO sel = table.getSelectionModel().getSelectedItem();
            if (sel == null) { status.setText("Select a request first"); return; }
            if (!"OPEN".equals(sel.getStatus())) {
                status.setText("Only OPEN requests need a response");
                return;
            }
            String resp = responseArea.getText().trim();
            if (resp.isBlank()) { status.setText("Write a response first"); return; }
            controller.respondToServiceRequest(sel.getId(), resp);
        });

        // ── Listeners ──
        controller.addListener("INBOX", MessageType.GET_ALL_REQUESTS, resp -> {
            if (resp.isSuccess()) {
                List<CustomerRequestDTO> list = resp.getDataAs();
                List<CustomerRequestDTO> sorted = list == null ? List.of() : new ArrayList<>(list);
                sorted.sort(CustomerRequestDTO.openFirstNewestFirstComparator());
                table.getItems().setAll(sorted);
                long open = sorted.stream().filter(r -> "OPEN".equals(r.getStatus())).count();
                status.setText(open + " open · " + sorted.size() + " total");
                if (!sorted.isEmpty() && table.getSelectionModel().getSelectedItem() == null) {
                    table.getSelectionModel().selectFirst();
                }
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

        Label botTitle = new Label("Bot reply");
        botTitle.setStyle("-fx-font-weight: bold; -fx-font-size: 12px;");
        Label agentTitle = new Label("Previous agent reply");
        agentTitle.setStyle("-fx-font-weight: bold; -fx-font-size: 12px;");

        VBox detail = new VBox(8, detailTitle, messageArea,
                botTitle, botArea, agentTitle, priorResponseArea, responseArea, respondBtn);
        detail.setPadding(new Insets(12));

        SplitPane split = new SplitPane(table, detail);
        split.setDividerPositions(0.6);
        split.setMinHeight(420);

        VBox content = new VBox(12, title, status, split);
        content.setPadding(new Insets(24));

        return new BaseLayout(nav, controller, "Service Inbox", BaseLayout.wrapScrollable(content, true)).getRoot();
    }

    private static String safe(String s) {
        return s == null || s.isBlank() ? "-" : s;
    }

    private static boolean hasText(String s) {
        return s != null && !s.isBlank();
    }

    private static String prettyStatus(String s) {
        if (s == null || s.isBlank()) return "Unknown";
        return s.replace('_', ' ');
    }
}
