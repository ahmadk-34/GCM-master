package server.seed;

import javax.imageio.ImageIO;
import java.awt.*;
import java.awt.font.TextLayout;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.util.Random;

/**
 * Offline, procedural thumbnails when OSM is unavailable — still readable as map-like previews.
 */
public final class SyntheticMapArt {
    private SyntheticMapArt() {}

    public static byte[] mapThumbnail(int mapId, String description, int w, int h) {
        BufferedImage im = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = im.createGraphics();
        try {
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            Random rnd = new Random(31_415L + mapId * 1_033L);
            Color water = new Color(0xbfdbfe);
            Color park = new Color(0x86efac);
            Color built = new Color(0xe2e8f0);
            Color road = Color.WHITE;
            g.setColor(water);
            g.fillRect(0, 0, w, h);
            for (int i = 0; i < 18; i++) {
                g.setColor(mix(built, park, rnd.nextDouble() * 0.4));
                int bw = 40 + rnd.nextInt(90);
                int bh = 35 + rnd.nextInt(70);
                int bx = rnd.nextInt(w - bw);
                int by = rnd.nextInt(h - bh);
                g.fill(new RoundRectangle2D.Double(bx, by, bw, bh, 6, 6));
            }
            g.setStroke(new BasicStroke(3f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g.setColor(road);
            for (int x = 0; x < w; x += 55 + mapId * 3) {
                g.drawLine(x, 0, x + 40, h);
            }
            for (int y = 0; y < h; y += 48) {
                g.drawLine(0, y, w, y + 20);
            }
            g.setColor(new Color(0, 0, 0, 45));
            g.fillRect(0, h - 52, w, 52);
            g.setColor(Color.WHITE);
            drawText(g, truncate(description, 42), 14, h - 34, w - 20, Font.BOLD);
            g.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 11));
            g.drawString("Stylized preview | map #" + mapId, 14, h - 14);
        } finally {
            g.dispose();
        }
        return toPng(im);
    }

    public static byte[] cityHero(String cityName, int w, int h, int seed) {
        BufferedImage im = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = im.createGraphics();
        try {
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            Random rnd = new Random(seed);
            GradientPaint gp = new GradientPaint(
                    0, 0, new Color(0x38bdf8),
                    w, h, new Color(0x6366f1));
            g.setPaint(gp);
            g.fillRect(0, 0, w, h);
            for (int i = 0; i < 40; i++) {
                g.setColor(new Color(255, 255, 255, rnd.nextInt(35)));
                int s = 20 + rnd.nextInt(80);
                g.fillOval(rnd.nextInt(w), rnd.nextInt(h), s, s);
            }
            g.setColor(new Color(255, 255, 255, 220));
            drawText(g, cityName, 24, 36, w - 32, Font.BOLD);
            g.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 13));
            g.setColor(new Color(255, 255, 255, 200));
            g.drawString("GCM city catalog", 24, h - 28);
        } finally {
            g.dispose();
        }
        return toPng(im);
    }

    public static byte[] poiCard(String name, String categoryName, int w, int h) {
        BufferedImage im = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = im.createGraphics();
        try {
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            int hue = (categoryName != null ? categoryName.hashCode() : 0) & 0x7fffffff;
            Color c1 = Color.getHSBColor((hue % 360) / 360f, 0.35f, 0.95f);
            Color c2 = Color.getHSBColor(((hue + 40) % 360) / 360f, 0.45f, 0.75f);
            g.setPaint(new GradientPaint(0, 0, c1, w, h, c2));
            g.fillRect(0, 0, w, h);
            g.setColor(new Color(255, 255, 255, 230));
            drawText(g, truncate(name, 36), 10, 18, w - 16, Font.BOLD);
            g.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 12));
            g.drawString(categoryName != null ? categoryName : "POI", 10, h - 14);
        } finally {
            g.dispose();
        }
        return toPng(im);
    }

    public static byte[] simplePlaceholder(int w, int h) {
        BufferedImage im = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = im.createGraphics();
        try {
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setPaint(new GradientPaint(0, 0, new Color(0xf1f5f9), w, h, new Color(0xc7d2fe)));
            g.fillRect(0, 0, w, h);
            g.setColor(new Color(0x64748b));
            g.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 14));
            String t = "Photo preview";
            FontMetrics fm = g.getFontMetrics();
            g.drawString(t, (w - fm.stringWidth(t)) / 2, h / 2);
        } finally {
            g.dispose();
        }
        return toPng(im);
    }

    private static void drawText(Graphics2D g, String text, int x, int y, int maxW, int style) {
        g.setFont(new Font(Font.SANS_SERIF, style, 15));
        TextLayout tl = new TextLayout(text, g.getFont(), g.getFontRenderContext());
        if (tl.getBounds().getWidth() <= maxW) {
            g.drawString(text, x, y);
            return;
        }
        StringBuilder line = new StringBuilder();
        for (char ch : text.toCharArray()) {
            line.append(ch);
            TextLayout trial = new TextLayout(line.toString(), g.getFont(), g.getFontRenderContext());
            if (trial.getBounds().getWidth() > maxW) {
                line.deleteCharAt(line.length() - 1);
                break;
            }
        }
        String s = line.toString();
        if (!s.equals(text)) s = s.trim() + "...";
        g.drawString(s, x, y);
    }

    private static String truncate(String s, int max) {
        if (s == null) return "";
        return s.length() <= max ? s : s.substring(0, max - 1) + "...";
    }

    private static Color mix(Color a, Color b, double t) {
        return new Color(
                clamp((int) (a.getRed() * (1 - t) + b.getRed() * t)),
                clamp((int) (a.getGreen() * (1 - t) + b.getGreen() * t)),
                clamp((int) (a.getBlue() * (1 - t) + b.getBlue() * t))
        );
    }

    private static int clamp(int v) {
        return Math.max(0, Math.min(255, v));
    }

    private static byte[] toPng(BufferedImage im) {
        try {
            ByteArrayOutputStream bos = new ByteArrayOutputStream();
            ImageIO.write(im, "png", bos);
            return bos.toByteArray();
        } catch (Exception e) {
            return new byte[0];
        }
    }
}
