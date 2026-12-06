package it.galassio;

import it.galassio.engine.*;
import java.util.Random;

/** Headless engine tests (no framework): run via scripts\test.bat. Exits non-zero on failure. */
public final class EngineTests {
    private static int failures;

    public static void main(String[] args) throws Exception {
        FloatImage lin = gradient(64, 48);
        Settings d = Settings.defaults();

        // identity: default settings reproduce the sRGB-encoded input
        FloatImage out = Pipeline.render(lin, d, 1.0, null);
        double maxDiff = 0;
        for (int i = 0; i < out.d.length; i++) {
            maxDiff = Math.max(maxDiff, Math.abs(out.d[i] - ColorSpaces.encode(lin.d[i])));
        }
        check("identity render", maxDiff < 1.0 / 255, "maxDiff=" + maxDiff);

        // exposure +1 EV doubles linear light (mid-grey: 0.18 -> 0.36)
        FloatImage grey = solid(8, 8, 0.18f, 0.18f, 0.18f);
        FloatImage e1 = Pipeline.render(grey, d.with("exposure", 1), 1.0, null);
        float expected = ColorSpaces.encode(0.36f);
        check("exposure +1EV", Math.abs(e1.d[0] - expected) < 0.003, e1.d[0] + " vs " + expected);

        // neutral grey stays neutral under WB defaults, and eyedropper neutralises a cast
        double[] wb = Pipeline.whiteBalanceFromNeutral(0.24, 0.20, 0.16);
        FloatImage cast = solid(8, 8, 0.24f, 0.20f, 0.16f);
        FloatImage fixed = Pipeline.render(cast, d.with("temp", wb[0]).with("tint", wb[1]), 1.0, null);
        check("eyedropper WB neutral", Math.abs(fixed.d[0] - fixed.d[1]) < 0.01 && Math.abs(fixed.d[1] - fixed.d[2]) < 0.01,
                fixed.d[0] + "," + fixed.d[1] + "," + fixed.d[2]);

        // identity curve LUT
        float[] id = ToneCurves.build(null);
        check("identity curve", Math.abs(id[2048] - 0.5f) < 1e-6, "" + id[2048]);
        float[] c = ToneCurves.build(new double[] {0, 0, 0.5, 0.7, 1, 1});
        check("curve passes through control point", Math.abs(c[2048] - 0.7f) < 0.002, "" + c[2048]);

        // identity LUT does not change colours (tetrahedral interpolation)
        CubeLut lutId = CubeLut.identity(17);
        Random rnd = new Random(1);
        double worst = 0;
        float[] o = new float[3];
        for (int i = 0; i < 2000; i++) {
            float r = rnd.nextFloat(), g = rnd.nextFloat(), b = rnd.nextFloat();
            lutId.apply(r, g, b, o, 0);
            worst = Math.max(worst, Math.max(Math.abs(o[0] - r), Math.max(Math.abs(o[1] - g), Math.abs(o[2] - b))));
        }
        check("identity LUT", worst < 1e-5, "worst=" + worst);

        // .cube round trip
        java.nio.file.Path tmp = java.nio.file.Files.createTempFile("halation", ".cube");
        BuiltinLooks.lut("teal_orange").write(tmp);
        CubeLut back = CubeLut.load(tmp);
        check("cube roundtrip", back.size == 33 && Math.abs(back.data[100] - BuiltinLooks.lut("teal_orange").data[100]) < 1e-5, "size " + back.size);
        java.nio.file.Files.deleteIfExists(tmp);

        // HSL: shifting red saturation to -100 desaturates a pure red but leaves blue
        FloatImage red = solid(4, 4, 0.8f, 0.05f, 0.05f);
        FloatImage blue = solid(4, 4, 0.05f, 0.05f, 0.8f);
        Settings hs = d.with(Params.hsl("sat", 0), -100);
        FloatImage rr = Pipeline.render(red, hs, 1.0, null);
        FloatImage bb = Pipeline.render(blue, hs, 1.0, null);
        FloatImage rBase = Pipeline.render(red, d, 1.0, null);
        FloatImage bBase = Pipeline.render(blue, d, 1.0, null);
        check("HSL red desaturates", Math.abs(rr.d[0] - rr.d[1]) < Math.abs(rBase.d[0] - rBase.d[1]) * 0.3, "");
        check("HSL leaves blue", Math.abs(bb.d[2] - bBase.d[2]) < 0.01, "");

        // contrast increases spread, highlights -100 darkens bright tones
        FloatImage hi = solid(4, 4, 0.7f, 0.7f, 0.7f);
        FloatImage hiBase = Pipeline.render(hi, d, 1.0, null);
        FloatImage hiRec = Pipeline.render(hi, d.with("highlights", -100), 1.0, null);
        check("highlights recover", hiRec.d[0] < hiBase.d[0] - 0.03, hiRec.d[0] + " vs " + hiBase.d[0]);
        FloatImage sh = solid(4, 4, 0.03f, 0.03f, 0.03f);
        FloatImage shBase = Pipeline.render(sh, d, 1.0, null);
        FloatImage shLift = Pipeline.render(sh, d.with("shadows", 100), 1.0, null);
        check("shadows lift", shLift.d[0] > shBase.d[0] + 0.03, shLift.d[0] + " vs " + shBase.d[0]);

        // determinism of grain & preview==export equivalence of pointwise stages
        Settings g = d.with("grain_amount", 60).with("vignette_amount", -50).with("clarity", 40).with("sharp_amount", 50);
        FloatImage a1 = Pipeline.render(lin, g, 1.0, null);
        FloatImage a2 = Pipeline.render(lin, g, 1.0, null);
        check("deterministic render", java.util.Arrays.equals(a1.d, a2.d), "");

        // crop + rotate sizes
        Settings crop = d.with("crop_w", 0.5).with("crop_h", 0.5).with("rot90", 1);
        int[] sz = Pipeline.outputSize(64, 48, crop);
        FloatImage cr = Pipeline.render(lin, crop, 1.0, null);
        check("crop size", cr.w == sz[0] && cr.h == sz[1] && sz[0] == 24 && sz[1] == 32, cr.w + "x" + cr.h);

        // proxy vs full agreement on a smooth image (mean abs error small)
        FloatImage big = gradient(256, 192);
        FloatImage small = gradient(64, 48);
        Settings full = d.with("exposure", 0.4).with("contrast", 30).with("vibrance", 40).with("clarity", 30);
        FloatImage fo = Pipeline.render(big, full, 1.0, null);
        FloatImage po = Pipeline.render(small, full, 0.25, null);
        double err = 0;
        for (int y = 0; y < 48; y++) {
            for (int x = 0; x < 64; x++) {
                int bi = ((y * 4 + 2) * 256 + (x * 4 + 2)) * 3;
                err += Math.abs(fo.d[bi] - po.d[(y * 64 + x) * 3]);
            }
        }
        err /= 64 * 48;
        check("proxy matches full", err < 0.02, "mae=" + err);

        // analysis sanity
        Analysis.Result an = Analysis.analyze(Pipeline.render(grey, d, 1.0, null));
        check("histogram peak", an.luma[Math.round(ColorSpaces.encode(0.18f) * 255)] == an.pixels, "");

        // baked LUT of default settings is identity; baked LUT reproduces pipeline for a graded recipe
        CubeLut baked = LutExporter.bake(d, 17, "t");
        double bw = 0;
        for (int i = 0; i < baked.data.length; i++) {
            int comp = i % 3, idx = i / 3;
            int lr = idx % 17, lg = (idx / 17) % 17, lb = idx / 289;
            float exp = new float[] {lr, lg, lb}[comp] / 16f;
            bw = Math.max(bw, Math.abs(baked.data[i] - exp));
        }
        check("baked identity LUT", bw < 0.004, "worst=" + bw);
        Settings graded = d.with("contrast", 40).with("saturation", 30).with("temp", 20);
        CubeLut bl = LutExporter.bake(graded, 33, "g");
        FloatImage probe = solid(1, 1, ColorSpaces.decode(0.3f), ColorSpaces.decode(0.5f), ColorSpaces.decode(0.7f));
        FloatImage direct = Pipeline.render(probe, graded, 1.0, null);
        float[] viaLut = new float[3];
        bl.apply(0.3f, 0.5f, 0.7f, viaLut, 0);
        check("baked LUT matches pipeline", Math.abs(viaLut[0] - direct.d[0]) < 0.01 && Math.abs(viaLut[2] - direct.d[2]) < 0.01,
                viaLut[0] + " vs " + direct.d[0]);

        // wheels: gain toward red raises red only; lift master raises blacks
        FloatImage mid = solid(4, 4, ColorSpaces.decode(0.5f), ColorSpaces.decode(0.5f), ColorSpaces.decode(0.5f));
        FloatImage gr = Pipeline.render(mid, d.with("wh_gain_hue", 0).with("wh_gain_sat", 100), 1.0, null);
        check("gain wheel tints red", gr.d[0] > 0.52 && gr.d[1] < 0.5, gr.d[0] + "," + gr.d[1]);
        FloatImage black = solid(4, 4, 0f, 0f, 0f);
        FloatImage lf = Pipeline.render(black, d.with("wh_lift_lum", 50), 1.0, null);
        check("lift raises blacks", lf.d[0] > 0.05, "" + lf.d[0]);

        // auto tone brightens a dark image
        FloatImage dark = solid(32, 32, 0.01f, 0.01f, 0.01f);
        for (int i = 0; i < 32 * 32; i++) { float v = 0.002f + 0.03f * (i % 32) / 31f; dark.d[i*3]=v; dark.d[i*3+1]=v; dark.d[i*3+2]=v; }
        Settings at = AutoTone.compute(dark, d);
        check("auto tone raises exposure", at.get("exposure") > 0.5, "ev=" + at.get("exposure"));

        System.out.println(failures == 0 ? "ALL TESTS PASSED" : failures + " TEST(S) FAILED");
        System.exit(failures == 0 ? 0 : 1);
    }

    private static void check(String name, boolean ok, String info) {
        System.out.println((ok ? "PASS " : "FAIL ") + name + (ok ? "" : "  -> " + info));
        if (!ok) failures++;
    }

    private static FloatImage solid(int w, int h, float r, float g, float b) {
        FloatImage f = new FloatImage(w, h);
        for (int i = 0; i < w * h; i++) { f.d[i * 3] = r; f.d[i * 3 + 1] = g; f.d[i * 3 + 2] = b; }
        return f;
    }

    private static FloatImage gradient(int w, int h) {
        FloatImage f = new FloatImage(w, h);
        for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) {
            int i = (y * w + x) * 3;
            f.d[i] = ColorSpaces.decode(x / (float) (w - 1));
            f.d[i + 1] = ColorSpaces.decode(y / (float) (h - 1));
            f.d[i + 2] = ColorSpaces.decode(0.5f);
        }
        return f;
    }
}
