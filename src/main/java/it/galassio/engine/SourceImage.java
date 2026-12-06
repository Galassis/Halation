package it.galassio.engine;

import java.awt.image.BufferedImage;
import java.awt.image.Raster;
import java.io.IOException;
import java.nio.file.Path;
import java.util.stream.IntStream;
import javax.imageio.ImageIO;

/** Decoded photo kept in compact integer form; produces linear float images on demand. */
public final class SourceImage {
    public final int width;
    public final int height;
    private final int[] argb;
    private final short[] rgb16;
    private final java.util.LinkedHashMap<Integer, FloatImage> proxies = new java.util.LinkedHashMap<>();

    private SourceImage(int w, int h, int[] argb, short[] rgb16) {
        this.width = w;
        this.height = h;
        this.argb = argb;
        this.rgb16 = rgb16;
    }

    public static SourceImage load(Path path) throws IOException {
        BufferedImage img = ImageIO.read(path.toFile());
        if (img == null) {
            throw new IOException("Unsupported or corrupt image: " + path.getFileName());
        }
        return fromBuffered(img);
    }

    public static SourceImage fromBuffered(BufferedImage img) {
        int w = img.getWidth();
        int h = img.getHeight();
        Raster raster = img.getRaster();
        if (raster.getDataBuffer().getDataType() == java.awt.image.DataBuffer.TYPE_USHORT && raster.getNumBands() >= 3
                && img.getColorModel().getColorSpace().getType() == java.awt.color.ColorSpace.TYPE_RGB) {
            short[] d = new short[w * h * 3];
            int[] row = new int[w * raster.getNumBands()];
            int nb = raster.getNumBands();
            for (int y = 0; y < h; y++) {
                raster.getPixels(0, y, w, 1, row);
                for (int x = 0; x < w; x++) {
                    int o = (y * w + x) * 3;
                    d[o] = (short) row[x * nb];
                    d[o + 1] = (short) row[x * nb + 1];
                    d[o + 2] = (short) row[x * nb + 2];
                }
            }
            return new SourceImage(w, h, null, d);
        }
        int[] px = new int[w * h];
        img.getRGB(0, 0, w, h, px, 0, w);
        return new SourceImage(w, h, px, null);
    }

    public static SourceImage fromArgb(int w, int h, int[] argb) {
        return new SourceImage(w, h, argb, null);
    }

    private void decode(int index, float[] out, int o) {
        if (rgb16 != null) {
            int i = index * 3;
            out[o] = ColorSpaces.decode16(rgb16[i]);
            out[o + 1] = ColorSpaces.decode16(rgb16[i + 1]);
            out[o + 2] = ColorSpaces.decode16(rgb16[i + 2]);
        } else {
            int p = argb[index];
            out[o] = ColorSpaces.DEC8[(p >> 16) & 255];
            out[o + 1] = ColorSpaces.DEC8[(p >> 8) & 255];
            out[o + 2] = ColorSpaces.DEC8[p & 255];
        }
    }

    /** Full-resolution linear-light image. */
    public FloatImage full() {
        FloatImage out = new FloatImage(width, height);
        IntStream.range(0, height).parallel().forEach(y -> {
            for (int x = 0; x < width; x++) {
                int i = y * width + x;
                decode(i, out.d, i * 3);
            }
        });
        return out;
    }

    /** Area-averaged (in linear light) downscale so that the longest side is at most maxDim. Cached. */
    public synchronized FloatImage proxy(int maxDim) {
        FloatImage cached = proxies.get(maxDim);
        if (cached != null) {
            return cached;
        }
        int longest = Math.max(width, height);
        if (longest <= maxDim) {
            FloatImage f = full();
            remember(maxDim, f);
            return f;
        }
        double f = longest / (double) maxDim;
        int pw = Math.max(1, (int) Math.round(width / f));
        int ph = Math.max(1, (int) Math.round(height / f));
        FloatImage out = new FloatImage(pw, ph);
        final double fx = width / (double) pw;
        final double fy = height / (double) ph;
        IntStream.range(0, ph).parallel().forEach(y -> {
            int y0 = (int) Math.floor(y * fy);
            int y1 = Math.min(height, Math.max(y0 + 1, (int) Math.ceil((y + 1) * fy)));
            float[] tmp = new float[3];
            for (int x = 0; x < pw; x++) {
                int x0 = (int) Math.floor(x * fx);
                int x1 = Math.min(width, Math.max(x0 + 1, (int) Math.ceil((x + 1) * fx)));
                double r = 0;
                double g = 0;
                double b = 0;
                for (int yy = y0; yy < y1; yy++) {
                    for (int xx = x0; xx < x1; xx++) {
                        decode(yy * width + xx, tmp, 0);
                        r += tmp[0];
                        g += tmp[1];
                        b += tmp[2];
                    }
                }
                double n = (double) (y1 - y0) * (x1 - x0);
                int o = (y * pw + x) * 3;
                out.d[o] = (float) (r / n);
                out.d[o + 1] = (float) (g / n);
                out.d[o + 2] = (float) (b / n);
            }
        });
        remember(maxDim, out);
        return out;
    }

    private void remember(int key, FloatImage f) {
        proxies.put(key, f);
        while (proxies.size() > 3) {
            Integer oldest = proxies.keySet().iterator().next();
            proxies.remove(oldest);
        }
    }

    public synchronized void dropProxies() {
        proxies.clear();
    }
}
