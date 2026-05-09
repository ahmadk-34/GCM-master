package client;

import common.CityVersion;
import common.MessageType;
import javafx.geometry.Insets;
import javafx.scene.Parent;
import javafx.scene.control.*;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;

import java.util.List;

/**
 * Content manager reviews and approves/rejects pending city versions.
 */
public class VersionApprovalView {

    private final Navigator nav;
    private final ClientController controller;

    public VersionApprovalView(Navigator nav, ClientController controller) {
        this.nav = nav;
        this.controller = controller;
    }

    public Parent getRoot() {
        Label title = new Label("Version Approval");
        title.getStyleClass().add("title-label");

        Label status = new Label();
        status.getStyleClass().add("status-label");

        ListView<CityVersion> listView = new ListView<>();
        listView.setPrefHeight(400);
        listView.setCellFactory(lv -> new ListCell<>() {
            @Override
            protected void updateItem(CityVersion v, boolean empty) {
                super.updateItem(v, empty);
                if (empty || v == null) { setText(null); return; }
                setText(v.getCityName() + " — Version " + v.getVersionNumber() +
                        " [" + v.getStatus() + "] submitted: " + v.getSubmittedDate());
            }
        });

        TextField reasonField = new TextField();
        reasonField.setPromptText("Rejection reason (if rejecting)");
        reasonField.setMaxWidth(400);

        Button approveBtn = new Button("Approve");
        approveBtn.getStyleClass().add("primary-btn");
        approveBtn.setOnAction(e -> {
            CityVersion sel = listView.getSelectionModel().getSelectedItem();
            if (sel == null) { status.setText("Select a version first"); return; }
            controller.approveVersion(sel.getId());
        });

        Button rejectBtn = new Button("Reject");
        rejectBtn.getStyleClass().add("secondary-btn");
        rejectBtn.setOnAction(e -> {
            CityVersion sel = listView.getSelectionModel().getSelectedItem();
            if (sel == null) { status.setText("Select a version first"); return; }
            String reason = reasonField.getText().trim();
            if (reason.isBlank()) { status.setText("Provide a rejection reason"); return; }
            controller.rejectVersion(sel.getId(), reason);
        });

        Button reviewBtn = new Button("Open diff & review…");
        reviewBtn.getStyleClass().add("secondary-btn");
        reviewBtn.setOnAction(e -> {
            CityVersion sel = listView.getSelectionModel().getSelectedItem();
            if (sel == null) { status.setText("Select a version first"); return; }
            if (!"PENDING".equals(sel.getStatus())) {
                status.setText("Select a pending version");
                return;
            }
            nav.showVersionReview(controller, sel.getId());
        });

        controller.addListener("VERSIONS", MessageType.GET_PENDING_VERSIONS, resp -> {
            if (resp.isSuccess()) {
                List<CityVersion> list = resp.getDataAs();
                listView.getItems().setAll(list);
                status.setText(list.size() + " pending versions");
            }
        });

        controller.addListener("VERSIONS", MessageType.APPROVE_VERSION, resp -> {
            status.setText(resp.getMessage());
            controller.requestPendingVersions();
        });

        controller.addListener("VERSIONS", MessageType.REJECT_VERSION, resp -> {
            status.setText(resp.getMessage());
            controller.requestPendingVersions();
        });

        controller.setOnStatus("VERSIONS", status::setText);
        controller.requestPendingVersions();

        HBox actionRow = new HBox(10, reviewBtn, approveBtn, rejectBtn, reasonField);
        VBox content = new VBox(12, title, status, listView, actionRow);
        content.setPadding(new Insets(24));

        return new BaseLayout(nav, controller, "Versions", BaseLayout.wrapScrollable(content, false)).getRoot();
    }
}
