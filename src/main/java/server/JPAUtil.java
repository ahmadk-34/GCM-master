package server;

import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;
import jakarta.persistence.Persistence;

import java.util.HashMap;
import java.util.Map;

/**
 * Singleton {@link EntityManagerFactory} for the {@code gcmPU} persistence unit. Repositories call
 * {@link #createEntityManager()} per unit of work and close it in try-with-resources. JDBC URL and credentials
 * override {@code persistence.xml} from {@code GCM_DB_*} environment variables.
 */
public final class JPAUtil {

    private static final String PERSISTENCE_UNIT_NAME = "gcmPU";
    private static final EntityManagerFactory emf = buildEMF();

    private JPAUtil() {}

    /** Builds EMF using env vars (defaults suit local MySQL). */
    private static EntityManagerFactory buildEMF() {

        // Defaults (when server runs on same computer as DB)
        String dbHost = System.getenv().getOrDefault("GCM_DB_HOST", "localhost");
        String dbPort = System.getenv().getOrDefault("GCM_DB_PORT", "3306");
        String dbName = System.getenv().getOrDefault("GCM_DB_NAME", "gcm");
        String dbUser = System.getenv().getOrDefault("GCM_DB_USER", "gcm_user");
        String dbPass = System.getenv().getOrDefault("GCM_DB_PASS", "StrongPass123!");

        String url = "jdbc:mysql://" + dbHost + ":" + dbPort + "/" + dbName
                + "?useSSL=false&serverTimezone=UTC&allowPublicKeyRetrieval=true";

        Map<String, String> props = new HashMap<>();
        props.put("jakarta.persistence.jdbc.url", url);
        props.put("jakarta.persistence.jdbc.user", dbUser);
        props.put("jakarta.persistence.jdbc.password", dbPass);

        System.out.println("[SERVER] DB URL = " + url);

        return Persistence.createEntityManagerFactory(PERSISTENCE_UNIT_NAME, props);
    }

    public static EntityManager createEntityManager() {
        return emf.createEntityManager();
    }

    public static void shutdown() {
        if (emf.isOpen()) {
            emf.close();
        }
    }
}
