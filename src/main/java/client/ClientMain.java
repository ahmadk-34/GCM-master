package client;

import common.GcmConnectionSettings;
import javafx.application.Application;
import javafx.scene.control.Alert;
import javafx.stage.Stage;

/**
 * JavaFX entry point: builds {@link ClientController} and {@link Navigator}, shows login, and connects to the TCP server in the background.
 */
public class ClientMain extends Application {

    @Override
    public void start(Stage stage) {
        stage.setTitle("GCM - Global City Map");
        stage.setResizable(true);

        try {
            var args = getParameters().getRaw();
            String host = GcmConnectionSettings.resolveClientServerHost(args);
            int port = GcmConnectionSettings.resolveClientServerPort(args);

            System.out.println("[CLIENT] UI starting; connecting to " + host + ":" + port + " in background...");
            Styles.getStylesheetUrl();

            ClientController controller = new ClientController(host, port);
            Navigator nav = new Navigator(stage);
            nav.setClientController(controller);
            controller.setNavigator(nav);

            // Start with LOGIN screen (must show before blocking connect — see connectAsync)
            nav.showLogin(controller);

            stage.show();
            stage.setMaximized(true);

            controller.connectAsync(
                    () -> System.out.println("[CLIENT] Connected to " + host + ":" + port),
                    ex -> {
                        System.err.println("[CLIENT] Connection failed: " + ex.getMessage());
                        ex.printStackTrace();
                        Alert alert = new Alert(Alert.AlertType.ERROR);
                        alert.setTitle("Server unreachable");
                        alert.setHeaderText("Could not connect to " + controller.getServerEndpoint());
                        alert.setContentText(
                                ex.getMessage()
                                        + "\n\n1. Start the server: ./scripts/run-server.sh (Mac) or scripts\\run-server.bat (Windows)"
                                        + "\n2. On the login screen, click Retry connection");
                        alert.show();
                    });

        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    @Override
    public void stop() {
        System.out.println("[CLIENT] Application closing");
    }

    public static void main(String[] args) {
        launch(args);
    }
}
