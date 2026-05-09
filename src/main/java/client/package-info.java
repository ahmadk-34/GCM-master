/**
 * JavaFX desktop client: login, catalog, city/map/tour UIs, staff tools, and TCP IO via {@link GCMClient}.
 * <p>
 * <b>Flow:</b> {@link ClientMain} starts the app; {@link ClientController} sends {@link common.ClientRequest}
 * messages and dispatches {@link common.ServerResponse} to screen-specific listeners. {@link Navigator}
 * manages the scene stack (Back/Home). Most screens wrap content in {@link BaseLayout} (top bar + body).
 * <p>
 * <b>Packages elsewhere:</b> {@code common} = shared DTOs and protocol; {@code server} = TCP server and persistence;
 * {@code ocsf} = low-level client/server sockets.
 */
package client;
