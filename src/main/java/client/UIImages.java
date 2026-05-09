package client;

import common.City;
import javafx.scene.image.Image;
import javafx.scene.image.PixelWriter;
import javafx.scene.image.WritableImage;
import javafx.scene.paint.Color;

import java.io.ByteArrayInputStream;
import java.util.Base64;

/**
 * Image helpers: prefers bytes from the DB; otherwise a tiny in-memory placeholder (no asset files).
 */
public final class UIImages {
    private UIImages() {}

    /** 1×1 PNG — same idea as tiny placeholder blobs stored in {@code maps.image_data} / seeds. */
    private static final byte[] TINY_MAP_PNG = Base64.getDecoder().decode(
            "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mNk+A8AAosB9Y8Tf2MAAAAASUVORK5CYII=");
    /** 1×1 PNG — same idea as {@code @hero_png} in seed scripts. */
    private static final byte[] TINY_HERO_PNG = Base64.getDecoder().decode(
            "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAYAAAAfFcSJAAAADUlEQVR42mNk+M9QDwADhgGAWjR9awAAAABJRU5ErkJggg==");

    /** Valid PNG bytes for storing in {@code maps.image_data} when you have no artwork (matches DB seed pattern). */
    public static byte[] tinyMapPngBytes() {
        return TINY_MAP_PNG.clone();
    }

    /** Valid PNG bytes for storing in {@code cities.hero_image} when you have no artwork. */
    public static byte[] tinyHeroPngBytes() {
        return TINY_HERO_PNG.clone();
    }

    /** City hero from {@code cities.hero_image} when set; otherwise a neutral generated tile. */
    public static Image cityHero(City city, double width, double height) {
        if (city != null && city.hasHeroImage()) {
            return new Image(new ByteArrayInputStream(city.getHeroImageData()),
                    width, height, true, true);
        }
        if (city != null) {
            return forCityName(city.getName(), width, height);
        }
        return placeholder(width, height, 210);
    }

    /** Fallback when only the city name is known (no DB blob on this DTO). */
    public static Image forCity(String cityName, double width, double height) {
        return forCityName(cityName, width, height);
    }

    public static Image forCityId(int cityId, double width, double height) {
        int hue = 40 * (Math.floorMod(cityId, 9));
        return placeholder(width, height, hue);
    }

    public static Image poiPlaceholder(double width, double height) {
        return placeholder(width, height, 235);
    }

    private static Image forCityName(String cityName, double width, double height) {
        int hue = Math.floorMod(cityName != null ? cityName.hashCode() : 0, 300);
        return placeholder(width, height, Math.max(15, hue));
    }

    private static Image placeholder(double width, double height, int hueDegrees) {
        int w = (int) Math.max(1, Math.ceil(width));
        int h = (int) Math.max(1, Math.ceil(height));
        WritableImage img = new WritableImage(w, h);
        PixelWriter pw = img.getPixelWriter();
        Color top = Color.hsb(hueDegrees / 360.0, 0.12, 0.96);
        Color bottom = Color.hsb((hueDegrees + 25) % 360 / 360.0, 0.14, 0.88);
        for (int y = 0; y < h; y++) {
            double t = h <= 1 ? 0 : (double) y / (h - 1);
            Color c = top.interpolate(bottom, t);
            for (int x = 0; x < w; x++) {
                pw.setColor(x, y, c);
            }
        }
        return img;
    }
}
