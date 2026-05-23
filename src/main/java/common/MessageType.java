package common;

/**
 * Wire protocol discriminator: every {@link ClientRequest} and {@link ServerResponse} carries one of these values.
 * The server {@code switch}es on it; the client routes responses to listeners by type. Names are grouped by domain below.
 */
public enum MessageType {

    // ── Authentication & Session ──
    LOGIN,
    LOGOUT,
    REGISTER_CUSTOMER,
    GET_MY_PROFILE,
    UPDATE_MY_PROFILE,
    CHANGE_MY_PASSWORD,

    // ── City Management ──
    GET_CITIES,
    GET_CITY,
    CREATE_CITY,
    UPDATE_CITY,

    // ── Map Management ──
    GET_MAPS_BY_CITY,
    ADD_MAP,
    UPDATE_MAP,
    /** Record that an external cartography system published a new basemap; notifies GCM editorial staff. */
    NOTIFY_EXTERNAL_MAP_UPDATE,

    // ── Points of Interest ──
    GET_POIS_BY_MAP,
    GET_POIS_BY_CITY,
    ADD_POI,
    UPDATE_POI,
    DELETE_POI,
    GET_POI_PLACES_BY_CITY,
    ADD_POI_PLACEMENT,

    // ── Categories ──
    GET_CATEGORIES,
    ADD_CATEGORY,

    // ── Tours ──
    GET_TOURS_BY_CITY,
    ADD_TOUR,
    UPDATE_TOUR,
    DELETE_TOUR,

    // ── Version Management ──
    GET_PENDING_VERSIONS,
    GET_VERSION_DETAIL,
    SUBMIT_VERSION,
    APPROVE_VERSION,
    REJECT_VERSION,

    // ── Map removal (approval) ──
    REQUEST_MAP_DELETE,
    GET_PENDING_MAP_DELETIONS,
    APPROVE_MAP_DELETION,
    REJECT_MAP_DELETION,

    // ── City removal (approval) ──
    REQUEST_CITY_DELETE,
    GET_PENDING_CITY_DELETIONS,
    APPROVE_CITY_DELETION,
    REJECT_CITY_DELETION,

    // ── Customer visibility (company manager) ──
    SET_CITY_CUSTOMER_VISIBILITY,
    SET_MAP_CUSTOMER_VISIBILITY,

    // ── Service inbox ──
    COUNT_OPEN_SERVICE_REQUESTS,

    // ── Catalog & Search ──
    BROWSE_CATALOG,
    SEARCH,

    // ── Purchases ──
    PURCHASE_ONE_TIME,
    PURCHASE_SUBSCRIPTION,
    RENEW_SUBSCRIPTION,
    CANCEL_SUBSCRIPTION,
    GET_PURCHASE_HISTORY,
    GET_MY_PURCHASES,

    // ── Download / View ──
    DOWNLOAD_MAP,
    DOWNLOAD_VISIT_LIST,
    VIEW_MAP,

    // ── Price Management ──
    UPDATE_CITY_PRICE,
    SET_PRICES,
    APPROVE_PRICE,
    /** Company manager: discard pending price request; live catalog prices unchanged. */
    REJECT_PENDING_PRICE,
    GET_PENDING_PRICES,

    // ── Customer Service ──
    BOT_CHAT,
    SUBMIT_REQUEST,
    GET_MY_REQUESTS,
    GET_ALL_REQUESTS,
    RESPOND_TO_REQUEST,

    // ── Reports & Statistics ──
    GET_ACTIVITY_REPORT,
    GET_DAILY_STATS,

    // ── User Management ──
    GET_ALL_USERS,
    GET_USER,
    UPDATE_USER,
    ADD_USER,

    // ── Access ──
    CHECK_ACCESS,

    // ── Notifications ──
    GET_NOTIFICATIONS,
    MARK_NOTIFICATION_READ,
    MARK_NOTIFICATIONS_READ,

    /** Company manager: run subscription reminders + expiry deactivation (demo). */
    RUN_DAILY_MAINTENANCE
}
