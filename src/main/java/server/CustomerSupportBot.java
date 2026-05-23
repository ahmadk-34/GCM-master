package server;

import common.BotChatResponse;

import java.util.Locale;
import java.util.regex.Pattern;

/**
 * Shared “smart” customer-service logic: keyword intents, light follow-up context, and safe fallbacks.
 * Used by live chat ({@link #evaluateChat}) and ticket submission ({@link #evaluateTicket}).
 * <p>
 * Copy and escalation rules match what the app actually implements (no refunds in-app, no forgot-password
 * flow, one-time access is live city content with per-map download caps, etc.).
 */
public final class CustomerSupportBot {

    private static final Pattern WS = Pattern.compile("\\s+");

    private CustomerSupportBot() {}

    /** Normalize for matching. */
    public static String normalize(String s) {
        if (s == null) return "";
        String normalized = WS.matcher(s.trim().toLowerCase(Locale.ROOT)).replaceAll(" ");
        return normalized
                .replace("subscription", "sub")
                .replace("subscribe", "sub")
                .replace("subscribtion", "sub")
                .replace("one-time", "one time")
                .replace("onetime", "one time");
    }

    /**
     * Ticket flow: returns a concrete bot answer if we are confident, otherwise {@code null} (human queue).
     */
    public static String evaluateTicket(String subject, String message) {
        String combined = normalize(subject) + " " + normalize(message);
        if (needsHumanAgent(combined)) {
            return null;
        }
        return matchIntent(combined, true);
    }

    /**
     * Chat flow: always returns a non-empty reply; may suggest escalation (persisted as OPEN).
     */
    public static BotChatResponse evaluateChat(String message, String lastTopic) {
        String norm = normalize(message);
        if (norm.isEmpty()) {
            return new BotChatResponse(
                    "Ask me anything about GCM — purchases, maps, downloads, or subscriptions. "
                            + "You can also type **help** for topics.",
                    lastTopic, false);
        }

        if (matchesGreeting(norm)) {
            return new BotChatResponse(
                    "Hi! I’m the **GCM virtual assistant**. I can explain one-time vs subscription purchases, "
                            + "downloads, your account, tours & POIs, or connect you with a person via **Support**. "
                            + "What do you need help with?",
                    "GENERAL", false);
        }

        if (norm.equals("help") || norm.equals("topics") || norm.equals("?")) {
            return new BotChatResponse(helpTopics(), "GENERAL", false);
        }

        if (norm.matches("^(thanks|thank you|thx|ty|ok thanks|cheers)\\.?")) {
            return new BotChatResponse(
                    "You’re welcome! If anything else comes up, I’m here.",
                    lastTopic, false);
        }

        if (lastTopic != null && !lastTopic.isBlank()) {
            BotChatResponse follow = followUp(lastTopic, norm);
            if (follow != null) return follow;
        }

        if (needsHumanAgent(norm)) {
            return humanEscalationReply(norm);
        }

        String ticketStyle = matchIntent(norm, false);
        if (ticketStyle != null) {
            return new BotChatResponse(ticketStyle, inferTopic(norm), false);
        }

        if (norm.length() < 12 && !norm.contains(" ")) {
            return new BotChatResponse(
                    "I’m not sure what you mean yet. Try **help** for a list of topics, or describe your issue in a short sentence "
                            + "(e.g. “can’t download map”, “cancel subscription”).",
                    "GENERAL", false);
        }

        return new BotChatResponse(
                "I couldn’t find a confident answer right now. I’ve queued this for customer support — "
                        + "track it under **Support → My Requests**, and an agent can reply there.",
                "GENERAL", true);
    }

    /** Topics that must reach the human inbox — no fabricated policy answers. */
    static boolean needsHumanAgent(String normalizedCombined) {
        if (hasAny(normalizedCombined, "refund", "money back", "chargeback")) {
            return true;
        }
        if (hasAny(normalizedCombined, "complaint", "dispute", "unhappy", "bad service")) {
            return true;
        }
        if (hasAny(normalizedCombined, "forgot", "locked account")) {
            return true;
        }
        if (hasAny(normalizedCombined, "can't log", "cannot log", "cant log", "can't sign", "cannot sign")) {
            return true;
        }
        if (hasAny(normalizedCombined, "password", "login", "log in", "sign in")
                && hasAny(normalizedCombined, "can't", "cannot", "cant", "wrong", "doesn't work", "does not work",
                "locked", "forgot", "reset")) {
            return true;
        }
        if (normalizedCombined.contains("map")
                && hasAny(normalizedCombined, "error", "wrong", "bug", "issue", "incorrect")) {
            return true;
        }
        if (hasAny(normalizedCombined, "download")
                && hasAny(normalizedCombined, "persist", "still", "not work", "doesn't work", "does not work",
                "failed", "won't", "keeps", "cannot download", "can't download")) {
            return true;
        }
        return false;
    }

    private static BotChatResponse humanEscalationReply(String norm) {
        String topic = inferTopic(norm);
        String body;
        if (hasAny(norm, "refund", "money back", "chargeback")) {
            body = "Refunds are **not processed automatically** in GCM. I’ve queued your message for an agent — "
                    + "include your **purchase ID** (from **My Purchases**) in **Support** if you haven’t already.";
        } else if (hasAny(norm, "password", "login", "log in", "sign in", "forgot", "locked")) {
            body = "There is **no email reset link** in this app. If you can log in, use **Profile → Change password**. "
                    + "Otherwise I’ve queued this for an agent — mention the **email or username** on the account.";
        } else if (norm.contains("map") && hasAny(norm, "error", "wrong", "bug", "issue", "incorrect")) {
            body = "Thanks for reporting a map problem. I’ve queued this for our **Support** inbox — "
                    + "a staff member can review your details (we don’t auto-notify editors from chat alone).";
        } else if (norm.contains("download")) {
            body = "I’ve queued this download issue for **Support**. Meanwhile, confirm an **active** purchase for the city "
                    + "and try logging out and back in.";
        } else {
            body = "I’ve queued this for customer support. Track it under **Support → My Requests**; an agent can reply there.";
        }
        return new BotChatResponse(body, topic, true);
    }

    private static boolean matchesGreeting(String norm) {
        return norm.matches("^(hi|hello|hey|good morning|good afternoon|good evening|howdy|greetings)\\b.*")
                || norm.startsWith("hi ") || norm.startsWith("hello ");
    }

    private static String helpTopics() {
        return "**Try asking about:**\n"
                + "• Purchases — one-time vs subscription, renewals (10% off), cancel in **My Purchases**\n"
                + "• Downloads — one archive + one visit-list per map (one-time); unlimited while subscribed\n"
                + "• Maps & content — POIs, tours, new published versions (subscriptions)\n"
                + "• Account — login with email or username; change password in **Profile**\n"
                + "• Refunds & complaints — queued to staff (not automatic)\n\n"
                + "If I can’t answer clearly, I queue the chat for an agent under **Support**.";
    }

    private static BotChatResponse followUp(String topic, String norm) {
        switch (topic) {
            case "SUBSCRIPTION" -> {
                if (norm.contains("cancel") || norm.contains("unsubscribe") || norm.contains("stop")) {
                    return new BotChatResponse(
                            "To **cancel** a subscription: go to **My Purchases** and use **Cancel**. "
                                    + "Access stays active until the expiry date.",
                            "SUBSCRIPTION", false);
                }
                if (norm.contains("renew") || norm.contains("discount") || norm.contains("10")) {
                    return new BotChatResponse(
                            "**Renewal** gives **10% off** for the same subscription length. "
                                    + "**3 days before** expiry we show an **in-app** reminder at the top of the screen.",
                            "SUBSCRIPTION", false);
                }
                if (hasAny(norm, "better", "best", "difference", "compare", "vs", "versus")) {
                    return new BotChatResponse(oneTimeVsSubscriptionSummary(),
                            "SUBSCRIPTION", false);
                }
            }
            case "DOWNLOAD" -> {
                if (norm.contains("still") || norm.contains("not work") || norm.contains("error") || norm.contains("fail")) {
                    return humanEscalationReply(norm);
                }
            }
            default -> { }
        }
        return null;
    }

    private static String oneTimeVsSubscriptionSummary() {
        return "**Subscription** (1–6 months): maps, POIs, **guided tours**, **unlimited** archive & visit-list downloads, "
                + "and **new published city versions** while active.\n"
                + "**One-time**: access while active, **one archive + one visit-list per map**, version number recorded at purchase "
                + "(not a separate frozen app edition).";
    }

    private static String inferTopic(String norm) {
        if (hasAny(norm, "sub", "renew")) return "SUBSCRIPTION";
        if (norm.contains("download")) return "DOWNLOAD";
        if (norm.contains("password") || norm.contains("login") || norm.contains("account")) return "ACCOUNT";
        if (norm.contains("price") || norm.contains("pay") || norm.contains("cost")) return "PRICING";
        if (asksAboutSiteOrCatalog(norm)) return "CATALOG_FACTS";
        return "GENERAL";
    }

    /** For follow-up context after a data-backed catalog answer (§10). */
    public static String topicHintFromRaw(String message) {
        return inferTopic(normalize(message));
    }

    private static boolean asksAboutSiteOrCatalog(String norm) {
        return norm.contains("poi") || norm.contains("site") || norm.contains("place")
                || norm.contains("attraction") || norm.contains("location") || norm.contains("museum")
                || norm.contains("catalog") || norm.contains("your system");
    }

    /**
     * @param ticketMode if true, return null when no intent matches (human handling).
     */
    private static String matchIntent(String combined, boolean ticketMode) {
        if (hasAny(combined, "sub", "subscription") && hasAny(combined, "cancel", "unsubscribe", "stop")) {
            return "To cancel your subscription, go to **My Purchases** and click **Cancel**. "
                    + "Your access will continue until the expiry date.";
        }

        if (hasAny(combined, "download", "cannot download", "can't download", "failed download", "download issue")) {
            return "For downloads: you need an **active** purchase for that city. "
                    + "**One-time** = one archive and one visit-list per map; **subscription** = unlimited for the term. "
                    + "Try logging out and back in. If it still fails, submit **Support** with the city and map name.";
        }

        if (hasAny(combined, "password", "login", "log in", "sign in", "access", "locked account")) {
            return "Login uses your **email or username** and password. To change a password while logged in, "
                    + "open **Profile → Change password**. If you are locked out, submit **Support** with your account email.";
        }

        if (hasAny(combined, "price", "cost", "payment", "how much", "pricing")) {
            return "For pricing, open the city in the catalog or purchase screen for current one-time and monthly subscription prices. "
                    + "Subscription **renewal** is **10% off** the same term length.";
        }

        if (hasAny(combined, "catalog", "browse cities", "list of cities", "available cities", "which cities")) {
            return "You can browse cities from the home catalog without logging in. "
                    + "Logged-in customers can purchase or subscribe from a city card.";
        }

        if (hasAny(combined, "complaint", "dispute", "unhappy", "bad service", "problem with service")) {
            return null;
        }

        if (hasAny(combined, "available", "can i buy", "buy city", "city available") && combined.contains("city")) {
            return "City availability depends on the catalog. Open the city page to see maps, POIs, tours, and prices. "
                    + "Purchases are listed under **My Purchases**.";
        }

        if (hasAny(combined, "tour", "poi", "point of interest", "points of interest")) {
            return "**POIs** and **guided tours** on the city page are available with any **active** purchase "
                    + "(one-time or subscription).";
        }

        if (hasAny(combined, "one time", "single purchase", "buy once", "one off")
                && !hasAny(combined, "sub", "subscription", "compare", "better", "difference", "vs", "versus")) {
            return "**One-time** purchase: access to the city’s maps, POIs, and tours while active; "
                    + "we record the catalog **version number** at purchase; **one archive + one visit-list download per map**.";
        }

        if (hasAny(combined, "sub") && hasAny(combined, "what", "include", "offer", "contains", "benefits")) {
            return "A **subscription** (1–6 months): maps, POIs, tours, **unlimited downloads** for the term, "
                    + "**new published versions** while subscribed, **in-app** reminder **3 days before** expiry, "
                    + "**10% renewal** discount.";
        }

        if ((hasAny(combined, "one time", "single purchase", "buy once") && hasAny(combined, "sub", "subscription"))
                || (hasAny(combined, "better", "best", "difference", "compare", "vs", "versus")
                && hasAny(combined, "sub", "subscription", "one time", "single purchase"))) {
            return oneTimeVsSubscriptionSummary();
        }

        return null;
    }

    private static boolean hasAny(String text, String... needles) {
        for (String n : needles) {
            if (text.contains(n)) return true;
        }
        return false;
    }
}
