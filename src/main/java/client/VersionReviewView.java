package client;

import common.MessageType;
import common.VersionDetailDTO;
import java.util.Locale;

import javafx.geometry.Insets;
import javafx.scene.Parent;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextInputDialog;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

/**
 * Full-screen review of a pending city version: diff vs last publish, approve/reject.
 */
public class VersionReviewView {

    private final Navigator nav;
    private final ClientController controller;
    private final int versionId;

    public VersionReviewView(Navigator nav, ClientController controller, int versionId) {
        this.nav = nav;
        this.controller = controller;
        this.versionId = versionId;
    }

    public Parent getRoot() {
        Label title = new Label("Review version");
        title.getStyleClass().add("title-label");

        Label status = new Label("Loading…");
        status.getStyleClass().add("status-label");

        TextArea diffArea = new TextArea();
        diffArea.setEditable(false);
        diffArea.setWrapText(true);
        diffArea.setPrefRowCount(22);
        VBox.setVgrow(diffArea, Priority.ALWAYS);

        Button approveBtn = new Button("Approve");
        approveBtn.getStyleClass().add("primary-btn");
        Button rejectBtn = new Button("Reject…");
        rejectBtn.getStyleClass().add("secondary-btn");

        approveBtn.setOnAction(e -> controller.approveVersion(versionId));
        rejectBtn.setOnAction(e -> {
            TextInputDialog dlg = new TextInputDialog();
            dlg.setTitle("Reject version");
            dlg.setHeaderText("Reason for rejection");
            dlg.setContentText("Reason:");
            dlg.showAndWait().ifPresent(reason -> {
                if (reason != null && !reason.isBlank()) {
                    controller.rejectVersion(versionId, reason.trim());
                }
            });
        });

        Button openQueueBtn = new Button("Open approval queue");
        openQueueBtn.getStyleClass().add("secondary-btn");
        openQueueBtn.setVisible(false);
        openQueueBtn.setManaged(false);
        openQueueBtn.setOnAction(e -> nav.showVersionApproval(controller));

        controller.addListener("VREVIEW", MessageType.GET_VERSION_DETAIL, resp -> {
            if (resp.isSuccess()) {
                VersionDetailDTO d = resp.getDataAs();
                if (d != null && d.getDiffSummary() != null) {
                    diffArea.setText(d.getDiffSummary());
                    status.setText(d.getVersion().getCityName() + " — v" + d.getVersion().getVersionNumber());
                    approveBtn.setDisable(false);
                    rejectBtn.setDisable(false);
                    openQueueBtn.setVisible(false);
                    openQueueBtn.setManaged(false);
                }
            } else {
                String msg = resp.getMessage() != null ? resp.getMessage() : "Could not load version";
                if (msg.toLowerCase(Locale.ROOT).contains("not pending")) {
                    status.setText("This version was already approved or rejected. Use Version approval for the current queue.");
                    openQueueBtn.setVisible(true);
                    openQueueBtn.setManaged(true);
                } else {
                    status.setText(msg);
                }
                approveBtn.setDisable(true);
                rejectBtn.setDisable(true);
                controller.requestNotifications();
                controller.requestPendingVersions();
            }
        });

        controller.addListener("VREVIEW", MessageType.APPROVE_VERSION, resp -> {
            Toast.show(approveBtn.getScene() != null ? approveBtn.getScene().getWindow() : null,
                    resp.getMessage(), resp.isSuccess());
            if (resp.isSuccess()) {
                controller.requestPendingVersions();
                nav.back();
            }
        });

        controller.addListener("VREVIEW", MessageType.REJECT_VERSION, resp -> {
            Toast.show(rejectBtn.getScene() != null ? rejectBtn.getScene().getWindow() : null,
                    resp.getMessage(), resp.isSuccess());
            if (resp.isSuccess()) {
                controller.requestPendingVersions();
                nav.back();
            }
        });

        controller.setOnStatus("VREVIEW", status::setText);
        controller.requestVersionDetail(versionId);

        HBox actions = new HBox(10, approveBtn, rejectBtn, openQueueBtn);
        VBox content = new VBox(12, title, status, diffArea, actions);
        content.setPadding(new Insets(24));
        VBox.setVgrow(diffArea, Priority.ALWAYS);

        return new BaseLayout(nav, controller, "Version review", BaseLayout.wrapScrollable(content, false)).getRoot();
    }
}
