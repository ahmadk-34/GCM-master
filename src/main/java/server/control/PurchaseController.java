package server.control;

import common.Purchase;
import server.PurchaseRepository;
import server.PurchaseRepository.DownloadSlotResult;
import server.PurchaseRepository.OneTimePurchaseResult;
import server.StatisticsRepository;

import java.util.List;

/**
 * Customer purchases: history, one-time vs subscription, renewals, download-slot rules for subscribers,
 * and hooks into {@link StatisticsRepository} for analytics side-effects.
 */
public class PurchaseController {

    private final PurchaseRepository purchaseRepo = new PurchaseRepository();
    private final StatisticsRepository statsRepo = new StatisticsRepository();

    public List<Purchase> getPurchaseHistory(int userId) {
        return purchaseRepo.getPurchasesByUser(userId);
    }

    public List<Purchase> getActivePurchases(int userId) {
        return purchaseRepo.getActivePurchases(userId);
    }

    public OneTimePurchaseResult purchaseOneTime(int userId, int cityId) {
        OneTimePurchaseResult r = purchaseRepo.purchaseOneTimeResult(userId, cityId);
        statsRepo.incrementStat(cityId, "purchase");
        return r;
    }

    public int purchaseSubscription(int userId, int cityId, int months) {
        int id = purchaseRepo.purchaseSubscription(userId, cityId, months);
        statsRepo.incrementStat(cityId, "subscription");
        return id;
    }

    public int renewSubscription(int purchaseId) {
        int[] result = purchaseRepo.renewSubscription(purchaseId);
        int newId = result[0];
        int cityId = result[1];
        statsRepo.incrementStat(cityId, "renewal");
        return newId;
    }

    public void cancelSubscription(int userId, int purchaseId) {
        purchaseRepo.cancelSubscription(userId, purchaseId);
    }

    public boolean hasAccess(int userId, int cityId) {
        return purchaseRepo.hasAccess(userId, cityId);
    }

    /** Active one-time purchase for this city (download rules: one archive/visit-list slot per map vs subscription unlimited). */
    public boolean hasActiveOneTimePurchase(int userId, int cityId) {
        return purchaseRepo.hasActiveOneTimePurchase(userId, cityId);
    }

    public boolean tryConsumeArchiveDownloadSlot(int userId, int cityId) {
        return purchaseRepo.tryConsumeArchiveDownloadSlot(userId, cityId);
    }

    public boolean tryConsumeDownloadSlot(int userId, int cityId, int mapId, String kind) {
        return purchaseRepo.tryConsumeDownloadSlot(userId, cityId, mapId, kind);
    }

    public DownloadSlotResult tryConsumeDownloadSlotResult(int userId, int cityId, int mapId, String kind) {
        return purchaseRepo.tryConsumeDownloadSlotResult(userId, cityId, mapId, kind);
    }
}
