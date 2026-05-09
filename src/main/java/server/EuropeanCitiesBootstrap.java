package server;

import common.TourStop;
import server.control.CityController;
import server.control.POIController;
import server.control.TourController;
import server.control.VersionController;

import java.util.ArrayList;
import java.util.Base64;
import java.util.List;

/**
 * Idempotent demo data: six European cities created via the same persistence path as the client API
 * ({@link CityController#createCity}, {@link CityController#addMap}, {@link POIController#addPoi},
 * {@link TourController#addTour}, then {@link VersionController#submitVersion} /
 * {@link VersionController#approveVersion}) so they appear in the customer catalog.
 * <p>
 * Disable with environment variable {@code GCM_SKIP_EUROPEAN_SEED=true}.
 */
public final class EuropeanCitiesBootstrap {

    private static final String SKIP = "GCM_SKIP_EUROPEAN_SEED";

    private EuropeanCitiesBootstrap() {}

    private record PoiSpec(String name, double x, double y, int categoryId, String description,
                           String accessibility) {}

    private record EuroPack(String name, String description, double otp, double sub,
                            String map0, String map1, String map2, PoiSpec[][] grid) {}

    private static byte[] tinyPng() {
        return Base64.getDecoder().decode(
                "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAYAAAAfFcSJAAAADUlEQVR42mNk+M9QDwADhgGAWjR9awAAAABJRU5ErkJggg==");
    }

    public static void run(CityController cities, POIController pois, TourController tours,
                           VersionController versions) {
        if (Boolean.parseBoolean(System.getenv().getOrDefault(SKIP, "false"))) {
            System.out.println("[" + SKIP + "] Skipping European cities bootstrap.");
            return;
        }
        UserRepository users = new UserRepository();
        List<Integer> approvers = users.findUserIdsByRoles("COMPANY_MANAGER", "CONTENT_MANAGER");
        if (approvers.isEmpty()) {
            System.err.println("[SEED] No COMPANY_MANAGER or CONTENT_MANAGER user — cannot auto-publish cities.");
            return;
        }
        int approverId = approvers.getFirst();
        byte[] png = tinyPng();

        final int[][][] tourLegs = {
                {{0, 0, 1, 45}, {0, 1, 2, 40}, {1, 0, 3, 50}},
                {{1, 1, 1, 40}, {1, 2, 2, 35}, {2, 0, 3, 45}},
                {{2, 1, 1, 35}, {2, 2, 2, 40}, {0, 2, 3, 30}}
        };

        for (EuroPack p : allPacks()) {
            try {
                seedOne(p, cities, pois, tours, versions, approverId, png, tourLegs);
            } catch (Exception e) {
                System.err.println("[SEED] Failed for " + p.name() + ": " + e.getMessage());
                e.printStackTrace();
            }
        }
    }

    private static void seedOne(EuroPack p, CityController cities, POIController pois, TourController tours,
                               VersionController versions, int approverId, byte[] png, int[][][] legs) {
        if (cities.findCityIdByName(p.name()) != null) {
            return;
        }
        int cid = cities.createCity(p.name(), p.description(), p.otp(), p.sub(), png);
        int[] mapIds = new int[3];
        mapIds[0] = cities.addMap(cid, p.map0(), png);
        mapIds[1] = cities.addMap(cid, p.map1(), png);
        mapIds[2] = cities.addMap(cid, p.map2(), png);

        int[][] poiIds = new int[3][3];
        for (int mi = 0; mi < 3; mi++) {
            for (int pi = 0; pi < 3; pi++) {
                PoiSpec s = p.grid()[mi][pi];
                poiIds[mi][pi] = pois.addPoi(mapIds[mi], s.name(), s.x(), s.y(), s.categoryId(),
                        s.description(), s.accessibility(), png);
            }
        }

        String[] tourTitles = {
                p.name() + " — Landmarks & classics",
                p.name() + " — Neighbourhoods & quarters",
                p.name() + " — Views & culture"
        };
        for (int t = 0; t < 3; t++) {
            List<TourStop> stops = new ArrayList<>();
            for (int[] leg : legs[t]) {
                int mi = leg[0], pi = leg[1], ord = leg[2], mins = leg[3];
                stops.add(new TourStop(0, 0, poiIds[mi][pi], "", ord, mins));
            }
            tours.addTour(cid, tourTitles[t], stops);
        }

        int versionId = versions.submitVersion(cid);
        versions.approveVersion(versionId, approverId);
        System.out.println("[SEED] Published catalog city: " + p.name() + " (id=" + cid + ", version approved)");
    }

    private static List<EuroPack> allPacks() {
        return List.of(barcelona(), athens(), london(), prague(), roma(), tbilisi());
    }

    private static EuroPack barcelona() {
        return new EuroPack(
                "Barcelona",
                "Mediterranean capital of Catalonia — Gaudí architecture, beaches, and world-class food.",
                54.99, 11.99,
                "Barcelona — Gothic Quarter & Born",
                "Barcelona — Barceloneta & Port",
                "Barcelona — Montjuïc & Sants",
                new PoiSpec[][]{
                        {poi("Barcelona — Barcelona Cathedral", 140, 180, 1,
                                "Gothic cathedral in the heart of the Old Town.", "Steps at some entrances"),
                                poi("Barcelona — Picasso Museum", 200, 220, 2,
                                        "Museum dedicated to Picasso's formative years.", "Lift and ramps"),
                                poi("Barcelona — La Rambla midpoint", 160, 260, 6,
                                        "Famous tree-lined promenade.", "Flat sidewalks")},
                        {poi("Barcelona — Barceloneta Beach", 120, 300, 10,
                                "Sandy city beach with promenade.", "Boardwalk accessible"),
                                poi("Barcelona — Port Vell walkway", 240, 200, 9,
                                        "Harbour stroll with yachts.", "Fully accessible"),
                                poi("Barcelona — Waterfront icon viewpoint", 180, 140, 9,
                                        "Sail-shaped landmark from the seafront.", "Public area")},
                        {poi("Barcelona — MNAC terrace", 220, 180, 2,
                                "National Art Museum — Romanesque treasury.", "Accessible entrance"),
                                poi("Barcelona — Magic Fountain apron", 260, 240, 11,
                                        "Evening light shows.", "Standing terraces"),
                                poi("Barcelona — Olympic Stadium ring", 300, 200, 6,
                                        "1992 Games main stadium.", "Ramp access")}
                });
    }

    private static EuroPack athens() {
        return new EuroPack(
                "Athens",
                "Birthplace of democracy — ancient Acropolis, vibrant neighbourhoods, and Aegean light.",
                52.99, 10.99,
                "Athens — Acropolis & Makrygianni",
                "Athens — Plaka & Monastiraki",
                "Athens — National Gardens & Kolonaki",
                new PoiSpec[][]{
                        {poi("Athens — Parthenon", 200, 160, 1, "Temple atop the Acropolis rock.", "Steep climb"),
                                poi("Athens — Acropolis Museum", 160, 220, 2, "Parthenon galleries.", "Fully accessible"),
                                poi("Athens — Odeon of Herodes", 240, 260, 11, "Ancient marble theatre.", "Mixed terrain")},
                        {poi("Athens — Ancient Agora", 180, 200, 1, "Classical marketplace ruins.", "Paths and gravel"),
                                poi("Athens — Monastiraki square", 220, 240, 7, "Flea market and metro hub.", "Busy crossings"),
                                poi("Athens — Tower of Winds", 140, 180, 1, "Roman octagonal clocktower.", "Narrow lanes")},
                        {poi("Athens — National Garden gate", 200, 190, 6, "Shaded park toward Syntagma.", "Flat paths"),
                                poi("Athens — Zappeion hall", 260, 210, 5, "Neoclassical exhibition hall.", "Ramps"),
                                poi("Athens — Benaki Museum", 280, 170, 2, "Greek culture from antiquity onward.", "Lift")}
                });
    }

    private static EuroPack london() {
        return new EuroPack(
                "London",
                "Thames-side global city — royal palaces, museums, markets, and endless theatre.",
                64.99, 13.99,
                "London — Westminster & South Bank",
                "London — City & Tower district",
                "London — West End & Bloomsbury",
                new PoiSpec[][]{
                        {poi("London — Parliament & Big Ben", 200, 220, 1, "Palace of Westminster.", "Security screening"),
                                poi("London — London Eye pier", 240, 260, 9, "River views from the wheel.", "Accessible pods"),
                                poi("London — Tate Modern hall", 180, 180, 2, "Contemporary art in power station shell.", "Spacious lifts")},
                        {poi("London — Tower of London", 220, 200, 1, "Norman fortress and Crown Jewels.", "Cobbles"),
                                poi("London — Tower Bridge", 260, 240, 9, "Glass walkways over Thames.", "Lifts"),
                                poi("London — Sky Garden lookout", 180, 160, 6, "Public garden atop the Walkie-Talkie.", "Timed entry")},
                        {poi("London — British Museum court", 200, 200, 2, "World cultures under the glass roof.", "Step-free routes"),
                                poi("London — Covent Garden Piazza", 240, 240, 7, "Performers and market hall.", "Flat"),
                                poi("London — Neals Yard corner", 160, 180, 6, "Colourful courtyard.", "Narrow entry")}
                });
    }

    private static EuroPack prague() {
        return new EuroPack(
                "Prague",
                "Bohemian heart of Europe — castle views, café culture, and fairy-tale Old Town lanes.",
                49.99, 9.99,
                "Prague — Old Town & Josefov",
                "Prague — Malá Strana & Castle approach",
                "Prague — Letná & river north bank",
                new PoiSpec[][]{
                        {poi("Prague — Old Town Square", 200, 200, 9, "Astronomical Clock and cafés.", "Cobblestones"),
                                poi("Prague — Charles Bridge (old town end)", 180, 260, 1, "Baroque statues.", "Busy"),
                                poi("Prague — Pinkas Synagogue", 240, 180, 15, "Holocaust memorial names.", "Modest dress")},
                        {poi("Prague — St Nicholas Malá Strana", 200, 220, 15, "Baroque church interior.", "Steps inside"),
                                poi("Prague — Lennon Wall", 160, 260, 9, "Ever-changing graffiti.", "Open alley"),
                                poi("Prague — Castle gate ramp", 220, 180, 1, "Approach to Prague Castle.", "Steep climb")},
                        {poi("Prague — Letná beer garden", 200, 200, 4, "Terrace drinks with skyline.", "Gravel"),
                                poi("Prague — Metronome plinth", 240, 160, 9, "Giant kinetic sculpture.", "Sloped paths"),
                                poi("Prague — Kampa island path", 180, 240, 6, "Mill wheel and quiet cafes.", "Bridge steps")}
                });
    }

    private static EuroPack roma() {
        return new EuroPack(
                "Roma",
                "The Eternal City — ancient forums, baroque piazzas, and Rome's living street life.",
                58.99, 12.49,
                "Roma — Ancient Forum & Colosseum rim",
                "Roma — Centro Storico & Pantheon",
                "Roma — Trastevere & Gianicolo",
                new PoiSpec[][]{
                        {poi("Roma — Colosseum rim", 220, 200, 1, "Flavian amphitheatre.", "Partial lift"),
                                poi("Roma — Roman Forum", 180, 240, 1, "Imperial ruins.", "Uneven stones"),
                                poi("Roma — Palatine overlook", 260, 180, 6, "Legendary hill.", "Slopes")},
                        {poi("Roma — Pantheon portico", 200, 200, 15, "Domed temple church.", "Level entry"),
                                poi("Roma — Trevi fountain", 240, 260, 9, "Baroque masterpiece.", "Crowded steps"),
                                poi("Roma — Piazza Navona", 160, 220, 6, "Bernini fountains.", "Flat")},
                        {poi("Roma — Santa Maria in Trastevere", 200, 210, 15, "Golden mosaics.", "Church steps"),
                                poi("Roma — Gianicolo panorama", 240, 220, 9, "Skyline terrace.", "Steep road"),
                                poi("Roma — Tiber Island bridges", 180, 260, 1, "Two bridges to the island.", "Evening walk")}
                });
    }

    private static EuroPack tbilisi() {
        return new EuroPack(
                "Tbilisi",
                "Caucasus crossroads — sulphur baths, art nouveau balconies, and Georgian hospitality.",
                46.99, 9.49,
                "Tbilisi — Old Town & Abanotubani",
                "Tbilisi — Rustaveli & museums",
                "Tbilisi — Dry Bridge & Sololaki",
                new PoiSpec[][]{
                        {poi("Tbilisi — Mother Georgia plateau", 200, 160, 9, "Statue above the city.", "Cable car or hike"),
                                poi("Tbilisi — Sulphur bath domes", 180, 220, 4, "Brick domes in Abanotubani.", "Steps"),
                                poi("Tbilisi — Metekhi church cliff", 240, 200, 15, "Ridge church over the river.", "Steep lanes")},
                        {poi("Tbilisi — Rustaveli Opera", 200, 210, 11, "Ballet and opera house.", "Main foyer accessible"),
                                poi("Tbilisi — National Museum foyer", 220, 180, 2, "Gold of Colchis treasury.", "Lifts"),
                                poi("Tbilisi — Freedom Square angel", 260, 240, 9, "Central traffic hub.", "Wide crossings")},
                        {poi("Tbilisi — Dry Bridge market", 200, 200, 7, "Flea books and antiques.", "Crowded pavement"),
                                poi("Tbilisi — Sololaki balconies", 240, 230, 1, "Carved wooden balconies.", "Hillside stairs"),
                                poi("Tbilisi — Orbeliani baths façade", 160, 250, 4, "Blue-tiled bathhouse mosaic.", "Entry stairs")}
                });
    }

    private static PoiSpec poi(String name, double x, double y, int cat, String desc, String acc) {
        return new PoiSpec(name, x, y, cat, desc, acc);
    }
}
