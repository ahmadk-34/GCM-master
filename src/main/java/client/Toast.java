package client;

import javafx.animation.FadeTransition;
import javafx.animation.PauseTransition;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.Label;
import javafx.scene.layout.StackPane;
import javafx.scene.paint.Color;
import javafx.stage.Stage;
import javafx.stage.StageStyle;
import javafx.util.Duration;

/**
 * Non-blocking toast notification that appears briefly and fades out.
 */
public final class Toast {

    private Toast() {}

    public static void show(javafx.stage.Window owner, String message, boolean success) {
        Stage toast = new Stage();
        toast.initOwner(owner);
        toast.setResizable(false);
        toast.initStyle(StageStyle.TRANSPARENT);

        Label label = new Label(message);
        label.setWrapText(true);
        label.setMaxWidth(400);
        label.setStyle(
                "-fx-background-color: " + (success ? "#16a34a" : "#dc2626") + ";" +
                "-fx-text-fill: white;" +
                "-fx-padding: 14 24;" +
                "-fx-background-radius: 10;" +
                "-fx-font-size: 14px;" +
                "-fx-font-weight: bold;" +
                "-fx-effect: dropshadow(three-pass-box, rgba(0,0,0,0.3), 8, 0, 0, 4);");

        StackPane root = new StackPane(label);
        root.setStyle("-fx-background-color: transparent;");
        root.setAlignment(Pos.CENTER);
        root.setOpacity(0);

        Scene scene = new Scene(root, Color.TRANSPARENT);
        toast.setScene(scene);

        if (owner != null) {
            toast.setX(owner.getX() + owner.getWidth() / 2 - 200);
            toast.setY(owner.getY() + 60);
        }

        toast.show();

        FadeTransition fadeIn = new FadeTransition(Duration.millis(300), root);
        fadeIn.setFromValue(0);
        fadeIn.setToValue(1);

        FadeTransition fadeOut = new FadeTransition(Duration.millis(500), root);
        fadeOut.setFromValue(1);
        fadeOut.setToValue(0);
        fadeOut.setOnFinished(e -> toast.close());

        PauseTransition pause = new PauseTransition(Duration.seconds(2.5));
        pause.setOnFinished(e -> fadeOut.play());

        fadeIn.setOnFinished(e -> pause.play());
        fadeIn.play();
    }
}
