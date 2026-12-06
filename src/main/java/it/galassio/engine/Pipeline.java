package it.galassio.engine;

import java.util.function.BooleanSupplier;
import java.util.stream.IntStream;

/**
 * The develop pipeline. Input is a linear-light image (full resolution or a proxy), output is a
 * display-encoded (sRGB) float image in 0..1. Preview and export run exactly the same code; spatial
 * radii are expressed relative to image size (or via {@code scale} for physical-pixel operations) so a
 * proxy render matches the full render.
 *
 * Stage order: orient/crop/straighten -> white balance + exposure (linear) -> tone (contrast, highlights,
 * shadows, whites, blacks) -> tone curves -> HSL -> vibrance/saturation -> colour grading -> 3D LUT ->
 * noise reduction -> dehaze -> texture/clarity -> sharpening -> halation -> vignette -> grain.
 */
public final class Pipeline {
    public static final class Cancelled extends RuntimeException {
        public Cancelled() {
            super("render cancelled", null, false, false);
        }
    }

    private static final float[] BAND_CENTERS = {0, 30, 60, 120, 180, 240, 275, 320, 360};

    private Pipeline() {
    }

    /** @param scale proxyWidth / sourceFullWidth (1.0 for a full-resolution render). */
    public static FloatImage render(FloatImage linear, Settings s, double scale, BooleanSupplier cancelled) {
        FloatImage geo = geometry(linear, s);
        check(cancelled);
        FloatImage out = pointwise(geo, s);
        check(cancelled);
        final int w = out.w;
        final int h = out.h;
        final double nrL = s.get("nr_luma") / 100.0;
        final double nrC = s.get("nr_color") / 100.0;
        if (nrL > 0 || nrC > 0) {
            noiseReduction(out, nrL, nrC, scale);
            check(cancelled);
        }
        double dehaze = s.get("dehaze") / 100.0;
        if (dehaze != 0) {
            dehaze(out, dehaze);
            check(cancelled);
        }
        double clarity = s.get("clarity") / 100.0;
        double texture = s.get("texture") / 100.0;
        if (clarity != 0 || texture != 0) {
            localContrast(out, clarity, texture);
            check(cancelled);
        }
        double sharp = s.get("sharp_amount");
        if (sharp > 0) {
            sharpen(out, sharp / 100.0, s.get("sharp_radius") * scale, s.get("sharp_detail") / 100.0,
                    s.get("sharp_masking") / 100.0);
            check(cancelled);
        }
        double hal = s.get("halation_amount") / 100.0;
        if (hal > 0) {
            halation(out, hal, s.get("halation_radius") / 100.0, s.get("halation_threshold") / 100.0);
            check(cancelled);
        }
        double vig = s.get("vignette_amount");
        if (vig != 0) {
            vignette(out, vig / 100.0, s.get("vignette_midpoint") / 100.0, s.get("vignette_feather") / 100.0,
                    s.get("vignette_roundness") / 100.0);
        }
        double grain = s.get("grain_amount");
        if (grain > 0) {
            grain(out, grain / 100.0, s.get("grain_size") / 100.0, s.get("grain_rough") / 100.0, scale);
        }
        clamp01(out.d, w * h * 3);
        return out;
    }

    private static void check(BooleanSupplier c) {
        if (c != null && c.getAsBoolean()) {
            throw new Cancelled();
        }
    }

    // ------------------------------------------------------------------ geometry

    /** Dimensions of the image after rotate/flip/crop for an input of w x h. */
    public static int[] outputSize(int w, int h, Settings s) {
        int rot = (int) s.get("rot90");
        int W = (rot % 2 == 1) ? h : w;
        int H = (rot % 2 == 1) ? w : h;
        double cw = Math.min(1, s.get("crop_w"));
        double ch = Math.min(1, s.get("crop_h"));
        return new int[] {Math.max(1, (int) Math.round(cw * W)), Math.max(1, (int) Math.round(ch * H))};
    }

    static FloatImage geometry(FloatImage src, Settings s) {
        int rot = ((int) s.get("rot90")) & 3;
        boolean fh = s.get("flip_h") > 0.5;
        boolean fv = s.get("flip_v") > 0.5;
        FloatImage img = src;
        if (rot != 0 || fh || fv) {
            img = orient(src, rot, fh, fv);
        }
        double cx = s.get("crop_x");
        double cy = s.get("crop_y");
        double cw = Math.min(s.get("crop_w"), 1 - cx);
        double ch = Math.min(s.get("crop_h"), 1 - cy);
        double angle = Math.toRadians(s.get("straighten"));
        boolean fullCrop = cx <= 0 && cy <= 0 && cw >= 0.9999 && ch >= 0.9999;
        if (fullCrop && angle == 0) {
            return img;
        }
        final FloatImage in = img;
        final int W = in.w;
        final int H = in.h;
        final int ow = Math.max(1, (int) Math.round(cw * W));
        final int oh = Math.max(1, (int) Math.round(ch * H));
        final FloatImage out = new FloatImage(ow, oh);
        if (angle == 0) {
            final int x0 = (int) Math.round(cx * W);
            final int y0 = (int) Math.round(cy * H);
            IntStream.range(0, oh).parallel().forEach(y -> {
                int sy = Math.min(H - 1, y0 + y);
                for (int x = 0; x < ow; x++) {
                    int sx = Math.min(W - 1, x0 + x);
                    int si = (sy * W + sx) * 3;
                    int di = (y * ow + x) * 3;
                    out.d[di] = in.d[si];
                    out.d[di + 1] = in.d[si + 1];
                    out.d[di + 2] = in.d[si + 2];
                }
            });
            return out;
        }
        // Straighten is defined on the whole oriented image (auto-zoomed so no empty corners show);
        // the crop rectangle is then taken from that straightened frame.
        final double ca = Math.cos(angle);
        final double sa = Math.sin(angle);
        double aa = Math.abs(angle);
        final double zoom = Math.cos(aa) + Math.sin(aa) * Math.max((double) W / H, (double) H / W);
        final double inv = 1.0 / zoom;
        final double x0 = Math.round(cx * W);
        final double y0 = Math.round(cy * H);
        IntStream.range(0, oh).parallel().forEach(y -> {
            for (int x = 0; x < ow; x++) {
                double u = (x0 + x + 0.5 - W / 2.0) * inv;
                double v = (y0 + y + 0.5 - H / 2.0) * inv;
                double sx = W / 2.0 + u * ca - v * sa - 0.5;
                double sy = H / 2.0 + u * sa + v * ca - 0.5;
                bilinear(in, sx, sy, out.d, (y * ow + x) * 3);
            }
        });
        return out;
    }

    private static void bilinear(FloatImage in, double sx, double sy, float[] out, int o) {
        int x0 = (int) Math.floor(sx);
        int y0 = (int) Math.floor(sy);
        float fx = (float) (sx - x0);
        float fy = (float) (sy - y0);
        int xa = Math.max(0, Math.min(in.w - 1, x0));
        int xb = Math.max(0, Math.min(in.w - 1, x0 + 1));
        int ya = Math.max(0, Math.min(in.h - 1, y0));
        int yb = Math.max(0, Math.min(in.h - 1, y0 + 1));
        for (int c = 0; c < 3; c++) {
            float a = in.d[(ya * in.w + xa) * 3 + c];
            float b = in.d[(ya * in.w + xb) * 3 + c];
            float cc = in.d[(yb * in.w + xa) * 3 + c];
            float d = in.d[(yb * in.w + xb) * 3 + c];
            float top = a + (b - a) * fx;
            float bot = cc + (d - cc) * fx;
            out[o + c] = top + (bot - top) * fy;
        }
    }

    private static FloatImage orient(FloatImage src, int rot, boolean fh, boolean fv) {
        final int w = src.w;
        final int h = src.h;
        final int ow = (rot % 2 == 1) ? h : w;
        final int oh = (rot % 2 == 1) ? w : h;
        final FloatImage out = new FloatImage(ow, oh);
        IntStream.range(0, oh).parallel().forEach(y -> {
            for (int x = 0; x < ow; x++) {
                int xx = fh ? ow - 1 - x : x;
                int yy = fv ? oh - 1 - y : y;
                int sx;
                int sy;
                switch (rot) {
                    case 1 -> {
                        sx = yy;
                        sy = h - 1 - xx;
                    }
                    case 2 -> {
                        sx = w - 1 - xx;
                        sy = h - 1 - yy;
                    }
                    case 3 -> {
                        sx = w - 1 - yy;
                        sy = xx;
                    }
                    default -> {
                        sx = xx;
                        sy = yy;
                    }
                }
                int si = (sy * w + sx) * 3;
                int di = (y * ow + x) * 3;
                out.d[di] = src.d[si];
                out.d[di + 1] = src.d[si + 1];
                out.d[di + 2] = src.d[si + 2];
            }
        });
        return out;
    }

    // ------------------------------------------------------------------ white balance helper

    /** Computes temp/tint (-100..100) that neutralises a linear-light sample. */
    public static double[] whiteBalanceFromNeutral(double r, double g, double b) {
        r = Math.max(r, 1e-4);
        g = Math.max(g, 1e-4);
        b = Math.max(b, 1e-4);
        double a = log2(b / r) / 0.9;
        double t = (0.45 * a - log2(b / g)) / 0.3;
        return new double[] {clampD(a * 100, -100, 100), clampD(t * 100, -100, 100)};
    }

    private static double log2(double x) {
        return Math.log(x) / Math.log(2);
    }

    private static double clampD(double v, double lo, double hi) {
        return Math.max(lo, Math.min(hi, v));
    }

    // ------------------------------------------------------------------ pointwise colour

    private static final class Pre {
        float gr;
        float gg;
        float gb;
        boolean toneOn;
        float[] toneLut;
        boolean curveOn;
        float[] cr;
        float[] cg;
        float[] cb;
        boolean hslOn;
        final float[] hH = new float[9];
        final float[] hS = new float[9];
        final float[] hL = new float[9];
        float sat;
        float vib;
        boolean satOn;
        boolean wheelsOn;
        final float[] liftV = new float[3];
        final float[] gainM = {1, 1, 1};
        final float[] gammaE = {1, 1, 1};
        final float[] offV = new float[3];
        boolean gradeOn;
        final float[][] tint = new float[4][3];
        final float[] lum = new float[4];
        float s0;
        float h0;
        float width;
        CubeLut lut;
        float lutMix;
    }

    private static Pre prepare(Settings s) {
        Pre p = new Pre();
        double a = s.get("temp") / 100.0;
        double ti = s.get("tint") / 100.0;
        double rg = Math.pow(2, 0.45 * a);
        double bg = Math.pow(2, -0.45 * a);
        double gg = Math.pow(2, -0.3 * ti);
        double norm = 0.2126 * rg + 0.7152 * gg + 0.0722 * bg;
        double ex = Math.pow(2, s.get("exposure"));
        p.gr = (float) (rg / norm * ex);
        p.gg = (float) (gg / norm * ex);
        p.gb = (float) (bg / norm * ex);

        double con = s.get("contrast") / 100.0;
        double hi = s.get("highlights") / 100.0;
        double sh = s.get("shadows") / 100.0;
        double wh = s.get("whites") / 100.0;
        double bl = s.get("blacks") / 100.0;
        if (con != 0 || hi != 0 || sh != 0 || wh != 0 || bl != 0) {
            p.toneOn = true;
            p.toneLut = buildToneLut(con, hi, sh, wh, bl);
        }
        boolean anyCurve = false;
        for (double[] c : s.curves) {
            anyCurve |= !Settings.isIdentityCurve(c);
        }
        if (anyCurve) {
            p.curveOn = true;
            float[] m = ToneCurves.build(s.curves[Settings.CH_MASTER]);
            float[] r = ToneCurves.build(s.curves[Settings.CH_RED]);
            float[] g = ToneCurves.build(s.curves[Settings.CH_GREEN]);
            float[] b = ToneCurves.build(s.curves[Settings.CH_BLUE]);
            int n = ToneCurves.SIZE;
            p.cr = new float[n + 1];
            p.cg = new float[n + 1];
            p.cb = new float[n + 1];
            for (int i = 0; i <= n; i++) {
                p.cr[i] = lookup(m, r[i]);
                p.cg[i] = lookup(m, g[i]);
                p.cb[i] = lookup(m, b[i]);
            }
        }
        boolean hsl = false;
        for (int band = 0; band < 8; band++) {
            p.hH[band] = (float) (s.get(Params.hsl("hue", band)) / 100.0);
            p.hS[band] = (float) (s.get(Params.hsl("sat", band)) / 100.0);
            p.hL[band] = (float) (s.get(Params.hsl("lum", band)) / 100.0);
            hsl |= p.hH[band] != 0 || p.hS[band] != 0 || p.hL[band] != 0;
        }
        p.hH[8] = p.hH[0];
        p.hS[8] = p.hS[0];
        p.hL[8] = p.hL[0];
        p.hslOn = hsl;
        p.sat = (float) (s.get("saturation") / 100.0);
        p.vib = (float) (s.get("vibrance") / 100.0);
        p.satOn = p.sat != 0 || p.vib != 0;

        boolean grade = false;
        for (int r = 0; r < 4; r++) {
            String name = Params.RANGES[r];
            double hue = s.get(Params.cg(name, "hue"));
            double sat = s.get(Params.cg(name, "sat")) / 100.0;
            double lum = s.get(Params.cg(name, "lum")) / 100.0;
            float[] rgb = hsvToRgb((float) hue, 1f, 1f);
            float l = ColorSpaces.luma(rgb[0], rgb[1], rgb[2]);
            for (int c = 0; c < 3; c++) {
                p.tint[r][c] = (float) ((rgb[c] - l) * sat * 0.35);
            }
            p.lum[r] = (float) (lum * 0.25);
            grade |= sat > 0 || lum != 0;
        }
        p.gradeOn = grade;
        boolean wheels = false;
        for (String w : Params.WHEELS) {
            double sat = s.get("wh_" + w + "_sat") / 100.0;
            double lum = s.get("wh_" + w + "_lum") / 100.0;
            float[] rgb = hsvToRgb((float) s.get("wh_" + w + "_hue"), 1f, 1f);
            float l = ColorSpaces.luma(rgb[0], rgb[1], rgb[2]);
            for (int c = 0; c < 3; c++) {
                double tint = (rgb[c] - l) * sat;
                switch (w) {
                    case "lift" -> p.liftV[c] = (float) (tint * 0.30 + lum * 0.25);
                    case "gain" -> p.gainM[c] = (float) Math.max(0.0, 1 + tint * 0.9 + lum * 0.6);
                    case "gamma" -> p.gammaE[c] = (float) Math.pow(2, -(tint * 1.5 + lum * 1.0));
                    default -> p.offV[c] = (float) (tint * 0.15 + lum * 0.15);
                }
            }
            wheels |= sat > 0 || lum != 0;
        }
        p.wheelsOn = wheels;
        double blending = s.get("cg_blending") / 100.0;
        double balance = s.get("cg_balance") / 100.0;
        p.s0 = (float) (0.33 - 0.15 * balance);
        p.h0 = (float) (0.66 - 0.15 * balance);
        p.width = (float) (0.06 + 0.3 * blending);

        double mix = s.get("lut_intensity") / 100.0;
        if (s.lut != null && mix > 0) {
            p.lut = s.lut;
            p.lutMix = (float) mix;
        }
        return p;
    }

    private static float lookup(float[] lut, float x) {
        if (x <= 0) {
            return lut[0];
        }
        if (x >= 1) {
            return lut[ToneCurves.SIZE];
        }
        float f = x * ToneCurves.SIZE;
        int i = (int) f;
        return lut[i] + (lut[i + 1] - lut[i]) * (f - i);
    }

    private static float[] buildToneLut(double con, double hi, double sh, double wh, double bl) {
        int n = ToneCurves.SIZE;
        float[] lut = new float[n + 1];
        double g = con > 0 ? 1 + con * 1.5 : 1.0 / (1 - con * 1.5);
        for (int i = 0; i <= n; i++) {
            double x = i / (double) n;
            if (con != 0) {
                x = x < 0.5 ? 0.5 * Math.pow(2 * x, g) : 1 - 0.5 * Math.pow(2 * (1 - x), g);
            }
            double u;
            u = (x - 0.22) / 0.28;
            x += sh * 0.22 * Math.exp(-u * u);
            u = (x - 0.78) / 0.28;
            x += hi * 0.22 * Math.exp(-u * u);
            x += wh * 0.25 * Math.pow(Math.max(0, Math.min(1, x)), 5);
            x += bl * 0.2 * Math.pow(1 - Math.max(0, Math.min(1, x)), 4);
            lut[i] = (float) Math.max(0, x);
            if (i > 0 && lut[i] < lut[i - 1]) {
                lut[i] = lut[i - 1];
            }
        }
        return lut;
    }

    private static FloatImage pointwise(FloatImage src, Settings s) {
        final Pre p = prepare(s);
        final FloatImage out = new FloatImage(src.w, src.h);
        final float[] in = src.d;
        final float[] o = out.d;
        final int w = src.w;
        IntStream.range(0, src.h).parallel().forEach(y -> {
            float[] tmp = new float[3];
            for (int x = 0; x < w; x++) {
                int i = (y * w + x) * 3;
                float r = ColorSpaces.encode(in[i] * p.gr);
                float g = ColorSpaces.encode(in[i + 1] * p.gg);
                float b = ColorSpaces.encode(in[i + 2] * p.gb);
                if (p.toneOn) {
                    float l = ColorSpaces.luma(r, g, b);
                    float l2;
                    if (l <= 0) {
                        l2 = p.toneLut[0];
                    } else if (l >= 1) {
                        l2 = l + (p.toneLut[ToneCurves.SIZE] - 1f);
                    } else {
                        l2 = lookup(p.toneLut, l);
                    }
                    float k = 1f + (l2 - l) / Math.max(l, 0.08f);
                    k = Math.max(0f, Math.min(4f, k));
                    r *= k;
                    g *= k;
                    b *= k;
                    float corr = l2 - ColorSpaces.luma(r, g, b);
                    r += corr;
                    g += corr;
                    b += corr;
                }
                if (p.curveOn) {
                    r = lookup(p.cr, r);
                    g = lookup(p.cg, g);
                    b = lookup(p.cb, b);
                } else {
                    r = clamp(r);
                    g = clamp(g);
                    b = clamp(b);
                }
                if (p.hslOn) {
                    hslAdjust(p, r, g, b, tmp);
                    r = tmp[0];
                    g = tmp[1];
                    b = tmp[2];
                }
                if (p.satOn) {
                    float l = ColorSpaces.luma(r, g, b);
                    float mx = Math.max(r, Math.max(g, b));
                    float mn = Math.min(r, Math.min(g, b));
                    float sat = mx <= 1e-5f ? 0 : (mx - mn) / mx;
                    float f = 1f + p.sat;
                    if (p.vib != 0) {
                        float skin = 0f;
                        if (mx > mn) {
                            float hue = hueOf(r, g, b, mx, mn);
                            skin = bump(hue, 8f, 45f);
                        }
                        f *= Math.max(0f, 1f + p.vib * (1f - sat) * (1f - 0.55f * skin));
                    }
                    f = Math.max(0f, f);
                    r = l + (r - l) * f;
                    g = l + (g - l) * f;
                    b = l + (b - l) * f;
                }
                if (p.gradeOn) {
                    float l = ColorSpaces.luma(clamp(r), clamp(g), clamp(b));
                    float sw = 1f - smooth(p.s0 - p.width, p.s0 + p.width, l);
                    float hw = smooth(p.h0 - p.width, p.h0 + p.width, l);
                    float mw = Math.max(0f, 1f - sw - hw);
                    float lv = sw * p.lum[0] + mw * p.lum[1] + hw * p.lum[2] + p.lum[3];
                    r += sw * p.tint[0][0] + mw * p.tint[1][0] + hw * p.tint[2][0] + p.tint[3][0] + lv;
                    g += sw * p.tint[0][1] + mw * p.tint[1][1] + hw * p.tint[2][1] + p.tint[3][1] + lv;
                    b += sw * p.tint[0][2] + mw * p.tint[1][2] + hw * p.tint[2][2] + p.tint[3][2] + lv;
                }
                if (p.wheelsOn) {
                    r = clamp(r);
                    g = clamp(g);
                    b = clamp(b);
                    r = r * p.gainM[0] + p.liftV[0] * (1f - r) + p.offV[0];
                    g = g * p.gainM[1] + p.liftV[1] * (1f - g) + p.offV[1];
                    b = b * p.gainM[2] + p.liftV[2] * (1f - b) + p.offV[2];
                    r = (float) Math.pow(clamp(r), p.gammaE[0]);
                    g = (float) Math.pow(clamp(g), p.gammaE[1]);
                    b = (float) Math.pow(clamp(b), p.gammaE[2]);
                }
                r = clamp(r);
                g = clamp(g);
                b = clamp(b);
                if (p.lut != null) {
                    p.lut.apply(r, g, b, tmp, 0);
                    r += (tmp[0] - r) * p.lutMix;
                    g += (tmp[1] - g) * p.lutMix;
                    b += (tmp[2] - b) * p.lutMix;
                }
                o[i] = r;
                o[i + 1] = g;
                o[i + 2] = b;
            }
        });
        return out;
    }

    private static void hslAdjust(Pre p, float r, float g, float b, float[] out) {
        float mx = Math.max(r, Math.max(g, b));
        float mn = Math.min(r, Math.min(g, b));
        float delta = mx - mn;
        if (delta < 1e-4f || mx <= 1e-4f) {
            out[0] = r;
            out[1] = g;
            out[2] = b;
            return;
        }
        float h = hueOf(r, g, b, mx, mn);
        float s = delta / mx;
        float v = mx;
        int i = 0;
        while (i < 7 && h >= BAND_CENTERS[i + 1]) {
            i++;
        }
        float t = (h - BAND_CENTERS[i]) / (BAND_CENTERS[i + 1] - BAND_CENTERS[i]);
        t = t * t * (3f - 2f * t);
        float dh = p.hH[i] + (p.hH[i + 1] - p.hH[i]) * t;
        float ds = p.hS[i] + (p.hS[i + 1] - p.hS[i]) * t;
        float dl = p.hL[i] + (p.hL[i + 1] - p.hL[i]) * t;
        float cw = Math.min(1f, s * 5f);
        h += dh * 30f * cw;
        if (h < 0) {
            h += 360f;
        } else if (h >= 360f) {
            h -= 360f;
        }
        s = Math.max(0f, Math.min(1f, s * (1f + ds * cw)));
        v = Math.max(0f, v * (1f + dl * 0.6f * cw));
        hsvToRgb(h, s, Math.min(v, 1f), out);
    }

    private static float hueOf(float r, float g, float b, float mx, float mn) {
        float d = mx - mn;
        float h;
        if (mx == r) {
            h = 60f * (((g - b) / d) % 6f);
        } else if (mx == g) {
            h = 60f * ((b - r) / d + 2f);
        } else {
            h = 60f * ((r - g) / d + 4f);
        }
        return h < 0 ? h + 360f : h;
    }

    static float[] hsvToRgb(float h, float s, float v) {
        float[] o = new float[3];
        hsvToRgb(h, s, v, o);
        return o;
    }

    static void hsvToRgb(float h, float s, float v, float[] o) {
        h = ((h % 360f) + 360f) % 360f;
        float c = v * s;
        float hp = h / 60f;
        float x = c * (1f - Math.abs(hp % 2f - 1f));
        float m = v - c;
        float r;
        float g;
        float b;
        if (hp < 1) {
            r = c;
            g = x;
            b = 0;
        } else if (hp < 2) {
            r = x;
            g = c;
            b = 0;
        } else if (hp < 3) {
            r = 0;
            g = c;
            b = x;
        } else if (hp < 4) {
            r = 0;
            g = x;
            b = c;
        } else if (hp < 5) {
            r = x;
            g = 0;
            b = c;
        } else {
            r = c;
            g = 0;
            b = x;
        }
        o[0] = r + m;
        o[1] = g + m;
        o[2] = b + m;
    }

    private static float bump(float v, float lo, float hi) {
        if (v <= lo || v >= hi) {
            return 0f;
        }
        float t = (v - lo) / (hi - lo);
        return (float) Math.sin(Math.PI * t);
    }

    private static float smooth(float e0, float e1, float x) {
        if (e1 <= e0) {
            return x < e0 ? 0f : 1f;
        }
        float t = Math.max(0f, Math.min(1f, (x - e0) / (e1 - e0)));
        return t * t * (3f - 2f * t);
    }

    private static float clamp(float v) {
        return v < 0f ? 0f : Math.min(v, 1f);
    }

    private static void clamp01(float[] d, int n) {
        IntStream.range(0, (n + 4095) / 4096).parallel().forEach(blk -> {
            int end = Math.min(n, (blk + 1) * 4096);
            for (int i = blk * 4096; i < end; i++) {
                d[i] = clamp(d[i]);
            }
        });
    }

    // ------------------------------------------------------------------ spatial stages

    private static float[] lumaPlane(FloatImage img) {
        float[] y = new float[img.w * img.h];
        final float[] d = img.d;
        IntStream.range(0, img.h).parallel().forEach(row -> {
            for (int x = 0; x < img.w; x++) {
                int i = row * img.w + x;
                y[i] = ColorSpaces.luma(d[i * 3], d[i * 3 + 1], d[i * 3 + 2]);
            }
        });
        return y;
    }

    private static void noiseReduction(FloatImage img, double lumaAmt, double colorAmt, double scale) {
        final int w = img.w;
        final int h = img.h;
        final float[] d = img.d;
        if (lumaAmt > 0) {
            double sigma = Math.max(0.6, (1.0 + lumaAmt * 3.0) * scale);
            float[] blur = Blur.gaussian(d, w, h, 3, sigma);
            final float strength = (float) lumaAmt;
            final float thr = (float) (0.012 + 0.05 * lumaAmt);
            IntStream.range(0, h).parallel().forEach(y -> {
                for (int x = 0; x < w; x++) {
                    int i = (y * w + x) * 3;
                    float diff = Math.max(Math.abs(d[i] - blur[i]),
                            Math.max(Math.abs(d[i + 1] - blur[i + 1]), Math.abs(d[i + 2] - blur[i + 2])));
                    float wgt = strength * (1f - smooth(thr * 0.5f, thr * 2.5f, diff));
                    d[i] += (blur[i] - d[i]) * wgt;
                    d[i + 1] += (blur[i + 1] - d[i + 1]) * wgt;
                    d[i + 2] += (blur[i + 2] - d[i + 2]) * wgt;
                }
            });
        }
        if (colorAmt > 0) {
            float[] chroma = new float[d.length];
            IntStream.range(0, h).parallel().forEach(y -> {
                for (int x = 0; x < w; x++) {
                    int i = (y * w + x) * 3;
                    float l = ColorSpaces.luma(d[i], d[i + 1], d[i + 2]);
                    chroma[i] = d[i] - l;
                    chroma[i + 1] = d[i + 1] - l;
                    chroma[i + 2] = d[i + 2] - l;
                }
            });
            double sigma = Math.max(0.8, (2.0 + colorAmt * 10.0) * scale);
            float[] cb = Blur.gaussian(chroma, w, h, 3, sigma);
            final float strength = (float) colorAmt;
            IntStream.range(0, h).parallel().forEach(y -> {
                for (int x = 0; x < w; x++) {
                    int i = (y * w + x) * 3;
                    float l = ColorSpaces.luma(d[i], d[i + 1], d[i + 2]);
                    float diff = Math.max(Math.abs(chroma[i] - cb[i]),
                            Math.max(Math.abs(chroma[i + 1] - cb[i + 1]), Math.abs(chroma[i + 2] - cb[i + 2])));
                    float wgt = strength * (1f - smooth(0.06f, 0.3f, diff));
                    d[i] = l + chroma[i] + (cb[i] - chroma[i]) * wgt;
                    d[i + 1] = l + chroma[i + 1] + (cb[i + 1] - chroma[i + 1]) * wgt;
                    d[i + 2] = l + chroma[i + 2] + (cb[i + 2] - chroma[i + 2]) * wgt;
                }
            });
        }
    }

    private static void dehaze(FloatImage img, double amount) {
        final int w = img.w;
        final int h = img.h;
        final float[] d = img.d;
        float[] dark = new float[w * h];
        IntStream.range(0, h).parallel().forEach(y -> {
            for (int x = 0; x < w; x++) {
                int i = y * w + x;
                dark[i] = Math.min(d[i * 3], Math.min(d[i * 3 + 1], d[i * 3 + 2]));
            }
        });
        double sigma = Math.max(w, h) * 0.012;
        float[] db = Blur.gaussian(dark, w, h, 1, sigma);
        // atmospheric light: average colour of the haziest 0.2% of pixels
        int[] hist = new int[1024];
        for (float v : db) {
            hist[Math.min(1023, (int) (Math.max(0f, v) * 1023))]++;
        }
        int target = Math.max(1, (int) (w * (long) h / 500));
        int acc = 0;
        int bin = 1023;
        while (bin > 0 && acc < target) {
            acc += hist[bin];
            bin--;
        }
        final float thr = bin / 1023f;
        double ar = 0;
        double ag = 0;
        double ab = 0;
        long cnt = 0;
        for (int i = 0; i < w * h; i++) {
            if (db[i] >= thr) {
                ar += d[i * 3];
                ag += d[i * 3 + 1];
                ab += d[i * 3 + 2];
                cnt++;
            }
        }
        final float AR = cnt > 0 ? (float) Math.max(0.6, ar / cnt) : 0.9f;
        final float AG = cnt > 0 ? (float) Math.max(0.6, ag / cnt) : 0.9f;
        final float AB = cnt > 0 ? (float) Math.max(0.6, ab / cnt) : 0.9f;
        final float Aavg = (AR + AG + AB) / 3f;
        final float a = (float) amount;
        IntStream.range(0, h).parallel().forEach(y -> {
            for (int x = 0; x < w; x++) {
                int i = y * w + x;
                int o = i * 3;
                if (a > 0) {
                    float t = Math.max(0.2f, 1f - 0.92f * a * db[i] / Aavg);
                    d[o] = clamp((d[o] - AR) / t + AR);
                    d[o + 1] = clamp((d[o + 1] - AG) / t + AG);
                    d[o + 2] = clamp((d[o + 2] - AB) / t + AB);
                } else {
                    float m = -a * 0.45f;
                    d[o] += (AR - d[o]) * m;
                    d[o + 1] += (AG - d[o + 1]) * m;
                    d[o + 2] += (AB - d[o + 2]) * m;
                }
            }
        });
    }

    private static void localContrast(FloatImage img, double clarity, double texture) {
        final int w = img.w;
        final int h = img.h;
        final float[] d = img.d;
        final float[] y0 = lumaPlane(img);
        float[] bigBlur = clarity != 0 ? Blur.gaussian(y0, w, h, 1, Math.max(w, h) * 0.012) : null;
        float[] smallBlur = texture != 0 ? Blur.gaussian(y0, w, h, 1, Math.max(w, h) * 0.0016) : null;
        final float gc = (float) (clarity * 1.1);
        final float gt = (float) (texture * 1.0);
        IntStream.range(0, h).parallel().forEach(y -> {
            for (int x = 0; x < w; x++) {
                int i = y * w + x;
                float l = y0[i];
                float add = 0f;
                if (bigBlur != null) {
                    float mid = 4f * l * (1f - l);
                    add += gc * mid * (l - bigBlur[i]);
                }
                if (smallBlur != null) {
                    add += gt * (l - smallBlur[i]);
                }
                int o = i * 3;
                d[o] = clamp(d[o] + add);
                d[o + 1] = clamp(d[o + 1] + add);
                d[o + 2] = clamp(d[o + 2] + add);
            }
        });
    }

    private static void sharpen(FloatImage img, double amount, double radiusPx, double detail, double masking) {
        final int w = img.w;
        final int h = img.h;
        final float[] d = img.d;
        final float[] y0 = lumaPlane(img);
        double sigma = Math.max(0.4, radiusPx);
        float[] b1 = Blur.gaussian(y0, w, h, 1, sigma);
        float[] b2 = detail > 0 ? Blur.gaussian(y0, w, h, 1, sigma * 0.4) : b1;
        final float k = (float) (amount * 1.6);
        final float det = (float) detail;
        final float thr = (float) (masking * 0.06);
        IntStream.range(0, h).parallel().forEach(y -> {
            for (int x = 0; x < w; x++) {
                int i = y * w + x;
                float d1 = y0[i] - b1[i];
                float d2 = y0[i] - b2[i];
                float dd = d1 * (1f - det) + d2 * det;
                float wgt = thr <= 0 ? 1f : smooth(thr * 0.3f, thr * 1.5f + 1e-4f, Math.abs(d1));
                float add = k * wgt * dd;
                int o = i * 3;
                d[o] = clamp(d[o] + add);
                d[o + 1] = clamp(d[o + 1] + add);
                d[o + 2] = clamp(d[o + 2] + add);
            }
        });
    }

    private static void halation(FloatImage img, double amount, double radius, double threshold) {
        final int w = img.w;
        final int h = img.h;
        final float[] d = img.d;
        final float thr = (float) (0.45 + 0.5 * threshold);
        float[] hi = new float[d.length];
        IntStream.range(0, h).parallel().forEach(y -> {
            for (int x = 0; x < w; x++) {
                int o = (y * w + x) * 3;
                float l = ColorSpaces.luma(d[o], d[o + 1], d[o + 2]);
                float m = smooth(thr - 0.1f, thr + 0.1f, l);
                hi[o] = d[o] * m;
                hi[o + 1] = d[o + 1] * m;
                hi[o + 2] = d[o + 2] * m;
            }
        });
        double sigma = Math.max(w, h) * (0.004 + 0.03 * radius);
        float[] glow = Blur.gaussian(hi, w, h, 3, sigma);
        final float a = (float) amount;
        IntStream.range(0, h).parallel().forEach(y -> {
            for (int x = 0; x < w; x++) {
                int o = (y * w + x) * 3;
                float gl = ColorSpaces.luma(glow[o], glow[o + 1], glow[o + 2]);
                // red/orange film halation: light scattered back from the film base
                float gr = (glow[o] * 0.3f + gl * 1.0f) * 0.7f;
                float gg = (glow[o + 1] * 0.3f + gl * 0.30f) * 0.7f;
                float gb = (glow[o + 2] * 0.3f + gl * 0.07f) * 0.7f;
                d[o] = 1f - (1f - d[o]) * (1f - clamp(a * 1.6f * gr));
                d[o + 1] = 1f - (1f - d[o + 1]) * (1f - clamp(a * 1.6f * gg));
                d[o + 2] = 1f - (1f - d[o + 2]) * (1f - clamp(a * 1.6f * gb));
            }
        });
    }

    private static void vignette(FloatImage img, double amount, double midpoint, double feather, double roundness) {
        final int w = img.w;
        final int h = img.h;
        final float[] d = img.d;
        final double aspect = (double) w / h;
        final double ax = roundness > 0 ? 1 + (Math.max(aspect, 1) - 1) * roundness : 1;
        final double ay = roundness > 0 ? 1 + (Math.max(1 / aspect, 1) - 1) * roundness : 1;
        final double n = roundness < 0 ? 2 + (-roundness) * 4 : 2;
        final float inner = (float) (0.15 + midpoint * 0.95);
        final float width = (float) (0.1 + feather * 0.9);
        final float amt = (float) amount;
        IntStream.range(0, h).parallel().forEach(y -> {
            double py = ((y + 0.5) / h - 0.5) * 2 * ay;
            for (int x = 0; x < w; x++) {
                double px = ((x + 0.5) / w - 0.5) * 2 * ax;
                double dist = n == 2 ? Math.sqrt(px * px + py * py) : Math.pow(Math.pow(Math.abs(px), n) + Math.pow(Math.abs(py), n), 1 / n);
                float v = smooth(inner, inner + width, (float) dist);
                int o = (y * w + x) * 3;
                if (amt < 0) {
                    float g = 1f + amt * 0.95f * v;
                    d[o] *= g;
                    d[o + 1] *= g;
                    d[o + 2] *= g;
                } else {
                    float t = amt * v;
                    d[o] += (1f - d[o]) * t;
                    d[o + 1] += (1f - d[o + 1]) * t;
                    d[o + 2] += (1f - d[o + 2]) * t;
                }
            }
        });
    }

    private static void grain(FloatImage img, double amount, double size, double rough, double scale) {
        final int w = img.w;
        final int h = img.h;
        final float[] d = img.d;
        final double cell = 1.0 + size * 5.0;
        final float amp = (float) (amount * 0.22);
        final float rg = (float) rough;
        IntStream.range(0, h).parallel().forEach(y -> {
            double fy = (y + 0.5) / scale / cell;
            for (int x = 0; x < w; x++) {
                double fx = (x + 0.5) / scale / cell;
                float smoothN = valueNoise(fx, fy, 17);
                float fine = valueNoise(fx * 2.3, fy * 2.3, 91) * 0.6f + hash((int) Math.floor(fx), (int) Math.floor(fy), 5) * 0.4f;
                float n = smoothN * (1f - rg) + fine * rg;
                int o = (y * w + x) * 3;
                float l = ColorSpaces.luma(d[o], d[o + 1], d[o + 2]);
                float wgt = 1f - 0.75f * (2f * l - 1f) * (2f * l - 1f);
                float add = n * amp * wgt;
                d[o] += add;
                d[o + 1] += add;
                d[o + 2] += add;
            }
        });
    }

    private static float valueNoise(double x, double y, int seed) {
        int x0 = (int) Math.floor(x);
        int y0 = (int) Math.floor(y);
        float fx = (float) (x - x0);
        float fy = (float) (y - y0);
        fx = fx * fx * (3f - 2f * fx);
        fy = fy * fy * (3f - 2f * fy);
        float a = hash(x0, y0, seed);
        float b = hash(x0 + 1, y0, seed);
        float c = hash(x0, y0 + 1, seed);
        float e = hash(x0 + 1, y0 + 1, seed);
        float top = a + (b - a) * fx;
        float bot = c + (e - c) * fx;
        return top + (bot - top) * fy;
    }

    /** Deterministic hash noise in [-1, 1]. */
    private static float hash(int x, int y, int seed) {
        int h = x * 374761393 + y * 668265263 + seed * 1274126177;
        h = (h ^ (h >>> 13)) * 1274126177;
        h ^= h >>> 16;
        return ((h & 0xFFFFFF) / (float) 0x7FFFFF) - 1f;
    }

    // ------------------------------------------------------------------ output

    /** Converts display-encoded floats to packed ARGB with light triangular dithering. */
    public static int[] toArgb(FloatImage img) {
        final int w = img.w;
        final int h = img.h;
        final int[] out = new int[w * h];
        final float[] d = img.d;
        IntStream.range(0, h).parallel().forEach(y -> {
            for (int x = 0; x < w; x++) {
                int i = y * w + x;
                float dn = (hash(x, y, 3) + hash(x, y, 4)) * 0.25f;
                int r = q(d[i * 3] * 255f + dn);
                int g = q(d[i * 3 + 1] * 255f + dn);
                int b = q(d[i * 3 + 2] * 255f + dn);
                out[i] = 0xFF000000 | (r << 16) | (g << 8) | b;
            }
        });
        return out;
    }

    private static int q(float v) {
        int i = Math.round(v);
        return i < 0 ? 0 : Math.min(i, 255);
    }

    /** Converts display-encoded floats to 16-bit interleaved RGB. */
    public static short[] toRgb16(FloatImage img) {
        short[] out = new short[img.w * img.h * 3];
        final float[] d = img.d;
        IntStream.range(0, img.h).parallel().forEach(y -> {
            for (int x = 0; x < img.w * 3; x++) {
                int i = y * img.w * 3 + x;
                int v = Math.round(d[i] * 65535f);
                out[i] = (short) (v < 0 ? 0 : Math.min(v, 65535));
            }
        });
        return out;
    }
}
