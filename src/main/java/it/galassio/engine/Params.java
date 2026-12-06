package it.galassio.engine;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Registry of every editing parameter understood by the {@link Pipeline}. */
public final class Params {
    public static final String G_BASIC = "basic";
    public static final String G_HSL = "hsl";
    public static final String G_GRADING = "grading";
    public static final String G_WHEELS = "wheels";
    public static final String[] WHEELS = {"lift", "gamma", "gain", "offset"};
    public static final String G_DETAIL = "detail";
    public static final String G_EFFECTS = "effects";
    public static final String G_GEOMETRY = "geometry";
    public static final String G_LUT = "lut";

    public static final String[] BANDS = {"red", "orange", "yellow", "green", "aqua", "blue", "purple", "magenta"};
    public static final String[] BAND_LABELS = {"Red", "Orange", "Yellow", "Green", "Aqua", "Blue", "Purple", "Magenta"};
    public static final String[] RANGES = {"shadows", "mid", "high", "global"};

    private static final List<Param> ALL;
    private static final Map<String, Integer> INDEX = new HashMap<>();

    static {
        List<Param> l = new ArrayList<>();
        // Basic / presence
        l.add(p("temp", "Temp", G_BASIC, -100, 100, 0, 1, 0));
        l.add(p("tint", "Tint", G_BASIC, -100, 100, 0, 1, 0));
        l.add(p("exposure", "Exposure", G_BASIC, -5, 5, 0, 0.01, 2));
        l.add(p("contrast", "Contrast", G_BASIC, -100, 100, 0, 1, 0));
        l.add(p("highlights", "Highlights", G_BASIC, -100, 100, 0, 1, 0));
        l.add(p("shadows", "Shadows", G_BASIC, -100, 100, 0, 1, 0));
        l.add(p("whites", "Whites", G_BASIC, -100, 100, 0, 1, 0));
        l.add(p("blacks", "Blacks", G_BASIC, -100, 100, 0, 1, 0));
        l.add(p("texture", "Texture", G_BASIC, -100, 100, 0, 1, 0));
        l.add(p("clarity", "Clarity", G_BASIC, -100, 100, 0, 1, 0));
        l.add(p("dehaze", "Dehaze", G_BASIC, -100, 100, 0, 1, 0));
        l.add(p("vibrance", "Vibrance", G_BASIC, -100, 100, 0, 1, 0));
        l.add(p("saturation", "Saturation", G_BASIC, -100, 100, 0, 1, 0));
        // HSL
        for (String kind : new String[] {"hue", "sat", "lum"}) {
            for (int b = 0; b < BANDS.length; b++) {
                String kl = kind.equals("hue") ? "Hue" : kind.equals("sat") ? "Saturation" : "Luminance";
                l.add(p(hsl(kind, b), BAND_LABELS[b] + " " + kl, G_HSL, -100, 100, 0, 1, 0));
            }
        }
        // Colour grading
        for (String r : RANGES) {
            l.add(p(cg(r, "hue"), "Hue", G_GRADING, 0, 360, 0, 1, 0));
            l.add(p(cg(r, "sat"), "Saturation", G_GRADING, 0, 100, 0, 1, 0));
            l.add(p(cg(r, "lum"), "Luminance", G_GRADING, -100, 100, 0, 1, 0));
        }
        // DaVinci-style primary wheels: lift / gamma / gain / offset
        for (String w : WHEELS) {
            l.add(p("wh_" + w + "_hue", "Hue", G_WHEELS, 0, 360, 0, 1, 0));
            l.add(p("wh_" + w + "_sat", "Saturation", G_WHEELS, 0, 100, 0, 1, 0));
            l.add(p("wh_" + w + "_lum", "Master", G_WHEELS, -100, 100, 0, 1, 0));
        }
        l.add(p("cg_blending", "Blending", G_GRADING, 0, 100, 50, 1, 0));
        l.add(p("cg_balance", "Balance", G_GRADING, -100, 100, 0, 1, 0));
        // Detail
        l.add(p("sharp_amount", "Amount", G_DETAIL, 0, 150, 0, 1, 0));
        l.add(p("sharp_radius", "Radius", G_DETAIL, 0.5, 3, 1.0, 0.1, 1));
        l.add(p("sharp_detail", "Detail", G_DETAIL, 0, 100, 25, 1, 0));
        l.add(p("sharp_masking", "Masking", G_DETAIL, 0, 100, 0, 1, 0));
        l.add(p("nr_luma", "Luminance NR", G_DETAIL, 0, 100, 0, 1, 0));
        l.add(p("nr_color", "Color NR", G_DETAIL, 0, 100, 0, 1, 0));
        // Effects
        l.add(p("halation_amount", "Halation", G_EFFECTS, 0, 100, 0, 1, 0));
        l.add(p("halation_radius", "Halation Radius", G_EFFECTS, 0, 100, 40, 1, 0));
        l.add(p("halation_threshold", "Halation Threshold", G_EFFECTS, 0, 100, 70, 1, 0));
        l.add(p("grain_amount", "Grain", G_EFFECTS, 0, 100, 0, 1, 0));
        l.add(p("grain_size", "Grain Size", G_EFFECTS, 0, 100, 25, 1, 0));
        l.add(p("grain_rough", "Grain Roughness", G_EFFECTS, 0, 100, 50, 1, 0));
        l.add(p("vignette_amount", "Vignette", G_EFFECTS, -100, 100, 0, 1, 0));
        l.add(p("vignette_midpoint", "Midpoint", G_EFFECTS, 0, 100, 50, 1, 0));
        l.add(p("vignette_roundness", "Roundness", G_EFFECTS, -100, 100, 0, 1, 0));
        l.add(p("vignette_feather", "Feather", G_EFFECTS, 0, 100, 50, 1, 0));
        // Geometry (normalised crop rect, applied after rotation/flip)
        l.add(p("crop_x", "Crop X", G_GEOMETRY, 0, 1, 0, 0.001, 3));
        l.add(p("crop_y", "Crop Y", G_GEOMETRY, 0, 1, 0, 0.001, 3));
        l.add(p("crop_w", "Crop Width", G_GEOMETRY, 0.02, 1, 1, 0.001, 3));
        l.add(p("crop_h", "Crop Height", G_GEOMETRY, 0.02, 1, 1, 0.001, 3));
        l.add(p("straighten", "Straighten", G_GEOMETRY, -45, 45, 0, 0.1, 1));
        l.add(p("rot90", "Rotate 90", G_GEOMETRY, 0, 3, 0, 1, 0));
        l.add(p("flip_h", "Flip H", G_GEOMETRY, 0, 1, 0, 1, 0));
        l.add(p("flip_v", "Flip V", G_GEOMETRY, 0, 1, 0, 1, 0));
        // LUT
        l.add(p("lut_intensity", "LUT Intensity", G_LUT, 0, 100, 100, 1, 0));

        ALL = Collections.unmodifiableList(l);
        for (int i = 0; i < ALL.size(); i++) {
            INDEX.put(ALL.get(i).id(), i);
        }
    }

    private Params() {
    }

    private static Param p(String id, String label, String group, double min, double max, double def, double step, int dec) {
        return new Param(id, label, group, min, max, def, step, dec);
    }

    public static String hsl(String kind, int band) {
        return "hsl_" + kind + "_" + BANDS[band];
    }

    public static String cg(String range, String what) {
        return "cg_" + range + "_" + what;
    }

    public static List<Param> all() {
        return ALL;
    }

    public static List<Param> group(String group) {
        return ALL.stream().filter(p -> p.group().equals(group)).toList();
    }

    public static int count() {
        return ALL.size();
    }

    public static int index(String id) {
        Integer i = INDEX.get(id);
        if (i == null) {
            throw new IllegalArgumentException("Unknown parameter: " + id);
        }
        return i;
    }

    public static boolean has(String id) {
        return INDEX.containsKey(id);
    }

    public static Param get(String id) {
        return ALL.get(index(id));
    }
}
