package client;

import common.ActivityReport;
import common.City;
import common.CityActivitySummary;
import common.MessageType;
import javafx.geometry.Insets;
import javafx.scene.Parent;
import javafx.scene.chart.BarChart;
import javafx.scene.chart.CategoryAxis;
import javafx.scene.chart.NumberAxis;
import javafx.scene.chart.XYChart;
import javafx.scene.control.*;
import javafx.scene.layout.*;

import java.util.List;

/**
 * Manager dashboard with activity overview and histogram charts.
 */
public class DashboardView {

    private final Navigator nav;
    private final ClientController controller;
    private final VBox chartsArea = new VBox(16);

    public DashboardView(Navigator nav, ClientController controller) {
        this.nav = nav;
        this.controller = controller;
    }

    public Parent getRoot() {
        Label title = new Label("Manager Dashboard");
        title.getStyleClass().add("title-label");

        Label status = new Label();
        status.getStyleClass().add("status-label");

        // City selection
        ComboBox<City> cityBox = new ComboBox<>();
        cityBox.setPromptText("Select city (or leave empty for all)");
        cityBox.setPrefWidth(300);
        DraftUi.applyCityComboDraftAware(cityBox);

        DatePicker fromDate = new DatePicker();
        fromDate.setPromptText("From date");

        DatePicker toDate = new DatePicker();
        toDate.setPromptText("To date");

        Button loadBtn = new Button("Load Report");
        loadBtn.getStyleClass().add("primary-btn");
        loadBtn.setOnAction(e -> {
            Integer cityId = cityBox.getValue() != null ? cityBox.getValue().getId() : null;
            String from = fromDate.getValue() != null ? fromDate.getValue().toString() : null;
            String to = toDate.getValue() != null ? toDate.getValue().toString() : null;
            controller.requestActivityReport(cityId, from, to);
        });

        Button allCitiesBtn = new Button("All Cities Report");
        allCitiesBtn.getStyleClass().add("secondary-btn");
        allCitiesBtn.setOnAction(e -> controller.requestDailyStats());

        HBox filters = new HBox(10, cityBox, fromDate, toDate, loadBtn, allCitiesBtn);

        VBox readingGuide = ReportLegend.dashboardReadingGuide();
        readingGuide.setMaxWidth(Double.MAX_VALUE);

        ScrollPane scroll = new ScrollPane(chartsArea);
        scroll.setFitToWidth(true);
        scroll.setMinHeight(320);

        // Load cities for dropdown
        controller.addListener("DASHBOARD", MessageType.GET_CITIES, resp -> {
            if (resp.isSuccess()) {
                List<City> cities = resp.getDataAs();
                cityBox.getItems().setAll(cities);
            }
        });

        controller.addListener("DASHBOARD", MessageType.GET_ACTIVITY_REPORT, resp -> {
            if (resp.isSuccess()) {
                ActivityReport report = resp.getDataAs();
                renderReport(report);
                status.setText("Report loaded");
            }
        });

        controller.addListener("DASHBOARD", MessageType.GET_DAILY_STATS, resp -> {
            if (resp.isSuccess()) {
                ActivityReport report = resp.getDataAs();
                renderReport(report);
                status.setText("All cities report loaded");
            }
        });

        controller.setOnStatus("DASHBOARD", status::setText);
        status.setText("Loading all cities report…");
        controller.requestCities();
        controller.requestDailyStats();

        VBox content = new VBox(14, title, status, filters, readingGuide, scroll);
        content.setPadding(new Insets(24));

        return new BaseLayout(nav, controller, "Dashboard", BaseLayout.wrapScrollable(content, true)).getRoot();
    }

    private void renderReport(ActivityReport report) {
        chartsArea.getChildren().clear();

        String reportTitle = report.getCityName() != null ?
                "Report for: " + report.getCityName() : "All Cities Report";
        Label titleLabel = new Label(reportTitle + " (" + report.getFromDate() + " to " + report.getToDate() + ")");
        titleLabel.getStyleClass().add("title-label");

        // Summary
        Label summary = new Label(String.format(
                "Maps (archive): %d  |  One-time: %d  |  Subscriptions: %d  |  Renewals: %d  |  Views: %d  |  Subscriber map downloads: %d",
                report.getTotalMaps(), report.getTotalOneTimePurchases(), report.getTotalSubscriptions(),
                report.getTotalRenewals(), report.getTotalViews(), report.getTotalDownloads()));

        // Bar chart
        CategoryAxis xAxis = new CategoryAxis();
        xAxis.setLabel("Metric");
        NumberAxis yAxis = new NumberAxis();
        yAxis.setLabel("Count");

        BarChart<String, Number> chart = new BarChart<>(xAxis, yAxis);
        chart.setTitle("Activity Overview");
        chart.setPrefHeight(400);
        chart.getStyleClass().add("activity-report-chart");
        chart.setLegendVisible(false);

        XYChart.Series<String, Number> series = new XYChart.Series<>();
        series.setName("Totals");
        series.getData().add(new XYChart.Data<>("Maps", report.getTotalMaps()));
        series.getData().add(new XYChart.Data<>("One-Time Purchases", report.getTotalOneTimePurchases()));
        series.getData().add(new XYChart.Data<>("Subscriptions", report.getTotalSubscriptions()));
        series.getData().add(new XYChart.Data<>("Renewals", report.getTotalRenewals()));
        series.getData().add(new XYChart.Data<>("Views", report.getTotalViews()));
        series.getData().add(new XYChart.Data<>("Subscriber downloads", report.getTotalDownloads()));
        chart.getData().add(series);

        Label totalsNote = new Label(
                "Each bar is a different metric for the period (see the category names on the axis). "
                        + "One color is intentional — compare heights, not hues.");
        totalsNote.setWrapText(true);
        totalsNote.setMaxWidth(880);
        totalsNote.setStyle("-fx-font-size: 11px; -fx-text-fill: #64748b;");

        if (report.getCitySummaries() != null && !report.getCitySummaries().isEmpty()) {
            BarChart<String, Number> byCity = new BarChart<>(new CategoryAxis(), new NumberAxis());
            byCity.getXAxis().setLabel("City");
            ((NumberAxis) byCity.getYAxis()).setLabel("Count");
            byCity.setTitle("Per city (period totals) — §8 activity");
            byCity.setPrefHeight(420);
            byCity.getStyleClass().addAll("activity-report-chart", "activity-by-city-chart");
            byCity.setLegendVisible(true);

            XYChart.Series<String, Number> m = new XYChart.Series<>();
            m.setName("Maps");
            XYChart.Series<String, Number> ot = new XYChart.Series<>();
            ot.setName("One-time");
            XYChart.Series<String, Number> su = new XYChart.Series<>();
            su.setName("Subscriptions");
            XYChart.Series<String, Number> re = new XYChart.Series<>();
            re.setName("Renewals");
            XYChart.Series<String, Number> vi = new XYChart.Series<>();
            vi.setName("Views");
            XYChart.Series<String, Number> dl = new XYChart.Series<>();
            dl.setName("Subscr. downloads");

            for (CityActivitySummary c : report.getCitySummaries()) {
                String label = c.getCityName() != null ? c.getCityName() : ("#" + c.getCityId());
                m.getData().add(new XYChart.Data<>(label, c.getMapCount()));
                ot.getData().add(new XYChart.Data<>(label, c.getOneTimePurchases()));
                su.getData().add(new XYChart.Data<>(label, c.getSubscriptions()));
                re.getData().add(new XYChart.Data<>(label, c.getRenewals()));
                vi.getData().add(new XYChart.Data<>(label, c.getViews()));
                dl.getData().add(new XYChart.Data<>(label, c.getSubscriberMapDownloads()));
            }
            byCity.getData().addAll(m, ot, su, re, vi, dl);
            VBox byCityBlock = new VBox(10, byCity, ReportLegend.perCityGroupedLegend());
            chartsArea.getChildren().addAll(titleLabel, summary, chart, totalsNote, byCityBlock);
        } else {
            chartsArea.getChildren().addAll(titleLabel, summary, chart, totalsNote);
        }

        // Daily breakdown (single-city: per day; all cities: totals per day)
        if (report.getDailyBreakdown() != null && !report.getDailyBreakdown().isEmpty()) {
            CategoryAxis xAxis2 = new CategoryAxis();
            xAxis2.setLabel("Date");
            NumberAxis yAxis2 = new NumberAxis();
            yAxis2.setLabel("Count");

            BarChart<String, Number> dailyChart = new BarChart<>(xAxis2, yAxis2);
            dailyChart.setTitle("Daily histogram (one-time, subscriptions, renewals, views, subscriber downloads)");
            dailyChart.setPrefHeight(400);
            dailyChart.getStyleClass().addAll("activity-report-chart", "activity-daily-chart");
            dailyChart.setLegendVisible(true);

            XYChart.Series<String, Number> purchaseSeries = new XYChart.Series<>();
            purchaseSeries.setName("One-time purchases");
            XYChart.Series<String, Number> subSeries = new XYChart.Series<>();
            subSeries.setName("Subscriptions");
            XYChart.Series<String, Number> renewSeries = new XYChart.Series<>();
            renewSeries.setName("Renewals");
            XYChart.Series<String, Number> viewSeries = new XYChart.Series<>();
            viewSeries.setName("Views");
            XYChart.Series<String, Number> dlSeries = new XYChart.Series<>();
            dlSeries.setName("Subscriber downloads");

            for (var d : report.getDailyBreakdown()) {
                purchaseSeries.getData().add(new XYChart.Data<>(d.getDate(), d.getPurchaseCount()));
                subSeries.getData().add(new XYChart.Data<>(d.getDate(), d.getSubscriptionCount()));
                renewSeries.getData().add(new XYChart.Data<>(d.getDate(), d.getRenewalCount()));
                viewSeries.getData().add(new XYChart.Data<>(d.getDate(), d.getViewCount()));
                dlSeries.getData().add(new XYChart.Data<>(d.getDate(), d.getDownloadCount()));
            }

            dailyChart.getData().addAll(purchaseSeries, subSeries, renewSeries, viewSeries, dlSeries);
            chartsArea.getChildren().add(new VBox(10, dailyChart, ReportLegend.dailyActivityLegend()));
        }
    }
}
