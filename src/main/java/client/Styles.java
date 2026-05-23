package client;

import javafx.scene.Parent;
import javafx.scene.Scene;

import java.io.IOException;
import java.io.InputStream;
import java.net.URL;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

/**
 * Loads {@code style.css} from the classpath (JAR or {@code target/classes}) and applies theme
 * looked-up colors on the scene root so buttons and labels stay styled even if CSS URL loading fails.
 */
public final class Styles {

    /** Looked-up colors referenced from {@code style.css} — set on the scene root in code as a fallback. */
    public static final String ROOT_THEME_VARIABLES =
            "-app-bg: #f8fafc; "
                    + "-app-surface: #ffffff; "
                    + "-app-surface-soft: #f8fafc; "
                    + "-app-border: #dbe3f0; "
                    + "-app-text: #0f172a; "
                    + "-app-text-muted: #475569; "
                    + "-app-primary: #4f46e5; "
                    + "-app-primary-hover: #4338ca; "
                    + "-app-primary-soft: #eef2ff; "
                    + "-app-success: #16a34a; "
                    + "-app-danger: #dc2626;";

    private static volatile String stylesheetUrl;

    private Styles() {
    }

    /** Resolves once; logs a warning if the stylesheet cannot be found. */
    public static String getStylesheetUrl() {
        if (stylesheetUrl == null) {
            synchronized (Styles.class) {
                if (stylesheetUrl == null) {
                    stylesheetUrl = resolveStylesheetUrl();
                    if (stylesheetUrl == null) {
                        System.err.println("[CLIENT] WARNING: style.css not found on classpath — UI will use JavaFX defaults");
                    } else {
                        System.out.println("[CLIENT] Loaded stylesheet: " + stylesheetUrl);
                    }
                }
            }
        }
        return stylesheetUrl;
    }

    public static void applyTo(Scene scene) {
        if (scene == null) {
            return;
        }
        scene.getStylesheets().clear();
        String url = getStylesheetUrl();
        if (url != null) {
            scene.getStylesheets().add(url);
        }
        applyRootVariables(scene.getRoot());
    }

    /** Ensures {@code -app-*} looked-up colors exist for this scene subtree. */
    public static void applyRootVariables(Parent root) {
        if (root == null) {
            return;
        }
        String prior = root.getStyle();
        if (prior == null) {
            prior = "";
        }
        if (prior.contains("-app-primary:")) {
            return;
        }
        root.setStyle(ROOT_THEME_VARIABLES + (prior.isBlank() ? "" : " " + prior));
    }

    private static String resolveStylesheetUrl() {
        for (Class<?> anchor : new Class<?>[] { Styles.class, ClientMain.class, Navigator.class }) {
            URL fromClass = anchor.getResource("/style.css");
            if (fromClass != null) {
                return fromClass.toExternalForm();
            }
            ClassLoader loader = anchor.getClassLoader();
            if (loader != null) {
                URL fromLoader = loader.getResource("style.css");
                if (fromLoader != null) {
                    return fromLoader.toExternalForm();
                }
            }
        }
        try {
            return materializeStylesheetFromStream();
        } catch (IOException e) {
            System.err.println("[CLIENT] Could not extract style.css: " + e.getMessage());
            return null;
        }
    }

    private static String materializeStylesheetFromStream() throws IOException {
        InputStream in = openStylesheetStream();
        if (in == null) {
            return null;
        }
        try (InputStream stream = in) {
            Path tmp = Files.createTempFile("gcm-style-", ".css");
            tmp.toFile().deleteOnExit();
            Files.copy(stream, tmp, StandardCopyOption.REPLACE_EXISTING);
            return tmp.toUri().toURL().toExternalForm();
        }
    }

    private static InputStream openStylesheetStream() {
        InputStream in = Styles.class.getResourceAsStream("/style.css");
        if (in != null) {
            return in;
        }
        ClassLoader loader = Styles.class.getClassLoader();
        if (loader != null) {
            return loader.getResourceAsStream("style.css");
        }
        return null;
    }
}
