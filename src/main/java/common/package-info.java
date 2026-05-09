/**
 * Shared contracts between client and server (no JavaFX, no JPA).
 * <ul>
 *   <li><b>Protocol:</b> {@link MessageType}, {@link ClientRequest}, {@link ServerResponse}</li>
 *   <li><b>Transport DTOs:</b> {@link City}, {@link CityMap}, {@link Tour}, user/purchase/request types, …</li>
 *   <li><b>Guards:</b> {@link MessagePolicies} — which requests are allowed before login</li>
 *   <li><b>Config:</b> {@link GcmConnectionSettings} — host/port from args and env</li>
 * </ul>
 */
package common;
