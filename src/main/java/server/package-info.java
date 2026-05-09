/**
 * Server process: OCSF {@link GCMServer} accepts TCP connections, routes {@link common.ClientRequest}
 * payloads to {@link server.control} controllers, which call {@code *Repository} classes for JPA/MySQL access.
 * <p>
 * {@link ServerMain} is the JVM entry point (listen port, scheduled jobs, shutdown). {@link JPAUtil}
 * builds the {@code EntityManagerFactory} from {@code persistence.xml} and environment variables ({@code GCM_DB_*}).
 * <p>
 * Optional startup: {@link EuropeanCitiesBootstrap} can insert demo European cities when the DB already has
 * a manager user. Media tooling lives under {@link server.seed}.
 */
package server;
