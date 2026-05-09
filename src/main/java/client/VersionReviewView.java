package client;

import common.MessageType;
import common.VersionDetailDTO;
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

        controller.addListener("VREVIEW", MessageType.GET_VERSION_DETAIL, resp -> {
            if (resp.isSuccess()) {
                VersionDetailDTO d = resp.getDataAs();
                if (d != null && d.getDiffSummary() != null) {
                    diffArea.setText(d.getDiffSummary());
                    status.setText(d.getVersion().getCityName() + " — v" + d.getVersion().getVersionNumber());
                }
            } else {
                status.setText(resp.getMessage());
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

        HBox actions = new HBox(10, approveBtn, rejectBtn);
        VBox content = new VBox(12, title, status, diffArea, actions);
        content.setPadding(new Insets(24));
        VBox.setVgrow(diffArea, Priority.ALWAYS);

        return new BaseLayout(nav, controller, "Version review", BaseLayout.wrapScrollable(content, false)).getRoot();
    }
}
