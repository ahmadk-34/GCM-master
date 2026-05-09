package server.report;

import common.ActivityReport;
import server.StatisticsRepository;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

/**
 * §8 — Central registry for analytical reports. Adding a report is one registration + a {@link ReportProducer}.
 * §11 — Prefer extending systems through small registries and interfaces so behavior can change without
 * rewriting the core server switch.
 */
public final class ManagedReports {

    @FunctionalInterface
    public interface ReportProducer {
        ActivityReport produce(Integer cityId, String fromDate, String toDate);
    }

    private final Map<String, ReportProducer> producers = new LinkedHashMap<>();

    public ManagedReports(StatisticsRepository statisticsRepository) {
        register("ACTIVITY", statisticsRepository::getActivityReport);
    }

    public void register(String reportKey, ReportProducer producer) {
        producers.put(reportKey.toUpperCase(), producer);
    }

    public ActivityReport run(String reportKey, Integer cityId, String fromDate, String toDate) {
        ReportProducer p = producers.get(reportKey.toUpperCase());
        if (p == null) {
            throw new IllegalArgumentException("Unknown report: " + reportKey
                    + " (known: " + producers.keySet() + ")");
        }
        return p.produce(cityId, fromDate, toDate);
    }

    public Set<String> keys() {
        return producers.keySet();
    }
}
