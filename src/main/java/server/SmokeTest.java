package server;

import common.*;
import ocsf.client.AbstractClient;

import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Headless check that the server answers key messages (run while server is up).
 * Usage: java -cp "target/classes:target/lib/*" server.SmokeTest [host] [port]
 */
public final class SmokeTest {

    private SmokeTest() {}

    public static void main(String[] args) throws Exception {
        String host = args.length > 0 ? args[0] : "127.0.0.1";
        int port = args.length > 1 ? Integer.parseInt(args[1]) : 5555;

        AtomicReference<ServerResponse> last = new AtomicReference<>();
        AtomicReference<CountDownLatch> latch = new AtomicReference<>(new CountDownLatch(1));

        AbstractClient client = new AbstractClient(host, port) {
            @Override
            protected void handleMessageFromServer(Object msg) {
                if (msg instanceof ServerResponse r) {
                    last.set(r);
                    CountDownLatch l = latch.get();
                    if (l != null) {
                        l.countDown();
                    }
                }
            }
        };

        client.openConnection();
        System.out.println("[SMOKE] Connected to " + host + ":" + port);

        rpc(client, latch, last, ClientRequest.browseCatalog(), "BROWSE_CATALOG");
        List<?> catalog = last.get().getDataAs();
        ok("BROWSE_CATALOG (" + (catalog != null ? catalog.size() : 0) + " cities)");

        rpc(client, latch, last, ClientRequest.login("customer1", "1234"), "LOGIN customer");
        LoginResponse cust = last.get().getDataAs();
        ok("LOGIN customer1 (id=" + cust.getUserId() + ")");

        rpc(client, latch, last, ClientRequest.getPurchaseHistory(cust.getUserId()), "GET_PURCHASE_HISTORY");
        ok("GET_PURCHASE_HISTORY");

        rpc(client, latch, last, ClientRequest.login("admin", "1234"), "LOGIN admin");
        if (!last.get().isSuccess()) {
            fail("LOGIN admin", last.get());
            return;
        }
        LoginResponse admin = last.get().getDataAs();
        int uid = admin.getUserId();
        ok("LOGIN admin (" + admin.getRole() + ")");

        rpc(client, latch, last, ClientRequest.getNotifications(uid), "GET_NOTIFICATIONS");
        List<Notification> notifs = last.get().getDataAs();
        ok("GET_NOTIFICATIONS (" + (notifs != null ? notifs.size() : 0) + ")");

        rpc(client, latch, last, ClientRequest.getPendingVersions(), "GET_PENDING_VERSIONS");
        List<CityVersion> versions = last.get().getDataAs();
        ok("GET_PENDING_VERSIONS (" + (versions != null ? versions.size() : 0) + ")");

        rpc(client, latch, last, ClientRequest.getPendingPrices(), "GET_PENDING_PRICES");
        List<City> prices = last.get().getDataAs();
        ok("GET_PENDING_PRICES (" + (prices != null ? prices.size() : 0) + ")");

        rpc(client, latch, last, ClientRequest.runDailyMaintenance(), "RUN_DAILY_MAINTENANCE");
        if (!last.get().isSuccess()) {
            fail("RUN_DAILY_MAINTENANCE", last.get());
            return;
        }
        ok("RUN_DAILY_MAINTENANCE: " + last.get().getMessage());

        rpc(client, latch, last, ClientRequest.countOpenServiceRequests(), "COUNT_OPEN_SERVICE_REQUESTS");
        ok("COUNT_OPEN_SERVICE_REQUESTS: " + last.get().getMessage());

        client.closeConnection();
        System.out.println("[SMOKE] All checks passed.");
    }

    private static void rpc(AbstractClient client, AtomicReference<CountDownLatch> latch,
                            AtomicReference<ServerResponse> last, ClientRequest req, String label)
            throws Exception {
        latch.set(new CountDownLatch(1));
        last.set(null);
        client.sendToServer(req);
        if (!latch.get().await(10, TimeUnit.SECONDS)) {
            System.err.println("[SMOKE] TIMEOUT: " + label);
            System.exit(1);
        }
        if (last.get() == null) {
            System.err.println("[SMOKE] NO RESPONSE: " + label);
            System.exit(1);
        }
        if (!last.get().isSuccess()) {
            fail(label, last.get());
        }
    }

    private static void ok(String msg) {
        System.out.println("[SMOKE] OK  " + msg);
    }

    private static void fail(String label, ServerResponse r) {
        System.err.println("[SMOKE] FAIL " + label + ": " + (r != null ? r.getMessage() : "no response"));
        System.exit(1);
    }
}
