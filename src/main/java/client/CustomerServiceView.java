package client;

import common.CustomerRequestDTO;
import common.MessageType;
import common.ServiceRequestResult;
import javafx.geometry.Pos;
import javafx.geometry.Insets;
import javafx.scene.Parent;
import javafx.scene.control.*;
import javafx.scene.layout.*;

import java.util.ArrayList;
import java.util.List;

/**
 * Customer-side view: submit questions/complaints and view responses.
 */
public class CustomerServiceView {

    private final Navigator nav;
    private final ClientController controller;

    public CustomerServiceView(Navigator nav, ClientController controller) {
        this.nav = nav;
        this.controller = controller;
    }

    public Parent getRoot() {
        Label title = new Label("Customer Support");
        title.getStyleClass().add("title-label");

        Label status = new Label();
        status.getStyleClass().add("status-label");

        // ── Submit new request ──
        Label newTitle = new Label("Submit a Question or Complaint");
        newTitle.setStyle("-fx-font-weight: bold; -fx-font-size: 14px;");
        Label flowNote = new Label(
                "Each request is stored. You get an immediate automatic answer when we can match your topic "
                        + "(including catalog facts). If that is not enough, it is queued for staff.");
        flowNote.setWrapText(true);
        flowNote.setMaxWidth(720);
        flowNote.getStyleClass().add("status-label");

        TextField subjectField = new TextField();
        subjectField.setPromptText("Subject");
        subjectField.setMaxWidth(500);

        TextArea messageField = new TextArea();
        messageField.setPromptText("Describe your question or complaint...");
        messageField.setPrefRowCount(4);
        messageField.setMaxWidth(500);

        Button submitBtn = new Button("Submit");
        submitBtn.getStyleClass().add("primary-btn");
        submitBtn.setOnAction(e -> {
            String subj = subjectField.getText().trim();
            String msg = messageField.getText().trim();
            if (subj.isBlank() || msg.isBlank()) {
                status.setText("Subject and message are required");
                return;
            }
            controller.submitServiceRequest(subj, msg);
        });
        HBox submitRow = new HBox(submitBtn);
        submitRow.setAlignment(Pos.CENTER_RIGHT);

        VBox submitCard = new VBox(10, newTitle, flowNote, subjectField, messageField, submitRow);
        submitCard.getStyleClass().add("support-card");
        submitCard.setMaxWidth(760);
        submitCard.setPadding(new Insets(14));

        // ── My requests ──
        Label myTitle = new Label("My Requests");
        myTitle.setStyle("-fx-font-weight: bold; -fx-font-size: 14px;");

        VBox requestsCards = new VBox(12);
        requestsCards.setFillWidth(true);

        ScrollPane requestScroll = new ScrollPane(requestsCards);
        requestScroll.setFitToWidth(true);
        requestScroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        requestScroll.setPrefHeight(430);
        requestScroll.setStyle("-fx-background-color: transparent; -fx-background: transparent;");

        // ── Listeners ──
        controller.addListener("SUPPORT", MessageType.SUBMIT_REQUEST, resp -> {
            if (resp.isSuccess()) {
                ServiceRequestResult r = resp.getDataAs();
                String hint = (r != null && r.getBotResponse() != null)
                        ? r.getBotResponse().replace("**", "")
                        : "";
                if (r != null && r.isEscalatedToHuman()) {
                    status.setText("Sent to customer service — reference #" + r.getRequestId());
                    Toast.show(submitBtn.getScene() != null ? submitBtn.getScene().getWindow() : null,
                            "A representative will handle this. " + hint, true);
                } else {
                    int rid = r != null ? r.getRequestId() : 0;
                    status.setText("Recorded — see automatic reply below (request #" + rid + ")");
                    String toast = hint.length() > 220 ? hint.substring(0, 217) + "…" : hint;
                    Toast.show(submitBtn.getScene() != null ? submitBtn.getScene().getWindow() : null,
                            toast.isBlank() ? "Request saved." : toast, true);
                }
                subjectField.clear();
                messageField.clear();
                controller.requestMyServiceRequests();
            } else {
                status.setText(resp.getMessage());
            }
        });

        controller.addListener("SUPPORT", MessageType.GET_MY_REQUESTS, resp -> {
            if (resp.isSuccess()) {
                List<CustomerRequestDTO> list = resp.getDataAs();
                List<CustomerRequestDTO> sorted = list == null ? List.of() : new ArrayList<>(list);
                sorted.sort(CustomerRequestDTO.openFirstNewestFirstComparator());
                renderRequestCards(requestsCards, sorted);
            }
        });

        controller.setOnStatus("SUPPORT", status::setText);
        controller.requestMyServiceRequests();

        VBox content = new VBox(12, title, status,
                submitCard,
                new Separator(),
                myTitle, requestScroll);
        content.setPadding(new Insets(24));

        return new BaseLayout(nav, controller, "Support", BaseLayout.wrapScrollable(content, false)).getRoot();
    }

    private void renderRequestCards(VBox requestsCards, List<CustomerRequestDTO> list) {
        requestsCards.getChildren().clear();
        if (list == null || list.isEmpty()) {
            Label empty = new Label("No requests yet. Submit your first question above.");
            empty.getStyleClass().add("status-label");
            empty.setStyle("-fx-font-style: italic;");
            VBox emptyCard = new VBox(empty);
            emptyCard.getStyleClass().add("support-card");
            emptyCard.setPadding(new Insets(14));
            requestsCards.getChildren().add(emptyCard);
            return;
        }

        for (CustomerRequestDTO r : list) {
            Label subj = new Label(r.getSubject() == null ? "(No subject)" : r.getSubject());
            subj.setStyle("-fx-font-size: 14px; -fx-font-weight: bold;");
            subj.setWrapText(true);

            Label statusBadge = new Label(prettyStatus(r.getStatus()));
            statusBadge.getStyleClass().add("support-status-badge");
            statusBadge.setStyle(switch (r.getStatus() == null ? "" : r.getStatus()) {
                case "OPEN" -> "-fx-background-color: #fee2e2; -fx-text-fill: #b91c1c;";
                case "CLOSED" -> "-fx-background-color: #dcfce7; -fx-text-fill: #166534;";
                case "BOT_REPLIED" -> "-fx-background-color: #e0e7ff; -fx-text-fill: #3730a3;";
                case "IN_PROGRESS" -> "-fx-background-color: #fef3c7; -fx-text-fill: #92400e;";
                default -> "-fx-background-color: #e2e8f0; -fx-text-fill: #334155;";
            });

            Label created = new Label("Created: " + safe(r.getCreatedAt()));
            created.getStyleClass().add("status-label");

            HBox top = new HBox(10, subj, new Region(), statusBadge);
            HBox.setHgrow(top.getChildren().get(1), Priority.ALWAYS);
            top.setAlignment(Pos.CENTER_LEFT);

            VBox body = new VBox(8);
            body.getChildren().add(section("Your message", safe(r.getMessage())));
            if (hasText(r.getBotResponse())) {
                String botTitle = "OPEN".equals(r.getStatus())
                        ? "Bot note (queued for agent)"
                        : "Bot reply";
                body.getChildren().add(section(botTitle, r.getBotResponse()));
            }
            if (hasText(r.getResponse())) {
                body.getChildren().add(section("Agent response", r.getResponse()));
            } else if ("OPEN".equals(r.getStatus())) {
                Label waiting = new Label("Waiting for a customer service agent.");
                waiting.setStyle("-fx-font-style: italic; -fx-text-fill: #92400e;");
                body.getChildren().add(waiting);
            }

            VBox card = new VBox(10, top, created, body);
            card.getStyleClass().add("support-card");
            card.setPadding(new Insets(14));
            requestsCards.getChildren().add(card);
        }
    }

    private VBox section(String title, String text) {
        Label t = new Label(title);
        t.setStyle("-fx-font-weight: bold; -fx-font-size: 12px;");
        Label content = new Label(text);
        content.setWrapText(true);
        content.setStyle("-fx-text-fill: #334155;");
        VBox box = new VBox(4, t, content);
        box.getStyleClass().add("support-section");
        box.setPadding(new Insets(10));
        return box;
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
