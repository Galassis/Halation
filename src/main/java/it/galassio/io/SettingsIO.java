package it.galassio.io;

import it.galassio.engine.BuiltinLooks;
import it.galassio.engine.CubeLut;
import it.galassio.engine.Param;
import it.galassio.engine.Params;
import it.galassio.engine.Settings;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Converts {@link Settings} to/from JSON-friendly maps (used by catalogs and presets). */
public final class SettingsIO {
    private static final Map<String, CubeLut> LUT_CACHE = new HashMap<>();

    private SettingsIO() {
    }

    public static Map<String, Object> toMap(Settings s) {
        Map<String, Object> m = new LinkedHashMap<>();
        Map<String, Object> vals = new LinkedHashMap<>();
        for (Param p : Params.all()) {
            double v = s.get(p.id());
            if (Math.abs(v - p.def()) > 1e-9) {
                vals.put(p.id(), v);
            }
        }
        m.put("values", vals);
        List<Object> curves = new ArrayList<>();
        boolean any = false;
        for (double[] c : s.curves) {
            if (c == null || Settings.isIdentityCurve(c)) {
                curves.add(null);
            } else {
                List<Object> l = new ArrayList<>();
                for (double d : c) {
                    l.add(d);
                }
                curves.add(l);
                any = true;
            }
        }
        if (any) {
            m.put("curves", curves);
        }
        if (s.lut != null) {
            m.put("lut", s.lut.source);
        }
        return m;
    }

    @SuppressWarnings("unchecked")
    public static Settings fromMap(Map<String, Object> m) {
        Settings s = Settings.defaults();
        double[] v = s.v.clone();
        Object vals = m.get("values");
        if (vals instanceof Map<?, ?> vm) {
            for (Map.Entry<String, Object> e : ((Map<String, Object>) vm).entrySet()) {
                if (Params.has(e.getKey()) && e.getValue() instanceof Number n) {
                    Param p = Params.get(e.getKey());
                    v[Params.index(e.getKey())] = p.clamp(n.doubleValue());
                }
            }
        }
        double[][] curves = new double[4][];
        if (m.get("curves") instanceof List<?> cl) {
            for (int i = 0; i < 4 && i < cl.size(); i++) {
                if (cl.get(i) instanceof List<?> pts) {
                    double[] a = new double[pts.size()];
                    for (int k = 0; k < a.length; k++) {
                        a[k] = ((Number) pts.get(k)).doubleValue();
                    }
                    curves[i] = a;
                }
            }
        }
        CubeLut lut = null;
        if (m.get("lut") instanceof String ls) {
            lut = resolveLut(ls);
        }
        return new Settings(v, curves, lut);
    }

    public static synchronized CubeLut resolveLut(String source) {
        if (source == null || source.isBlank()) {
            return null;
        }
        if (source.startsWith("builtin:")) {
            return BuiltinLooks.lut(source.substring(8));
        }
        CubeLut c = LUT_CACHE.get(source);
        if (c == null) {
            try {
                c = CubeLut.load(Path.of(source));
                LUT_CACHE.put(source, c);
            } catch (Exception e) {
                return null;
            }
        }
        return c;
    }
}
