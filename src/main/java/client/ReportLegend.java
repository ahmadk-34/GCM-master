package client;

import javafx.geometry.Insets;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

/**
 * Human-readable color keys for multi-series activity charts (matches CSS bar fills).
 */
public final class ReportLegend {

    public static final String[] DAILY_LABELS = {
            "One-time", "Subscriptions", "Renewals", "Views", "Subscr. downloads"
    };
    public static final String[] DAILY_COLORS = {
            "#e85d04", "#f4a261", "#2a9d8f", "#457b9d", "#264653"
    };

    public static final String[] PER_CITY_LABELS = {
            "Maps", "One-time", "Subscriptions", "Renewals", "Views", "Subscr. downloads"
    };
    public static final String[] PER_CITY_COLORS = {
            "#6d597a", "#e85d04", "#f4a261", "#2a9d8f", "#457b9d", "#264653"
    };

    private ReportLegend() {}

    public static VBox legendBlock(String heading, String[] labels, String[] colors) {
        Label h = new Label(heading);
        h.setStyle("-fx-font-weight: bold; -fx-font-size: 12px; -fx-text-fill: #1e293b;");
        FlowPane row = new FlowPane(14, 8);
        row.setPadding(new Insets(4, 0, 0, 0));
        for (int i = 0; i < labels.length; i++) {
            Region sw = new Region();
            sw.setMinSize(16, 16);
            sw.setMaxSize(16, 16);
            sw.setStyle("-fx-background-color: " + colors[i] + "; -fx-background-radius: 3; "
                    + "-fx-border-color: rgba(0,0,0,0.12); -fx-border-radius: 3; -fx-border-width: 1px;");
            Label lb = new Label(labels[i]);
            lb.setStyle("-fx-font-size: 11px; -fx-text-fill: #475569;");
            row.getChildren().add(new HBox(6, sw, lb));
        }
        VBox box = new VBox(4, h, row);
        return box;
    }

    public static Node dailyActivityLegend() {
        return legendBlock("Legend — each grouped color is:", DAILY_LABELS, DAILY_COLORS);
    }

    public static Node perCityGroupedLegend() {
        return legendBlock("Legend — grouped bars by color:", PER_CITY_LABELS, PER_CITY_COLORS);
    }

    /**
     * Shown at the top of the manager dashboard: what each chart means and full color reference.
     */
    public static VBox dashboardReadingGuide() {
        Label title = new Label("How to read these charts");
        title.setStyle("-fx-font-weight: bold; -fx-font-size: 14px; -fx-text-fill: #0f172a;");

        Label overview = new Label(
                "1) Activity overview (first chart): One bar per total for the selected period — "
                        + "maps in catalog, one-time purchases, new subscriptions, renewals, map views, "
                        + "and subscriber-only map downloads. All bars share one color on purpose: use the "
                        + "label under each bar and compare heights.");
        overview.setWrapText(true);
        overview.setMaxWidth(860);
        overview.setStyle("-fx-font-size: 12px; -fx-text-fill: #334155;");

        Label grouped = new Label(
                "2) Per city & daily charts: Each city or date has a cluster of bars. Each bar color is a "
                        + "different metric. In every cluster, colors are always in the same order as in the "
                        + "reference below (left to right in the chart matches the list).");
        grouped.setWrapText(true);
        grouped.setMaxWidth(860);
        grouped.setStyle("-fx-font-size: 12px; -fx-text-fill: #334155;");

        Label refHead = new Label("Color reference (matches the bars and the legends under each chart below)");
        refHead.setStyle("-fx-font-weight: bold; -fx-font-size: 12px; -fx-text-fill: #1e293b;");

        VBox refs = new VBox(12,
                legendBlock("Per-city chart — each color means:", PER_CITY_LABELS, PER_CITY_COLORS),
                legendBlock("Daily chart — each color means:", DAILY_LABELS, DAILY_COLORS));

        VBox box = new VBox(12, title, overview, grouped, refHead, refs);
        box.setPadding(new Insets(14, 16, 14, 16));
        box.setStyle("-fx-background-color: #f8fafc; -fx-background-radius: 10; "
                + "-fx-border-color: #cbd5e1; -fx-border-radius: 10; -fx-border-width: 1px;");
        return box;
    }
}
