package server;

import common.GcmConnectionSettings;
import server.entity.PurchaseEntity;

import java.net.BindException;
import java.util.List;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

/**
 * Server JVM entry: parse listen port from args/env, construct {@link GCMServer}, register shutdown hook for JPA,
 * listen for clients, and start periodic jobs (subscription expiry, etc.).
 */
public class ServerMain {

    public static void main(String[] args) {
        int port = GcmConnectionSettings.resolveServerListenPort(args);
        GCMServer server = new GCMServer(port);
        server.bootstrapEuropeanCatalog();

        // Clean shutdown
        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            System.out.println("[SERVER] Shutting down...");
            JPAUtil.shutdown();
        }));

        try {
            server.listen();
            System.out.println("[SERVER] Listening on TCP port " + port + " (Stage A: use server LAN IP from clients)");

            // Start scheduled tasks
            startScheduledTasks(server);

        } catch (BindException e) {
            System.err.println("[SERVER] Port " + port + " is already in use — another process (often another GCM server) is listening.");
            System.err.println("  Fix: close that server window, or kill the process holding the port.");
            System.err.println("  Windows:  netstat -ano | findstr :" + port + "   then  taskkill /PID <pid> /F");
            System.err.println("  Or use a free port:  java -jar <server.jar> 5556  then connect the client to that port.");
            System.err.println("  Or set env:  GCM_SERVER_PORT=5556");
            System.exit(1);
        } catch (Exception e) {
            e.printStackTrace();
            System.exit(1);
        }
    }

    /**
     * Background tasks that run periodically:
     * 1. Check for expiring subscriptions (3 days before) -> in-app notifications
     * 2. Deactivate expired subscriptions
     */
    private static void startScheduledTasks(GCMServer server) {
        ScheduledExecutorService scheduler = Executors.newScheduledThreadPool(1);

        // Run daily at fixed rate (first run after 1 minute, then every 24 hours)
        scheduler.scheduleAtFixedRate(() -> {
            try {
                System.out.println("[SCHEDULER] Running daily tasks...");

                PurchaseRepository purchaseRepo = new PurchaseRepository();
                NotificationRepository notifRepo = new NotificationRepository();

                // 1. Send reminders for subscriptions expiring in 3 days
                List<PurchaseEntity> expiring = purchaseRepo.findExpiringSubscriptions(3);
                for (PurchaseEntity p : expiring) {
                    int userId = p.getCustomer().getUser().getId();
                    String cityName = p.getCity().getName();
                    String message = "Your subscription to '" + cityName +
                            "' expires in 3 days (on " + p.getExpiryDate() + "). " +
                            "Renew now to get a 10% discount!";

                    notifRepo.createNotification(userId, message, "EXPIRY_REMINDER");
                    purchaseRepo.markExpiryReminderSent(p.getId());
                }

                // 2. Deactivate expired subscriptions
                int deactivated = purchaseRepo.deactivateExpired();
                if (deactivated > 0) {
                    System.out.println("[SCHEDULER] Deactivated " + deactivated + " expired subscriptions");
                }

                System.out.println("[SCHEDULER] Daily tasks complete.");
            } catch (Exception e) {
                System.err.println("[SCHEDULER] Error in daily task: " + e.getMessage());
                e.printStackTrace();
            }
        }, 1, 24 * 60, TimeUnit.MINUTES); // Initial delay: 1 min, then every 24 hours

        System.out.println("[SERVER] Scheduled tasks started");
    }
}
