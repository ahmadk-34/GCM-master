package server.seed;

import javax.imageio.ImageIO;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Optional;

/**
 * Fetches a small stitched raster from the public OSM tile server (single 2×2 patch).
 * Respect <a href="https://operations.osmfoundation.org/policies/tiles/">OSMF tile policy</a>
 * (only for light / academic use; use your own tile host in production).
 */
public final class OsmTileFetcher {
    private static final String UA = "GCM-Academic/1.0 (city-map course demo; contact: local dev)";
    private static final HttpClient HTTP = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(10))
            .followRedirects(HttpClient.Redirect.NORMAL)
            .build();

    private OsmTileFetcher() {}

    public static Optional<byte[]> fetchMapPng(double lat, double lon, int zoom, int outW, int outH) {
        int z = Math.clamp(zoom, 10, 16);
        int xt = lonToTileX(lon, z);
        int yt = latToTileY(lat, z);

        int tileSize = 256;
        BufferedImage canvas = new BufferedImage(tileSize * 2, tileSize * 2, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = canvas.createGraphics();
        try {
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            boolean ok = true;
            for (int dx = 0; dx < 2; dx++) {
                for (int dy = 0; dy < 2; dy++) {
                    int tx = xt + dx - 1;
                    int ty = yt + dy - 1;
                    Optional<BufferedImage> tile = downloadTile(z, tx, ty);
                    if (tile.isEmpty()) {
                        ok = false;
                        break;
                    }
                    g.drawImage(tile.get(), dx * tileSize, dy * tileSize, null);
                }
                if (!ok) break;
            }
            if (!ok) return Optional.empty();
        } finally {
            g.dispose();
        }

        BufferedImage scaled = new BufferedImage(outW, outH, BufferedImage.TYPE_INT_RGB);
        Graphics2D g2 = scaled.createGraphics();
        try {
            g2.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            g2.drawImage(canvas, 0, 0, outW, outH, null);
        } finally {
            g2.dispose();
        }

        try {
            ByteArrayOutputStream bos = new ByteArrayOutputStream();
            ImageIO.write(scaled, "png", bos);
            return Optional.of(bos.toByteArray());
        } catch (Exception e) {
            return Optional.empty();
        }
    }

    private static Optional<BufferedImage> downloadTile(int z, int x, int y) {
        int n = 1 << z;
        x = Math.floorMod(x, n);
        y = Math.clamp(y, 0, n - 1);
        String url = "https://tile.openstreetmap.org/" + z + "/" + x + "/" + y + ".png";
        try {
            HttpRequest req = HttpRequest.newBuilder(URI.create(url))
                    .timeout(Duration.ofSeconds(15))
                    .header("User-Agent", UA)
                    .GET()
                    .build();
            HttpResponse<byte[]> resp = HTTP.send(req, HttpResponse.BodyHandlers.ofByteArray());
            if (resp.statusCode() != 200) return Optional.empty();
            return Optional.of(ImageIO.read(new ByteArrayInputStream(resp.body())));
        } catch (Exception e) {
            return Optional.empty();
        }
    }

    private static int lonToTileX(double lon, int z) {
        return (int) Math.floor((lon + 180.0) / 360.0 * (1 << z));
    }

    private static int latToTileY(double lat, int z) {
        double latRad = Math.toRadians(lat);
        double tan = Math.tan(latRad);
        double c = 1.0 / Math.cos(latRad);
        return (int) Math.floor((1.0 - Math.log(tan + c) / Math.PI) / 2.0 * (1 << z));
    }
}
