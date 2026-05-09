package server;

import common.ActivityReport;
import common.CityActivitySummary;
import common.DailyStatistics;
import jakarta.persistence.EntityManager;
import server.entity.CityEntity;
import server.entity.DailyStatisticsEntity;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

public class StatisticsRepository {

    /** Get or create today's stats entry for a city */
    public DailyStatisticsEntity getOrCreateToday(EntityManager em, int cityId) {
        LocalDate today = LocalDate.now();
        DailyStatisticsEntity stat = em.createQuery(
                "SELECT s FROM DailyStatisticsEntity s WHERE s.statDate = :date AND s.city.id = :cityId",
                DailyStatisticsEntity.class
        ).setParameter("date", today).setParameter("cityId", cityId)
                .getResultStream().findFirst().orElse(null);

        if (stat == null) {
            stat = new DailyStatisticsEntity();
            stat.setStatDate(today);
            stat.setCity(em.find(CityEntity.class, cityId));
            em.persist(stat);
        }
        return stat;
    }

    /** Increment a specific counter for today */
    public void incrementStat(int cityId, String field) {
        EntityManager em = JPAUtil.createEntityManager();
        try {
            em.getTransaction().begin();
            DailyStatisticsEntity stat = getOrCreateToday(em, cityId);
            switch (field) {
                case "purchase"     -> stat.incrementPurchases();
                case "subscription" -> stat.incrementSubscriptions();
                case "renewal"      -> stat.incrementRenewals();
                case "view"         -> stat.incrementViews();
                case "download"     -> stat.incrementDownloads();
            }
            em.getTransaction().commit();
        } catch (RuntimeException e) {
            if (em.getTransaction().isActive()) em.getTransaction().rollback();
            throw e;
        } finally {
            em.close();
        }
    }

    /** Generate activity report for a city (or all cities if cityId is null) */
    public ActivityReport getActivityReport(Integer cityId, String fromDate, String toDate) {
        try (EntityManager em = JPAUtil.createEntityManager()) {
            LocalDate from = (fromDate != null) ? LocalDate.parse(fromDate) : LocalDate.now().minusDays(30);
            LocalDate to = (toDate != null) ? LocalDate.parse(toDate) : LocalDate.now();

            String jpql = "SELECT s FROM DailyStatisticsEntity s JOIN FETCH s.city " +
                    "WHERE s.statDate >= :from AND s.statDate <= :to";
            if (cityId != null) jpql += " AND s.city.id = :cityId";
            jpql += " ORDER BY s.statDate";

            var query = em.createQuery(jpql, DailyStatisticsEntity.class)
                    .setParameter("from", from)
                    .setParameter("to", to);
            if (cityId != null) query.setParameter("cityId", cityId);

            List<DailyStatisticsEntity> stats = query.getResultList();

            ActivityReport report = new ActivityReport();
            report.setCityId(cityId);
            report.setFromDate(from.toString());
            report.setToDate(to.toString());

            long mapCount;
            if (cityId != null) {
                mapCount = em.createQuery(
                        "SELECT COUNT(m) FROM MapEntity m WHERE m.city.id = :cid", Long.class)
                        .setParameter("cid", cityId).getSingleResult();
            } else {
                mapCount = em.createQuery("SELECT COUNT(m) FROM MapEntity m", Long.class)
                        .getSingleResult();
            }
            report.setTotalMaps((int) Math.min(mapCount, Integer.MAX_VALUE));

            int totalPurchases = 0, totalSubs = 0, totalRenewals = 0, totalViews = 0, totalDownloads = 0;
            List<DailyStatistics> daily = new ArrayList<>();

            for (DailyStatisticsEntity s : stats) {
                totalPurchases += s.getPurchaseCount();
                totalSubs += s.getSubscriptionCount();
                totalRenewals += s.getRenewalCount();
                totalViews += s.getViewCount();
                totalDownloads += s.getDownloadCount();
            }

            report.setTotalOneTimePurchases(totalPurchases);
            report.setTotalSubscriptions(totalSubs);
            report.setTotalRenewals(totalRenewals);
            report.setTotalViews(totalViews);
            report.setTotalDownloads(totalDownloads);

            if (cityId == null) {
                daily.addAll(aggregateDailyByDateAllCities(stats));
                report.setDailyBreakdown(daily);
                report.setCitySummaries(buildCitySummaries(em, stats));
            } else {
                for (DailyStatisticsEntity s : stats) {
                    daily.add(new DailyStatistics(
                            s.getId(), s.getStatDate().toString(), s.getCity().getId(),
                            s.getCity().getName(), s.getPurchaseCount(), s.getSubscriptionCount(),
                            s.getRenewalCount(), s.getViewCount(), s.getDownloadCount()
                    ));
                }
                report.setDailyBreakdown(daily);
            }

            if (cityId != null && !stats.isEmpty()) {
                report.setCityName(stats.get(0).getCity().getName());
            }

            return report;
        }
    }

    /**
     * §8 — For “all cities”, sum daily rows that share a calendar day (avoids duplicate dates on charts).
     */
    private List<DailyStatistics> aggregateDailyByDateAllCities(List<DailyStatisticsEntity> stats) {
        Map<LocalDate, int[]> byDate = new TreeMap<>();
        for (DailyStatisticsEntity s : stats) {
            int[] row = byDate.computeIfAbsent(s.getStatDate(), d -> new int[5]);
            row[0] += s.getPurchaseCount();
            row[1] += s.getSubscriptionCount();
            row[2] += s.getRenewalCount();
            row[3] += s.getViewCount();
            row[4] += s.getDownloadCount();
        }
        List<DailyStatistics> out = new ArrayList<>();
        int syntheticId = 0;
        for (Map.Entry<LocalDate, int[]> e : byDate.entrySet()) {
            int[] r = e.getValue();
            out.add(new DailyStatistics(syntheticId++, e.getKey().toString(), 0, "(all cities)",
                    r[0], r[1], r[2], r[3], r[4]));
        }
        return out;
    }

    private List<CityActivitySummary> buildCitySummaries(EntityManager em, List<DailyStatisticsEntity> stats) {
        Map<Integer, CityAcc> byCity = new HashMap<>();
        for (DailyStatisticsEntity s : stats) {
            CityAcc a = byCity.computeIfAbsent(s.getCity().getId(), id -> new CityAcc(id, s.getCity().getName()));
            if (a.name == null || a.name.isBlank()) {
                a.name = s.getCity().getName();
            }
            a.oneTime += s.getPurchaseCount();
            a.subs += s.getSubscriptionCount();
            a.renewals += s.getRenewalCount();
            a.views += s.getViewCount();
            a.subscriberDownloads += s.getDownloadCount();
        }

        @SuppressWarnings("unchecked")
        List<Object[]> mapRows = em.createQuery(
                        "SELECT c.id, c.name, COUNT(m) FROM MapEntity m JOIN m.city c GROUP BY c.id, c.name")
                .getResultList();
        for (Object[] row : mapRows) {
            int cid = ((Number) row[0]).intValue();
            String nm = (String) row[1];
            int mc = ((Number) row[2]).intValue();
            CityAcc a = byCity.computeIfAbsent(cid, k -> new CityAcc(cid, nm));
            a.name = nm;
            a.mapCount = mc;
        }

        List<CityActivitySummary> list = new ArrayList<>();
        for (CityAcc a : byCity.values()) {
            list.add(new CityActivitySummary(a.cityId, a.name, a.mapCount,
                    a.oneTime, a.subs, a.renewals, a.views, a.subscriberDownloads));
        }
        list.sort(Comparator.comparing(CityActivitySummary::getCityName,
                Comparator.nullsFirst(Comparator.naturalOrder())));
        return list;
    }

    private static final class CityAcc {
        final int cityId;
        String name;
        int mapCount;
        int oneTime;
        int subs;
        int renewals;
        int views;
        int subscriberDownloads;

        CityAcc(int cityId, String name) {
            this.cityId = cityId;
            this.name = name;
        }
    }
}
