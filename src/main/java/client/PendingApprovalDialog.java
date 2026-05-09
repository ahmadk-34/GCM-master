package client;

import common.CityVersion;
import javafx.scene.control.Alert;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.TextInputDialog;

import java.util.Optional;

/**
 * Shows pending version details and quick approve/reject actions.
 */
public final class PendingApprovalDialog {

    private PendingApprovalDialog() {}

    public static void show(Navigator nav, ClientController controller, CityVersion v) {
        Alert alert = new Alert(Alert.AlertType.INFORMATION);
        alert.setTitle("Pending version");
        alert.setHeaderText(v.getCityName() + " — version " + v.getVersionNumber());
        alert.setContentText(
                "Status: " + v.getStatus() + "\n"
                        + "Submitted: " + (v.getSubmittedDate() != null ? v.getSubmittedDate() : "—") + "\n"
                        + (v.getRejectionReason() != null ? "Last rejection note: " + v.getRejectionReason() : ""));

        ButtonType approve = new ButtonType("Approve", ButtonBar.ButtonData.OK_DONE);
        ButtonType reject = new ButtonType("Reject…", ButtonBar.ButtonData.NO);
        ButtonType full = new ButtonType("Full screen", ButtonBar.ButtonData.OTHER);
        ButtonType close = new ButtonType("Close", ButtonBar.ButtonData.CANCEL_CLOSE);
        alert.getButtonTypes().setAll(approve, reject, full, close);

        Optional<ButtonType> result = alert.showAndWait();
        if (result.isEmpty()) return;
        ButtonType b = result.get();
        if (b == approve) {
            controller.approveVersion(v.getId());
        } else if (b == reject) {
            TextInputDialog dlg = new TextInputDialog();
            dlg.setTitle("Reject version");
            dlg.setHeaderText("Reject version " + v.getVersionNumber() + " of " + v.getCityName());
            dlg.setContentText("Reason:");
            dlg.showAndWait().ifPresent(reason -> {
                if (reason != null && !reason.isBlank()) {
                    controller.rejectVersion(v.getId(), reason.trim());
                }
            });
        } else if (b == full) {
            nav.showVersionApproval(controller);
        }
    }
}
