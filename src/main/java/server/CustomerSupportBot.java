package server;

import common.BotChatResponse;

import java.util.Locale;
import java.util.regex.Pattern;

/**
 * Shared “smart” customer-service logic: keyword intents, light follow-up context, and safe fallbacks.
 * Used by live chat ({@link #evaluateChat}) and ticket submission ({@link #evaluateTicket}).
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
        return matchIntent(combined, true);
    }

    /**
     * Chat flow: always returns a non-empty reply; may suggest escalation.
     */
    public static BotChatResponse evaluateChat(String message, String lastTopic) {
        String norm = normalize(message);
        if (norm.isEmpty()) {
            return new BotChatResponse(
                    "Ask me anything about GCM — purchases, maps, downloads, or subscriptions. "
                            + "You can also type **help** for topics.",
                    lastTopic, false);
        }

        // Greetings & small talk
        if (matchesGreeting(norm)) {
            return new BotChatResponse(
                    "Hi! I’m the **GCM virtual assistant**. I can explain one-time vs subscription purchases, "
                            + "downloads, your account, tours & POIs, or connect you with a person. "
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

        // Follow-up when we already know the topic (smarter thread)
        if (lastTopic != null && !lastTopic.isBlank()) {
            BotChatResponse follow = followUp(lastTopic, norm);
            if (follow != null) return follow;
        }

        String ticketStyle = matchIntent(norm, false);
        if (ticketStyle != null) {
            return new BotChatResponse(ticketStyle, inferTopic(norm), false);
        }

        // Partial / vague message — try to nudge
        if (norm.length() < 12 && !norm.contains(" ")) {
            return new BotChatResponse(
                    "I’m not sure what you mean yet. Try **help** for a list of topics, or describe your issue in a short sentence "
                            + "(e.g. “can’t download map”, “cancel subscription”).",
                    "GENERAL", true);
        }

        return new BotChatResponse(
                "I couldn’t find a confident answer right now. I’ve automatically sent this to customer support, "
                        + "and an agent will respond to you soon. You can track it in **Support**.",
                "GENERAL", true);
    }

    private static boolean matchesGreeting(String norm) {
        return norm.matches("^(hi|hello|hey|good morning|good afternoon|good evening|howdy|greetings)\\b.*")
                || norm.startsWith("hi ") || norm.startsWith("hello ");
    }

    private static String helpTopics() {
        return "**Try asking about:**\n"
                + "• Purchases — one-time vs subscription, renewals (10% off)\n"
                + "• Downloads — archive download limits\n"
                + "• Maps & content — POIs, tours, new versions\n"
                + "• Account — login, password\n"
                + "• Refunds & complaints\n\n"
                + "If I can’t answer clearly, I automatically send your request to customer support.";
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
                    return new BotChatResponse(
                            "**Subscription** (up to 6 months): maps, POIs, **guided tours**, **unlimited downloads**, "
                                    + "and **updates** while active. **One-time** is a **snapshot** (version at purchase) with **one download per map**.",
                            "SUBSCRIPTION", false);
                }
            }
            case "DOWNLOAD" -> {
                if (norm.contains("still") || norm.contains("not work") || norm.contains("error") || norm.contains("fail")) {
                    return new BotChatResponse(
                            "If download still fails: confirm you have an **active** purchase, try logging out/in, "
                                    + "and check that your subscription hasn’t expired. "
                                    + "If this keeps failing, I’ll forward it to a support agent.",
                            "DOWNLOAD", true);
                }
            }
            default -> { }
        }
        return null;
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
        if (hasAny(combined, "refund", "money back", "chargeback")) {
            return "Our refund policy: Refunds are available within 14 days of purchase. "
                    + "Please contact our support team with your purchase ID.";
        }

        if (hasAny(combined, "sub", "subscription") && hasAny(combined, "cancel", "unsubscribe", "stop")) {
            return "To cancel your subscription, go to My Purchases and click 'Cancel'. "
                    + "Your access will continue until the expiry date.";
        }

        if (hasAny(combined, "download", "cannot download", "can't download", "failed download", "download issue")) {
            return "If you're having trouble downloading, please ensure you have an active purchase. "
                    + "Try logging out and back in. If the issue persists, a representative will assist you.";
        }

        if (hasAny(combined, "password", "login", "log in", "sign in", "access", "locked account")) {
            return "For login issues, try resetting your password. If you still can't access your account, "
                    + "a customer service representative will contact you shortly.";
        }

        if (hasAny(combined, "price", "cost", "payment", "how much", "pricing")) {
            return "For pricing and payment inquiries, please visit the city catalog for current prices. "
                    + "Subscription renewals receive a 10% discount.";
        }

        if (combined.contains("map") && hasAny(combined, "error", "wrong", "bug", "issue", "incorrect")) {
            return "Thank you for reporting a map issue. Our content team has been notified and "
                    + "will review the issue. A representative may follow up for details.";
        }

        if (hasAny(combined, "catalog", "browse cities", "list of cities", "available cities", "which cities")) {
            return "You can browse cities from the home catalog without logging in. "
                    + "Logged-in customers can purchase or subscribe from a city card.";
        }

        if (hasAny(combined, "complaint", "dispute", "unhappy", "bad service", "problem with service")) {
            return "We will log this. If you need a formal resolution, a representative will contact you. "
                    + "Include your order or city name if you have one.";
        }

        if (hasAny(combined, "available", "can i buy", "buy city", "city available") && combined.contains("city")) {
            return "City availability depends on the catalog. Open the city page to see maps, POIs, tours, and prices. "
                    + "Purchases are listed under My Purchases.";
        }

        if (hasAny(combined, "tour", "poi", "point of interest", "points of interest")) {
            return "**POIs** and **guided tours** on the city page are available with any **active** purchase "
                    + "(one-time or subscription).";
        }

        if (hasAny(combined, "one time", "single purchase", "buy once", "one off") &&
                !hasAny(combined, "sub", "subscription", "compare", "better", "difference", "vs", "versus")) {
            return "A **one-time** purchase (§5.1) is a snapshot of the city’s maps and POIs at purchase time, with **tours** "
                    + "on the city page and one archive download **per map**.";
        }

        if (hasAny(combined, "sub") && hasAny(combined, "what", "include", "offer", "contains", "benefits")) {
            return "A **subscription** (5.2, 1–6 months): **maps, POIs, tours**, **unlimited downloads** for the term, "
                    + "**updates** while subscribed, **in-app** reminder **3 days before** expiry, **10% renewal** discount.";
        }

        if ((hasAny(combined, "one time", "single purchase", "buy once") && hasAny(combined, "sub", "subscription"))
                || (hasAny(combined, "better", "best", "difference", "compare", "vs", "versus")
                && hasAny(combined, "sub", "subscription", "one time", "single purchase"))) {
            return "**One-time**: **snapshot** (version at purchase) + **tours** + **one archive & one visit-list per map**. "
                    + "**Subscription**: **unlimited downloads**, **tours**, **updates** for the term. "
                    + "Choose one-time for a fixed edition or subscription for ongoing access.";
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
