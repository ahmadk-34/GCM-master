package server;

import server.entity.PurchaseEntity;

import java.util.List;

/**
 * Subscription expiry reminders and deactivation — shared by the server scheduler and
 * the company-manager “run maintenance now” action (useful for demos).
 */
public final class DailyMaintenanceTasks {

    public record Result(int remindersSent, int subscriptionsDeactivated) {}

    private DailyMaintenanceTasks() {}

    public static Result run() {
        PurchaseRepository purchaseRepo = new PurchaseRepository();
        NotificationRepository notifRepo = new NotificationRepository();

        int reminders = 0;
        List<PurchaseEntity> expiring = purchaseRepo.findExpiringSubscriptions(3);
        for (PurchaseEntity p : expiring) {
            int userId = p.getCustomer().getUser().getId();
            String cityName = p.getCity().getName();
            String message = "Your subscription to '" + cityName +
                    "' expires in 3 days (on " + p.getExpiryDate() + "). " +
                    "Renew now to get a 10% discount!";
            notifRepo.createNotification(userId, message, "EXPIRY_REMINDER");
            purchaseRepo.markExpiryReminderSent(p.getId());
            reminders++;
        }

        int deactivated = purchaseRepo.deactivateExpired();
        return new Result(reminders, deactivated);
    }
}
