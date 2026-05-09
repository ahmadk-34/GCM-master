package client;

import common.ActivityReport;
import common.CityActivitySummary;
import common.MessageType;
import javafx.geometry.Insets;
import javafx.scene.Parent;
import javafx.scene.chart.*;
import javafx.scene.control.*;
import javafx.scene.control.cell.PropertyValueFactory;
import javafx.scene.layout.*;

/**
 * Manager activity report for one city or all cities: loads {@link ActivityReport}, renders summary + histograms,
 * and in all-cities mode shows a per-city breakdown table.
 */
public class CityReportView {

    private final Navigator nav;
    private final ClientController controller;
    private final Integer cityId;  // null = all cities

    public CityReportView(Navigator nav, ClientController controller, Integer cityId) {
        this.nav = nav;
        this.controller = controller;
        this.cityId = cityId;
    }

    public Parent getRoot() {
        String titleText = cityId != null ? "City Report (ID: " + cityId + ")" : "All Cities Report";
        Label title = new Label(titleText);
        title.getStyleClass().add("title-label");

        Label status = new Label("Loading report...");
        status.getStyleClass().add("status-label");

        VBox chartArea = new VBox(16);
        chartArea.setPadding(new Insets(8));

        DatePicker fromDate = new DatePicker();
        fromDate.setPromptText("From");
        DatePicker toDate = new DatePicker();
        toDate.setPromptText("To");

        Button refreshBtn = new Button("Refresh");
        refreshBtn.getStyleClass().add("primary-btn");
        refreshBtn.setOnAction(e -> {
            String from = fromDate.getValue() != null ? fromDate.getValue().toString() : null;
            String to = toDate.getValue() != null ? toDate.getValue().toString() : null;
            controller.requestActivityReport(cityId, from, to);
        });

        HBox filters = new HBox(10, fromDate, toDate, refreshBtn);

        controller.addListener("CITY_REPORT", MessageType.GET_ACTIVITY_REPORT, resp -> {
            if (resp.isSuccess()) {
                ActivityReport report = resp.getDataAs();
                chartArea.getChildren().clear();

                Label cap = new Label(String.format(
                        "Period %s — %s  |  Maps: %d  |  One-time: %d  |  Subs: %d  |  Renewals: %d  |  Views: %d  |  Subscriber downloads: %d",
                        report.getFromDate(), report.getToDate(),
                        report.getTotalMaps(), report.getTotalOneTimePurchases(),
                        report.getTotalSubscriptions(), report.getTotalRenewals(),
                        report.getTotalViews(), report.getTotalDownloads()));
                cap.setWrapText(true);
                cap.getStyleClass().add("status-label");

                CategoryAxis x = new CategoryAxis();
                NumberAxis y = new NumberAxis();
                BarChart<String, Number> bar = new BarChart<>(x, y);
                bar.setTitle("Totals histogram");
                bar.setPrefHeight(380);
                bar.getStyleClass().add("activity-report-chart");
                bar.setLegendVisible(false);

                XYChart.Series<String, Number> s = new XYChart.Series<>();
                s.setName("Count");
                s.getData().add(new XYChart.Data<>("Maps", report.getTotalMaps()));
                s.getData().add(new XYChart.Data<>("One-time", report.getTotalOneTimePurchases()));
                s.getData().add(new XYChart.Data<>("Subscriptions", report.getTotalSubscriptions()));
                s.getData().add(new XYChart.Data<>("Renewals", report.getTotalRenewals()));
                s.getData().add(new XYChart.Data<>("Views", report.getTotalViews()));
                s.getData().add(new XYChart.Data<>("Subscr. downloads", report.getTotalDownloads()));
                bar.getData().add(s);

                Label totalsNote = new Label(
                        "Each bar is a different total for the period (read the label under the bar). "
                                + "A single color is used because these are not the same kind of event.");
                totalsNote.setWrapText(true);
                totalsNote.setMaxWidth(880);
                totalsNote.setStyle("-fx-font-size: 11px; -fx-text-fill: #64748b;");

                chartArea.getChildren().addAll(cap, bar, totalsNote);

                if (report.getCitySummaries() != null && !report.getCitySummaries().isEmpty()) {
                    TableView<CityActivitySummary> table = new TableView<>();
                    table.getStyleClass().add("pretty-table");
                    table.setPrefHeight(Math.min(320, 48 + report.getCitySummaries().size() * 28));

                    TableColumn<CityActivitySummary, String> nm = new TableColumn<>("City");
                    nm.setCellValueFactory(new PropertyValueFactory<>("cityName"));
                    nm.setPrefWidth(140);
                    TableColumn<CityActivitySummary, Integer> mc = new TableColumn<>("Maps");
                    mc.setCellValueFactory(new PropertyValueFactory<>("mapCount"));
                    TableColumn<CityActivitySummary, Integer> ot = new TableColumn<>("One-time");
                    ot.setCellValueFactory(new PropertyValueFactory<>("oneTimePurchases"));
                    TableColumn<CityActivitySummary, Integer> su = new TableColumn<>("Subs");
                    su.setCellValueFactory(new PropertyValueFactory<>("subscriptions"));
                    TableColumn<CityActivitySummary, Integer> re = new TableColumn<>("Renewals");
                    re.setCellValueFactory(new PropertyValueFactory<>("renewals"));
                    TableColumn<CityActivitySummary, Integer> vi = new TableColumn<>("Views");
                    vi.setCellValueFactory(new PropertyValueFactory<>("views"));
                    TableColumn<CityActivitySummary, Integer> dd = new TableColumn<>("Subscr. DL");
                    dd.setCellValueFactory(new PropertyValueFactory<>("subscriberMapDownloads"));
                    table.getColumns().addAll(nm, mc, ot, su, re, vi, dd);
                    table.getItems().setAll(report.getCitySummaries());
                    chartArea.getChildren().add(table);
                }

                if (report.getDailyBreakdown() != null && !report.getDailyBreakdown().isEmpty()) {
                    CategoryAxis dx = new CategoryAxis();
                    NumberAxis dy = new NumberAxis();
                    BarChart<String, Number> daily = new BarChart<>(dx, dy);
                    daily.setTitle("Daily activity");
                    daily.setPrefHeight(400);
                    daily.getStyleClass().addAll("activity-report-chart", "activity-daily-chart");
                    daily.setLegendVisible(true);
                    XYChart.Series<String, Number> p = new XYChart.Series<>();
                    p.setName("One-time");
                    XYChart.Series<String, Number> sub = new XYChart.Series<>();
                    sub.setName("Subscriptions");
                    XYChart.Series<String, Number> ren = new XYChart.Series<>();
                    ren.setName("Renewals");
                    XYChart.Series<String, Number> v = new XYChart.Series<>();
                    v.setName("Views");
                    XYChart.Series<String, Number> d = new XYChart.Series<>();
                    d.setName("Subscr. downloads");
                    for (var day : report.getDailyBreakdown()) {
                        String dayLabel = day.getDate();
                        p.getData().add(new XYChart.Data<>(dayLabel, day.getPurchaseCount()));
                        sub.getData().add(new XYChart.Data<>(dayLabel, day.getSubscriptionCount()));
                        ren.getData().add(new XYChart.Data<>(dayLabel, day.getRenewalCount()));
                        v.getData().add(new XYChart.Data<>(dayLabel, day.getViewCount()));
                        d.getData().add(new XYChart.Data<>(dayLabel, day.getDownloadCount()));
                    }
                    daily.getData().addAll(p, sub, ren, v, d);
                    VBox dailyBlock = new VBox(10, daily, ReportLegend.dailyActivityLegend());
                    chartArea.getChildren().add(dailyBlock);
                }

                status.setText("Report loaded");
            }
        });

        controller.setOnStatus("CITY_REPORT", status::setText);
        controller.requestActivityReport(cityId, null, null);

        ScrollPane scroll = new ScrollPane(chartArea);
        scroll.setFitToWidth(true);
        scroll.setMinHeight(320);

        VBox content = new VBox(12, title, status, filters, scroll);
        content.setPadding(new Insets(24));

        return new BaseLayout(nav, controller, "Reports", BaseLayout.wrapScrollable(content, true)).getRoot();
    }
}
