package it.galassio.engine;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/** Built-in looks, generated procedurally as real 33^3 3D LUTs (not slider hacks). */
public final class BuiltinLooks {
    public record Look(String id, String name, Consumer<float[]> fn) {
    }

    private static final List<Look> LOOKS = new ArrayList<>();
    private static final Map<String, CubeLut> CACHE = new LinkedHashMap<>();

    static {
        LOOKS.add(new Look("teal_orange", "Teal & Orange", px -> {
            contrast(px, 0.18f);
            splitTone(px, 0.0f, 0.38f, 0.45f, 0.95f, 0.55f, 0.20f, 0.22f);
            saturate(px, 1.12f);
        }));
        LOOKS.add(new Look("portra", "Portra Film", px -> {
            lift(px, 0.035f);
            contrast(px, -0.06f);
            splitTone(px, 0.95f, 0.98f, 0.82f, 1.0f, 0.88f, 0.72f, 0.12f);
            saturate(px, 0.93f);
        }));
        LOOKS.add(new Look("velvia", "Velvia Landscape", px -> {
            contrast(px, 0.22f);
            saturate(px, 1.38f);
        }));
        LOOKS.add(new Look("cyberpunk", "Cyberpunk Neon", px -> {
            contrast(px, 0.25f);
            splitTone(px, 0.55f, 0.15f, 0.85f, 0.15f, 0.85f, 0.95f, 0.38f);
            saturate(px, 1.25f);
        }));
        LOOKS.add(new Look("bleach", "Bleach Bypass", px -> {
            float l = ColorSpaces.luma(px[0], px[1], px[2]);
            float[] o = {overlay(px[0], l), overlay(px[1], l), overlay(px[2], l)};
            for (int i = 0; i < 3; i++) {
                px[i] = px[i] * 0.4f + o[i] * 0.6f;
            }
            saturate(px, 0.55f);
        }));
        LOOKS.add(new Look("noir", "B&W Noir", px -> {
            float l = 0.30f * px[0] + 0.59f * px[1] + 0.11f * px[2];
            px[0] = px[1] = px[2] = l;
            contrast(px, 0.45f);
        }));
        LOOKS.add(new Look("vintage70", "Vintage 70s", px -> {
            lift(px, 0.05f);
            contrast(px, -0.05f);
            splitTone(px, 0.30f, 0.55f, 0.35f, 1.0f, 0.78f, 0.45f, 0.18f);
            saturate(px, 0.85f);
        }));
    }

    private BuiltinLooks() {
    }

    public static List<Look> all() {
        return LOOKS;
    }

    public static synchronized CubeLut lut(String id) {
        for (Look l : LOOKS) {
            if (l.id().equals(id)) {
                return CACHE.computeIfAbsent(id, k -> CubeLut.fromFunction(l.name(), "builtin:" + id, 33, l.fn()));
            }
        }
        return null;
    }

    private static void contrast(float[] px, float c) {
        for (int i = 0; i < 3; i++) {
            float x = Math.max(0, Math.min(1, px[i]));
            float s = x * x * (3 - 2 * x);
            px[i] = x + (s - x) * c * 1.6f;
        }
    }

    private static void lift(float[] px, float a) {
        for (int i = 0; i < 3; i++) {
            px[i] = a + px[i] * (1 - a);
        }
    }

    private static void saturate(float[] px, float s) {
        float l = ColorSpaces.luma(px[0], px[1], px[2]);
        for (int i = 0; i < 3; i++) {
            px[i] = l + (px[i] - l) * s;
        }
    }

    private static float overlay(float a, float b) {
        return a < 0.5f ? 2 * a * b : 1 - 2 * (1 - a) * (1 - b);
    }

    /** Tints shadows (sr,sg,sb) and highlights (hr,hg,hb) by strength. */
    private static void splitTone(float[] px, float sr, float sg, float sb, float hr, float hg, float hb, float strength) {
        float l = ColorSpaces.luma(px[0], px[1], px[2]);
        float hw = l * l;
        float sw = (1 - l) * (1 - l);
        float[] sh = {sr, sg, sb};
        float[] hi = {hr, hg, hb};
        for (int i = 0; i < 3; i++) {
            px[i] += strength * (sw * (sh[i] - 0.5f) + hw * (hi[i] - 0.5f)) * 0.8f;
        }
    }
}
