import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.File;

/**
 * Builds the Dark Enchanting Umbra logo from the original Dark Enchanting icon (src/main/resources/icon.png):
 * the square moon becomes a square, pixel-art total eclipse (black disc, bright rim, stepped violet corona with
 * blocky rays), the scene gets a darker violet grade, a vignette and a faint violet glow behind the book.
 *
 * Usage (from the repository root): java publish/tools/UmbraLogo.java src/main/resources/icon.png publish/logo.png
 */
public class UmbraLogo {
    // the moon in the original icon is an 8x8 texel square drawn with 3 px per texel
    private static final int TEXEL = 3;

    public static void main(String[] args) throws Exception {
        BufferedImage src = ImageIO.read(new File(args[0]));
        int w = src.getWidth();
        int h = src.getHeight();

        // --- find the moon: bright pixels in the upper third
        int minX = w, minY = h, maxX = -1, maxY = -1;
        for (int y = 0; y < h / 3; y++) {
            for (int x = 0; x < w; x++) {
                int rgb = src.getRGB(x, y);
                if (((rgb >> 16) & 255) + ((rgb >> 8) & 255) + (rgb & 255) > 600) {
                    minX = Math.min(minX, x); maxX = Math.max(maxX, x);
                    minY = Math.min(minY, y); maxY = Math.max(maxY, y);
                }
            }
        }
        double mcx = (minX + maxX + 1) / 2.0, mcy = (minY + maxY + 1) / 2.0;

        // night sky colour: average of dark pixels in the top rows
        double skyR = 0, skyG = 0, skyB = 0;
        int n = 0;
        for (int y = 0; y < 40; y++) {
            for (int x = 0; x < w; x++) {
                int rgb = src.getRGB(x, y);
                int r = (rgb >> 16) & 255, g = (rgb >> 8) & 255, b = rgb & 255;
                if (r + g + b < 120) { skyR += r; skyG += g; skyB += b; n++; }
            }
        }
        skyR /= n; skyG /= n; skyB /= n;

        BufferedImage out = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
        double glowEnd = 60;                 // the old moon glow is replaced inside this radius
        double bookX = w * 0.5, bookY = h * 0.42;

        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                int rgb = src.getRGB(x, y);
                double r = (rgb >> 16) & 255, g = (rgb >> 8) & 255, b = rgb & 255;

                // replace the moon and its glow with plain sky (stars outside the glow stay)
                double dm = Math.hypot(x + 0.5 - mcx, y + 0.5 - mcy);
                if (dm < glowEnd) {
                    double t = Math.min(1, Math.max(0, (dm - 45) / (glowEnd - 45)));
                    r = skyR + (r - skyR) * t;
                    g = skyG + (g - skyG) * t;
                    b = skyB + (b - skyB) * t;
                }

                // violet colour grade, slightly darker
                double lum = 0.299 * r + 0.587 * g + 0.114 * b;
                r = lum * 0.25 + r * 0.70 + 6;
                g = lum * 0.15 + g * 0.62;
                b = lum * 0.20 + b * 0.85 + 14;

                // faint violet glow behind the book
                double db = Math.hypot((x - bookX) / 1.3, y - bookY);
                double glow = Math.max(0, 1 - db / 120.0);
                glow = glow * glow * 0.55;
                r += 120 * glow; g += 40 * glow; b += 170 * glow;

                // square pixel-art eclipse, in texel cells centred on the moon
                int u = (int) Math.floor((x + 0.5 - mcx) / TEXEL);
                int v = (int) Math.floor((y + 0.5 - mcy) / TEXEL);
                double cu = Math.abs(u + 0.5), cv = Math.abs(v + 0.5);
                double d = Math.max(cu, cv);              // square (Chebyshev) distance in texels
                boolean onAxis = Math.min(cu, cv) <= 1.0;  // the two centre rows/columns: blocky rays
                if (d <= 4.5) {
                    // black disc, 10x10 texels (a bit larger than the 8x8 moon)
                    r = 5; g = 3; b = 12;
                } else if (d <= 5.5) {
                    // one-texel bright rim
                    r = 245; g = 228; b = 255;
                } else {
                    double c = corona(d, onAxis);
                    r += 200 * c; g += 150 * c; b += 255 * c;
                }

                // vignette
                double dx = (x - w / 2.0) / (w / 2.0), dy = (y - h / 2.0) / (h / 2.0);
                double vg = 1 - 0.38 * Math.pow(Math.min(1.4, Math.hypot(dx, dy)) / 1.4, 2.2);
                r *= vg; g *= vg; b *= vg;

                int ir = (int) Math.max(0, Math.min(255, Math.round(r)));
                int ig = (int) Math.max(0, Math.min(255, Math.round(g)));
                int ib = (int) Math.max(0, Math.min(255, Math.round(b)));
                out.setRGB(x, y, (ir << 16) | (ig << 8) | ib);
            }
        }
        ImageIO.write(out, "png", new File(args[1]));
        System.out.println("wrote " + args[1]);
    }

    /** Stepped corona intensity: square rings fading out, rays along the axes reaching further. */
    private static double corona(double d, boolean onAxis) {
        double[] rings = {0.70, 0.45, 0.28, 0.15, 0.07};       // d = 6.5 .. 10.5
        double[] rays = {0.85, 0.65, 0.50, 0.36, 0.24, 0.15, 0.08, 0.04}; // d = 6.5 .. 13.5
        int step = (int) Math.round(d - 6.5);
        if (onAxis) {
            return step < rays.length ? rays[step] : 0;
        }
        return step < rings.length ? rings[step] : 0;
    }
}
