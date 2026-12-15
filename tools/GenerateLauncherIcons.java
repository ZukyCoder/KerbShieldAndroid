/**
 * Generates the Android launcher icons from the iOS artwork.
 *
 * Usage (JDK 17+, no dependencies):
 *   java tools/GenerateLauncherIcons.java \
 *       "../Kerb Shield/Kerb Shield/Resources/Assets.xcassets/AppIcon.appiconset/KerbShield-AnyAppearance.png" \
 *       app/src/main/res \
 *       app/src/main/play
 *
 * Outputs:
 *   res/mipmap-*dpi/ic_launcher.png            legacy square icon (full-bleed artwork)
 *   res/mipmap-*dpi/ic_launcher_round.png      legacy round icon (masked)
 *   res/mipmap-*dpi/ic_launcher_foreground.png white shield with alpha, 2/3 scale in the 108dp layer
 *   res/mipmap-*dpi/ic_launcher_background.png brand field with the shield inpainted out
 *   res/mipmap-anydpi-v26/ic_launcher.xml      adaptive icon (background + foreground + monochrome)
 *   play/icon.png                              512x512 Play Store icon
 *
 * Notes:
 *  - The exported iOS PNG carries a ~2px white hairline frame; it is cropped so the icon is full-bleed.
 *  - The foreground is drawn at 2/3 of the layer, which makes the shield keep the iOS proportions
 *    inside the 72dp visible area of an adaptive icon.
 *  - The background field fills the visible area exactly and is edge-extended into the outer ring,
 *    so the visible pixels match the original artwork.
 *  - The monochrome layer reuses the foreground drawable (white ink on transparent).
 */
import javax.imageio.ImageIO;
import java.awt.*;
import java.awt.geom.Ellipse2D;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Generates Android launcher icons from the iOS 1024x1024 artwork:
 *  - legacy square + round mipmaps (full-bleed artwork)
 *  - adaptive foreground (white shield only, iOS proportions inside the 72dp visible area)
 *  - adaptive background (artwork with the shield inpainted out, edge-extended so the
 *    visible 72dp region matches the original full-bleed artwork)
 *  - monochrome layer for themed icons
 *  - 512x512 Play Store icon
 */
public class GenerateLauncherIcons {
    static BufferedImage src;
    static BufferedImage ink;
    static BufferedImage background;
    static int bgSample;

    public static void main(String[] args) throws Exception {
        Path srcPath = Path.of(args[0]);
        Path res = Path.of(args[1]);
        Path play = Path.of(args[2]);

        BufferedImage raw = ImageIO.read(srcPath.toFile());
        int crop = 10; // remove the ~2px white hairline export frame
        src = raw.getSubimage(crop, crop, raw.getWidth() - crop * 2, raw.getHeight() - crop * 2);

        boolean[] mask = new boolean[src.getWidth() * src.getHeight()];
        for (int y = 0; y < src.getHeight(); y++)
            for (int x = 0; x < src.getWidth(); x++)
                mask[y * src.getWidth() + x] = rawInk(src.getRGB(x, y) & 0xFFFFFF);

        // Pass 1: rough field estimate, used to build a soft matte.
        BufferedImage fieldLow = inpaintBackground(48, mask);
        ink = extractInk(fieldLow);

        // Pass 2: clean the field using the final matte (covers antialiased halos).
        boolean[] inkMask = new boolean[src.getWidth() * src.getHeight()];
        for (int y = 0; y < src.getHeight(); y++)
            for (int x = 0; x < src.getWidth(); x++)
                inkMask[y * src.getWidth() + x] = (ink.getRGB(x, y) >>> 24) > 0;
        background = inpaintBackground(64, inkMask);
        bgSample = medianBackground();

        Rectangle bbox = inkBounds(ink);
        System.out.printf("source %dx%d%n", src.getWidth(), src.getHeight());
        System.out.println("ink bbox " + bbox);
        System.out.printf("ink spans x %.1f%%..%.1f%%  y %.1f%%..%.1f%%%n",
            100.0 * bbox.x / src.getWidth(), 100.0 * (bbox.x + bbox.width) / src.getWidth(),
            100.0 * bbox.y / src.getHeight(), 100.0 * (bbox.y + bbox.height) / src.getHeight());
        System.out.printf("flat background sample #%06X%n", bgSample);

        int[] legacy = {48, 72, 96, 144, 192};
        int[] layers = {108, 162, 216, 324, 432};
        String[] dens = {"mdpi", "hdpi", "xhdpi", "xxhdpi", "xxxhdpi"};

        for (int i = 0; i < dens.length; i++) {
            Path dir = res.resolve("mipmap-" + dens[i]);
            Files.createDirectories(dir);
            write(legacySquare(legacy[i]), dir.resolve("ic_launcher.png"));
            write(roundIcon(legacy[i]), dir.resolve("ic_launcher_round.png"));
            write(adaptiveInkLayer(layers[i]), dir.resolve("ic_launcher_foreground.png"));
            // The ink layer is white-on-transparent, which is exactly what themed icons need,
            // so the same drawable serves as the monochrome layer.
            write(adaptiveBackgroundLayer(Math.max(48, layers[i] / 2)),
                dir.resolve("ic_launcher_background.png"));
        }

        String adaptive = """
            <?xml version="1.0" encoding="utf-8"?>
            <adaptive-icon xmlns:android="http://schemas.android.com/apk/res/android">
                <background android:drawable="@mipmap/ic_launcher_background" />
                <foreground android:drawable="@mipmap/ic_launcher_foreground" />
                <monochrome android:drawable="@mipmap/ic_launcher_foreground" />
            </adaptive-icon>
            """;
        Path anydpi = res.resolve("mipmap-anydpi-v26");
        Files.createDirectories(anydpi);
        Files.writeString(anydpi.resolve("ic_launcher.xml"), adaptive);
        Files.writeString(anydpi.resolve("ic_launcher_round.xml"), adaptive);

        Files.createDirectories(play);
        write(scaleFull(512), play.resolve("icon.png"));

    }

    /** Anything clearly brighter than the green field (g max in the field is ~92). */
    static boolean rawInk(int rgb) {
        int g = rgb >> 8 & 0xFF;
        return g > 98;
    }

    /**
     * White ink with a soft alpha matte computed against the inpainted field estimate:
     * alpha = (g_px - g_field) / (255 - g_field).
     */
    static BufferedImage extractInk(BufferedImage fieldLow) {
        int w = src.getWidth(), h = src.getHeight();
        int low = fieldLow.getWidth();
        BufferedImage out = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                int rgb = src.getRGB(x, y) & 0xFFFFFF;
                int r = rgb >> 16 & 0xFF, g = rgb >> 8 & 0xFF, b = rgb & 0xFF;
                int max = Math.max(r, Math.max(g, b));
                int min = Math.min(r, Math.min(g, b));
                double sat = max == 0 ? 0 : (double) (max - min) / max;
                // The field is saturated green; blending white desaturates it.
                double gate = 1.0 - smoothstep(sat, 0.35, 0.55);
                int fg = fieldLow.getRGB(x * low / w, y * low / h) >> 8 & 0xFF;
                double alpha = gate * (g - fg) / (double) Math.max(1, 255 - fg);
                alpha = Math.max(0, Math.min(1, alpha));
                if (alpha < 0.05) alpha = 0;
                int a = (int) Math.round(alpha * 255);
                out.setRGB(x, y, a == 0 ? 0 : (a << 24) | 0xFFFFFF);
            }
        }
        return out;
    }

    /** Fills ink pixels by BFS diffusion from the surrounding field, then downsamples. */
    static BufferedImage inpaintBackground(int size, boolean[] inkMask) {
        int w = src.getWidth(), h = src.getHeight();
        int[] rgb = new int[w * h];
        for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) rgb[y * w + x] = src.getRGB(x, y) & 0xFFFFFF;

        ArrayDeque<Integer> queue = new ArrayDeque<>();
        boolean[] filled = new boolean[w * h];
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                int i = y * w + x;
                if (!inkMask[i]) {
                    filled[i] = true;
                } else if (hasFilledNeighbour(x, y, w, h, filled)) {
                    queue.add(i);
                }
            }
        }
        int[] dx = {1, -1, 0, 0};
        int[] dy = {0, 0, 1, -1};
        while (!queue.isEmpty()) {
            int i = queue.poll();
            if (filled[i]) continue;
            int x = i % w, y = i / w;
            long r = 0, g = 0, b = 0; int n = 0;
            for (int d = 0; d < 4; d++) {
                int nx = x + dx[d], ny = y + dy[d];
                if (nx < 0 || ny < 0 || nx >= w || ny >= h) continue;
                int ni = ny * w + nx;
                if (!filled[ni]) continue;
                int c = rgb[ni];
                r += c >> 16 & 0xFF; g += c >> 8 & 0xFF; b += c & 0xFF; n++;
            }
            if (n == 0) continue;
            int c = ((int) (r / n) << 16) | ((int) (g / n) << 8) | (int) (b / n);
            rgb[i] = c;
            filled[i] = true;
            for (int d = 0; d < 4; d++) {
                int nx = x + dx[d], ny = y + dy[d];
                if (nx < 0 || ny < 0 || nx >= w || ny >= h) continue;
                int ni = ny * w + nx;
                if (inkMask[ni] && !filled[ni]) queue.add(ni);
            }
        }

        BufferedImage full = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
        for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) full.setRGB(x, y, rgb[y * w + x]);

        // Low-pass the field: the brand background is a smooth gradient, and removing the
        // sensor noise both looks identical and compresses far better.
        return boxAverage(full, size);
    }

    static boolean hasFilledNeighbour(int x, int y, int w, int h, boolean[] filled) {
        return (x > 0 && filled[y * w + x - 1]) || (x < w - 1 && filled[y * w + x + 1])
            || (y > 0 && filled[(y - 1) * w + x]) || (y < h - 1 && filled[(y + 1) * w + x]);
    }

    static int medianBackground() {
        int w = src.getWidth(), h = src.getHeight();
        List<Integer> rs = new ArrayList<>(), gs = new ArrayList<>(), bs = new ArrayList<>();
        for (int y = 0; y < h; y += 2) for (int x = 0; x < w; x += 2) {
            if ((ink.getRGB(x, y) >>> 24) > 0) continue;
            int c = src.getRGB(x, y) & 0xFFFFFF;
            rs.add(c >> 16 & 0xFF); gs.add(c >> 8 & 0xFF); bs.add(c & 0xFF);
        }
        if (rs.isEmpty()) return 0x003D22;
        Collections.sort(rs); Collections.sort(gs); Collections.sort(bs);
        int m = rs.size() / 2;
        return (rs.get(m) << 16) | (gs.get(m) << 8) | bs.get(m);
    }

    static double smoothstep(double v, double lo, double hi) {
        double t = Math.max(0, Math.min(1, (v - lo) / (hi - lo)));
        return t * t * (3 - 2 * t);
    }

    static Rectangle inkBounds(BufferedImage image) {
        int minX = Integer.MAX_VALUE, minY = Integer.MAX_VALUE, maxX = -1, maxY = -1;
        for (int y = 0; y < image.getHeight(); y++) for (int x = 0; x < image.getWidth(); x++) {
            if ((image.getRGB(x, y) >>> 24) > 40) {
                minX = Math.min(minX, x); minY = Math.min(minY, y);
                maxX = Math.max(maxX, x); maxY = Math.max(maxY, y);
            }
        }
        if (maxX < 0) return new Rectangle(0, 0, image.getWidth(), image.getHeight());
        return new Rectangle(minX, minY, maxX - minX + 1, maxY - minY + 1);
    }

    static BufferedImage scaleFull(int size) {
        return resample(src, size, size);
    }

    /** Multiplies the image alpha by an antialiased shape mask. */
    static BufferedImage applyShape(BufferedImage image, Shape shape) {
        int w = image.getWidth(), h = image.getHeight();
        BufferedImage mask = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        Graphics2D gm = quality(mask);
        gm.setColor(Color.WHITE);
        gm.fill(shape);
        gm.dispose();

        BufferedImage out = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                int coverage = mask.getRGB(x, y) >>> 24;
                int pixel = image.getRGB(x, y);
                int alpha = (pixel >>> 24) * coverage / 255;
                out.setRGB(x, y, alpha == 0 ? 0 : (alpha << 24) | (pixel & 0xFFFFFF));
            }
        }
        return out;
    }

    /**
     * Legacy square icon. iOS applies its own superellipse mask, so mirroring that here keeps the
     * visible artwork identical and gives the shape Android's legacy icons expect.
     */
    static BufferedImage legacySquare(int size) {
        float radius = size * 0.45f;
        return applyShape(scaleFull(size), new RoundRectangle2D.Float(0, 0, size, size, radius, radius));
    }

    static BufferedImage roundIcon(int size) {
        return applyShape(scaleFull(size), new Ellipse2D.Float(0, 0, size, size));
    }

    /** Ink drawn at 2/3 scale so it keeps the iOS proportions inside the 72dp visible area. */
    static BufferedImage adaptiveInkLayer(int layer) {
        BufferedImage out = new BufferedImage(layer, layer, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = quality(out);
        int size = (int) Math.round(layer * 2.0 / 3.0);
        int offset = (layer - size) / 2;
        g.drawImage(resample(ink, size, size), offset, offset, null);
        g.dispose();
        return out;
    }

    /**
     * The artwork fills the visible 72dp area exactly; the outer ring repeats the nearest edge
     * pixel, so the visible result is identical to the full-bleed legacy icon.
     */
    static BufferedImage adaptiveBackgroundLayer(int layer) {
        int inner = (int) Math.round(layer * 2.0 / 3.0);
        int offset = (layer - inner) / 2;
        BufferedImage scaled = resample(background, inner, inner);

        BufferedImage out = new BufferedImage(layer, layer, BufferedImage.TYPE_INT_RGB);
        for (int y = 0; y < layer; y++) {
            int sy = Math.max(0, Math.min(inner - 1, y - offset));
            for (int x = 0; x < layer; x++) {
                int sx = Math.max(0, Math.min(inner - 1, x - offset));
                out.setRGB(x, y, scaled.getRGB(sx, sy));
            }
        }
        return out;
    }

    static Graphics2D quality(BufferedImage image) {
        Graphics2D g = image.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
        g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
        return g;
    }

    /** Exact area average over integer cells; deterministic and noise-free. */
    static BufferedImage boxAverage(BufferedImage in, int outSize) {
        int w = in.getWidth(), h = in.getHeight();
        BufferedImage out = new BufferedImage(outSize, outSize, BufferedImage.TYPE_INT_RGB);
        int[] px = in.getRGB(0, 0, w, h, null, 0, w);
        for (int oy = 0; oy < outSize; oy++) {
            int y0 = (int) ((long) oy * h / outSize);
            int y1 = Math.max(y0 + 1, (int) ((long) (oy + 1) * h / outSize));
            for (int ox = 0; ox < outSize; ox++) {
                int x0 = (int) ((long) ox * w / outSize);
                int x1 = Math.max(x0 + 1, (int) ((long) (ox + 1) * w / outSize));
                long r = 0, g = 0, b = 0; int n = 0;
                for (int y = y0; y < y1; y++) {
                    int row = y * w;
                    for (int x = x0; x < x1; x++) {
                        int c = px[row + x];
                        r += c >> 16 & 0xFF; g += c >> 8 & 0xFF; b += c & 0xFF; n++;
                    }
                }
                out.setRGB(ox, oy, ((int) (r / n) << 16) | ((int) (g / n) << 8) | (int) (b / n));
            }
        }
        return out;
    }

    /** Area-averaging when shrinking (bicubic alone point-samples and keeps noise). */
    static BufferedImage resample(BufferedImage in, int w, int h) {
        BufferedImage out = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = out.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        if (w < in.getWidth() || h < in.getHeight()) {
            Image scaled = in.getScaledInstance(w, h, Image.SCALE_AREA_AVERAGING);
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            g.drawImage(scaled, 0, 0, null);
        } else {
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
            g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
            g.drawImage(in, 0, 0, w, h, null);
        }
        g.dispose();
        return out;
    }

    static void write(BufferedImage image, Path path) throws Exception {
        ImageIO.write(image, "png", path.toFile());
    }
}
