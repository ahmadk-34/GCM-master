package common;

/**
 * Cross-cutting rules for the wire protocol — §9 / §11.
 * <p>
 * Keeps a <strong>single place</strong> to evolve which operations are public vs session-scoped when
 * adding {@link MessageType} values. The server still enforces authorization; this is also used on the
 * client to avoid useless round-trips and to give immediate feedback.
 */
public final class MessagePolicies {

    private MessagePolicies() {}

    /**
     * §9 — Catalog browsing and search are the only product functions allowed without an authenticated session
     * (plus auth lifecycle and registration).
     */
    public static boolean allowsWithoutAuthentication(MessageType type) {
        return switch (type) {
            case LOGIN,
                    LOGOUT,
                    REGISTER_CUSTOMER,
                    BROWSE_CATALOG,
                    SEARCH -> true;
            default -> false;
        };
    }
}
