/**
 * Application logic layer: one controller per concern (cities, maps, auth, purchases, …). Each method is
 * invoked from {@link GCMServer} after a {@link common.MessageType} is decoded; controllers use
 * repositories (in the parent {@code server} package) and return {@link common.ServerResponse} data.
 * They enforce business rules; the server still checks role/access on many requests.
 */
package server.control;
