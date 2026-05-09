package server.control;

import common.ActivityReport;
import server.StatisticsRepository;
import server.report.ManagedReports;

/**
 * Manager analytics facade: delegates to {@link ManagedReports} so new report keys stay plug-in style.
 */
public class ReportController {

    private final StatisticsRepository statsRepo = new StatisticsRepository();
    private final ManagedReports managedReports = new ManagedReports(statsRepo);

    public ActivityReport getActivityReport(Integer cityId, String fromDate, String toDate) {
        return managedReports.run("ACTIVITY", cityId, fromDate, toDate);
    }

    /** Extension point for future report keys without changing {@link #getActivityReport}. */
    public ActivityReport getReport(String reportKey, Integer cityId, String fromDate, String toDate) {
        return managedReports.run(reportKey, cityId, fromDate, toDate);
    }
}
