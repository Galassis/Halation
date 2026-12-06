package it.galassio.engine;

import java.io.IOException;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;

/** 3D colour lookup table (Adobe/Resolve .cube) with tetrahedral interpolation. Input/output are display-referred 0..1. */
public final class CubeLut {
    public final String name;
    public final int size;
    /** r fastest, then g, then b; three floats per entry. */
    public final float[] data;
    public final double[] domainMin = {0, 0, 0};
    public final double[] domainMax = {1, 1, 1};
    /** Source file (for persistence) or builtin id prefixed with "builtin:". */
    public final String source;

    public CubeLut(String name, int size, float[] data, String source) {
        this.name = name;
        this.size = size;
        this.data = data;
        this.source = source;
    }

    public static CubeLut identity(int size) {
        float[] d = new float[size * size * size * 3];
        int i = 0;
        for (int b = 0; b < size; b++) {
            for (int g = 0; g < size; g++) {
                for (int r = 0; r < size; r++) {
                    d[i++] = r / (float) (size - 1);
                    d[i++] = g / (float) (size - 1);
                    d[i++] = b / (float) (size - 1);
                }
            }
        }
        return new CubeLut("Identity", size, d, "builtin:identity");
    }

    /** Samples a colour function into a LUT. fn receives r,g,b in/out in a float[3]. */
    public static CubeLut fromFunction(String name, String source, int size, Consumer<float[]> fn) {
        float[] d = new float[size * size * size * 3];
        float[] px = new float[3];
        int i = 0;
        for (int b = 0; b < size; b++) {
            for (int g = 0; g < size; g++) {
                for (int r = 0; r < size; r++) {
                    px[0] = r / (float) (size - 1);
                    px[1] = g / (float) (size - 1);
                    px[2] = b / (float) (size - 1);
                    fn.accept(px);
                    d[i++] = clamp01(px[0]);
                    d[i++] = clamp01(px[1]);
                    d[i++] = clamp01(px[2]);
                }
            }
        }
        return new CubeLut(name, size, d, source);
    }

    private static float clamp01(float v) {
        return v < 0 ? 0 : Math.min(v, 1);
    }

    public static CubeLut load(Path path) throws IOException {
        List<String> lines = Files.readAllLines(path, StandardCharsets.UTF_8);
        String title = path.getFileName().toString().replaceFirst("\\.[^.]+$", "");
        int size = 0;
        double[] dmin = {0, 0, 0};
        double[] dmax = {1, 1, 1};
        float[] data = null;
        int idx = 0;
        for (String raw : lines) {
            String line = raw.trim();
            if (line.isEmpty() || line.startsWith("#")) {
                continue;
            }
            String[] t = line.split("\\s+");
            String key = t[0].toUpperCase(Locale.ROOT);
            switch (key) {
                case "TITLE" -> {
                    int q1 = line.indexOf('"');
                    int q2 = line.lastIndexOf('"');
                    if (q1 >= 0 && q2 > q1) {
                        title = line.substring(q1 + 1, q2);
                    }
                }
                case "LUT_3D_SIZE" -> {
                    size = Integer.parseInt(t[1]);
                    if (size < 2 || size > 256) {
                        throw new IOException("Unsupported LUT size " + size);
                    }
                    data = new float[size * size * size * 3];
                }
                case "LUT_1D_SIZE" -> throw new IOException("1D LUTs are not supported (use a 3D .cube)");
                case "DOMAIN_MIN" -> {
                    for (int i = 0; i < 3; i++) {
                        dmin[i] = Double.parseDouble(t[i + 1]);
                    }
                }
                case "DOMAIN_MAX" -> {
                    for (int i = 0; i < 3; i++) {
                        dmax[i] = Double.parseDouble(t[i + 1]);
                    }
                }
                default -> {
                    if (Character.isDigit(line.charAt(0)) || line.charAt(0) == '-' || line.charAt(0) == '.') {
                        if (data == null || t.length < 3) {
                            throw new IOException("Malformed .cube file");
                        }
                        if (idx + 3 > data.length) {
                            throw new IOException("Too many entries in .cube file");
                        }
                        for (int i = 0; i < 3; i++) {
                            data[idx++] = Float.parseFloat(t[i]);
                        }
                    }
                }
            }
        }
        if (data == null || idx != data.length) {
            throw new IOException("Incomplete .cube file (" + idx / 3 + " entries read)");
        }
        CubeLut lut = new CubeLut(title, size, data, path.toAbsolutePath().toString());
        System.arraycopy(dmin, 0, lut.domainMin, 0, 3);
        System.arraycopy(dmax, 0, lut.domainMax, 0, 3);
        return lut;
    }

    public void write(Path path) throws IOException {
        try (Writer w = Files.newBufferedWriter(path, StandardCharsets.UTF_8)) {
            w.write("TITLE \"" + name.replace('"', '\'') + "\"\n");
            w.write("# Created by Halation\n");
            w.write("LUT_3D_SIZE " + size + "\n");
            w.write("DOMAIN_MIN 0.0 0.0 0.0\nDOMAIN_MAX 1.0 1.0 1.0\n");
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < data.length; i += 3) {
                sb.setLength(0);
                sb.append(String.format(Locale.ROOT, "%.6f %.6f %.6f%n", data[i], data[i + 1], data[i + 2]));
                w.write(sb.toString());
            }
        }
    }

    /** Tetrahedral interpolation. in/out are display-referred 0..1, written into out[o..o+2]. */
    public void apply(float r, float g, float b, float[] out, int o) {
        int n = size;
        float sc = n - 1;
        float fr = clamp01((float) ((r - domainMin[0]) / (domainMax[0] - domainMin[0]))) * sc;
        float fg = clamp01((float) ((g - domainMin[1]) / (domainMax[1] - domainMin[1]))) * sc;
        float fb = clamp01((float) ((b - domainMin[2]) / (domainMax[2] - domainMin[2]))) * sc;
        int r0 = Math.min((int) fr, n - 2);
        int g0 = Math.min((int) fg, n - 2);
        int b0 = Math.min((int) fb, n - 2);
        float dr = fr - r0;
        float dg = fg - g0;
        float db = fb - b0;
        int sR = 3;
        int sG = 3 * n;
        int sB = 3 * n * n;
        int base = r0 * sR + g0 * sG + b0 * sB;
        for (int c = 0; c < 3; c++) {
            float c000 = data[base + c];
            float c111 = data[base + sR + sG + sB + c];
            float v;
            if (dr >= dg) {
                if (dg >= db) {
                    float c100 = data[base + sR + c];
                    float c110 = data[base + sR + sG + c];
                    v = c000 + dr * (c100 - c000) + dg * (c110 - c100) + db * (c111 - c110);
                } else if (dr >= db) {
                    float c100 = data[base + sR + c];
                    float c101 = data[base + sR + sB + c];
                    v = c000 + dr * (c100 - c000) + dg * (c111 - c101) + db * (c101 - c100);
                } else {
                    float c001 = data[base + sB + c];
                    float c101 = data[base + sR + sB + c];
                    v = c000 + dr * (c101 - c001) + dg * (c111 - c101) + db * (c001 - c000);
                }
            } else {
                if (db >= dg) {
                    float c001 = data[base + sB + c];
                    float c011 = data[base + sG + sB + c];
                    v = c000 + dr * (c111 - c011) + dg * (c011 - c001) + db * (c001 - c000);
                } else if (db >= dr) {
                    float c010 = data[base + sG + c];
                    float c011 = data[base + sG + sB + c];
                    v = c000 + dr * (c111 - c011) + dg * (c010 - c000) + db * (c011 - c010);
                } else {
                    float c010 = data[base + sG + c];
                    float c110 = data[base + sR + sG + c];
                    v = c000 + dr * (c110 - c010) + dg * (c010 - c000) + db * (c111 - c110);
                }
            }
            out[o + c] = v;
        }
    }
}
