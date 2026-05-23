package server;

import common.GcmConnectionSettings;
import java.net.BindException;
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
            System.out.println("[SERVER] Press Ctrl+C in this window to stop the server.");

            // Start scheduled tasks
            startScheduledTasks(server);

            // Stay alive even if the OCSF accept thread stops (scheduled tasks are not enough alone).
            Object keepAlive = new Object();
            synchronized (keepAlive) {
                keepAlive.wait();
            }

        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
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

                DailyMaintenanceTasks.Result r = DailyMaintenanceTasks.run();
                System.out.println("[SCHEDULER] Reminders sent: " + r.remindersSent()
                        + ", subscriptions deactivated: " + r.subscriptionsDeactivated());
                System.out.println("[SCHEDULER] Daily tasks complete.");
            } catch (Exception e) {
                System.err.println("[SCHEDULER] Error in daily task: " + e.getMessage());
                e.printStackTrace();
            }
        }, 1, 24 * 60, TimeUnit.MINUTES); // Initial delay: 1 min, then every 24 hours

        System.out.println("[SERVER] Scheduled tasks started");
    }
}
