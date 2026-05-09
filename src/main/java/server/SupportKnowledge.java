package server;

import jakarta.persistence.EntityManager;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * §10 — Answers grounded in DB catalog data (cities / POI places) when the customer asks about a site or coverage.
 */
public final class SupportKnowledge {

    private static final int MAX_PLACES = 6;
    private static final int MAX_CITIES = 5;

    private SupportKnowledge() {}

    /**
     * Returns a ready-to-send bot paragraph, or {@code null} to fall back to keyword bot / human queue.
     */
    public static String lookup(String subject, String message) {
        String combined = CustomerSupportBot.normalize(subject) + " " + CustomerSupportBot.normalize(message);
        if (!shouldQueryCatalog(combined)) {
            return null;
        }
        List<String> tokens = searchTokens(combined);
        if (tokens.isEmpty()) {
            return null;
        }

        try (EntityManager em = JPAUtil.createEntityManager()) {
            for (String token : tokens) {
                String pat = "%" + token.toLowerCase(Locale.ROOT) + "%";

                @SuppressWarnings("unchecked")
                List<Object[]> places = em.createQuery(
                                "SELECT c.name, pl.name, cat.name FROM PoiPlaceEntity pl "
                                        + "JOIN pl.city c JOIN pl.category cat "
                                        + "WHERE LOWER(pl.name) LIKE :pat OR LOWER(COALESCE(pl.description, '')) LIKE :pat "
                                        + "ORDER BY pl.name")
                        .setParameter("pat", pat)
                        .setMaxResults(MAX_PLACES)
                        .getResultList();

                if (!places.isEmpty()) {
                    StringBuilder sb = new StringBuilder(
                            "According to our **current catalog**, we have the following place(s) that match:\n");
                    for (Object[] row : places) {
                        sb.append("• **").append(row[1]).append("** — city **").append(row[0])
                                .append("**, category ").append(row[2]).append('\n');
                    }
                    sb.append("Open the city in the app for full map context and tours.");
                    return sb.toString();
                }

                List<String> cities = em.createQuery(
                                "SELECT c.name FROM CityEntity c WHERE c.isApproved = true "
                                        + "AND LOWER(c.name) LIKE :pat ORDER BY c.name", String.class)
                        .setParameter("pat", pat)
                        .setMaxResults(MAX_CITIES)
                        .getResultList();

                if (!cities.isEmpty()) {
                    return "Yes — we publish **" + String.join("**, **", cities)
                            + "** in the catalog. Open a city to browse maps, POIs, and guided tours.";
                }
            }
        }

        return null;
    }

    private static boolean shouldQueryCatalog(String n) {
        if (n.length() < 6) {
            return false;
        }
        if (n.contains("information about") || n.contains("info about") || n.contains("do you have")
                || n.contains("is there ") || n.contains("any information") || n.contains("in the catalog")
                || n.contains("in your system") || n.contains("data about") || n.contains("know anything about")) {
            return true;
        }
        if ((n.contains(" site") || n.contains("site ") || n.contains("place ") || n.contains(" poi")
                || n.contains("location ") || n.contains("attraction")) && n.length() >= 10) {
            return true;
        }
        return n.contains("what about ") && n.length() >= 12;
    }

    private static List<String> searchTokens(String normalized) {
        String[] parts = normalized.split("[^a-z0-9]+");
        Set<String> seen = new LinkedHashSet<>();
        List<String> out = new ArrayList<>();
        for (String p : parts) {
            if (p == null || p.length() < 4) {
                continue;
            }
            if (STOPWORDS.contains(p)) {
                continue;
            }
            if (seen.add(p)) {
                out.add(p);
            }
        }
        out.sort(Comparator.comparingInt(String::length).reversed());
        return out;
    }

    private static final Set<String> STOPWORDS = Set.of(
            "about", "any", "anything", "catalog", "city", "cities", "have", "help", "information",
            "know", "like", "maps", "need", "please", "question", "site", "sites", "some", "system",
            "tell", "that", "there", "this", "tour", "tours", "what", "when", "where", "which",
            "with", "your", "gcm", "purchase", "purchases");
}
