package common;

import java.util.List;

/**
 * §12 — <strong>Stage A</strong>: JavaFX thick client ↔ OCSF/TCP ↔ application server ↔ JDBC ↔ relational DB (LAN).
 * Settings are resolved in one place so <strong>Stage B</strong> (Internet) mainly changes deployment:
 * reachable hostnames/ports, firewall/VPN or TLS-wrapped sockets, and DB connectivity — not the domain model.
 * <p>
 * Resolution order: <strong>explicit CLI args first</strong>, then <strong>environment variables</strong>, then defaults.
 */
public final class GcmConnectionSettings {

    public static final int DEFAULT_TCP_PORT = 5555;

    private GcmConnectionSettings() {}

    /** Server {@code main} args: optional {@code [port]}. */
    public static int resolveServerListenPort(String[] mainArgs) {
        int p = DEFAULT_TCP_PORT;
        if (mainArgs != null && mainArgs.length >= 1 && !mainArgs[0].isBlank()) {
            p = Integer.parseInt(mainArgs[0].trim());
        } else {
            String env = System.getenv("GCM_SERVER_PORT");
            if (env != null && !env.isBlank()) {
                p = Integer.parseInt(env.trim());
            }
        }
        validatePort(p);
        return p;
    }

    /**
     * JavaFX raw application parameters: {@code [host] [port]} (optional).
     */
    public static String resolveClientServerHost(List<String> rawFxArgs) {
        if (rawFxArgs != null && !rawFxArgs.isEmpty() && !rawFxArgs.get(0).isBlank()) {
            return rawFxArgs.get(0).trim();
        }
        String env = System.getenv("GCM_SERVER_HOST");
        if (env != null && !env.isBlank()) {
            return env.trim();
        }
        // 127.0.0.1 avoids macOS localhost → IPv6-only quirks with some JDK/server sockets.
        return "127.0.0.1";
    }

    public static int resolveClientServerPort(List<String> rawFxArgs) {
        int p = DEFAULT_TCP_PORT;
        if (rawFxArgs != null && rawFxArgs.size() >= 2 && !rawFxArgs.get(1).isBlank()) {
            p = Integer.parseInt(rawFxArgs.get(1).trim());
        } else {
            String env = System.getenv("GCM_SERVER_PORT");
            if (env != null && !env.isBlank()) {
                p = Integer.parseInt(env.trim());
            }
        }
        validatePort(p);
        return p;
    }

    private static void validatePort(int p) {
        if (p < 1 || p > 65535) {
            throw new IllegalArgumentException("Invalid TCP port: " + p);
        }
    }
}
