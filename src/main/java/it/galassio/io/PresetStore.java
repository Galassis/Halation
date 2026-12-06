package it.galassio.io;

import it.galassio.engine.BuiltinLooks;
import it.galassio.engine.Params;
import it.galassio.engine.Settings;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.UnaryOperator;

/** Built-in and user presets (.hpreset JSON files in %APPDATA%/Halation/presets). Geometry is never part of a preset. */
public final class PresetStore {
    public record Preset(String name, Settings settings, boolean builtin, Path file) {
        @Override
        public String toString() {
            return (builtin ? "" : "★ ") + name;
        }
    }

    /** Groups a preset applies (everything except geometry). */
    public static final Set<String> APPLIED_GROUPS = Set.of(Params.G_BASIC, Params.G_HSL, Params.G_GRADING,
            Params.G_DETAIL, Params.G_EFFECTS, Params.G_LUT);

    private PresetStore() {
    }

    public static Path directory() {
        String appData = System.getenv("APPDATA");
        Path base = appData != null ? Path.of(appData) : Path.of(System.getProperty("user.home"), ".config");
        return base.resolve("Halation").resolve("presets");
    }

    public static List<Preset> builtins() {
        List<Preset> l = new ArrayList<>();
        l.add(b("Cinematic Teal & Orange", s -> s.withLut(BuiltinLooks.lut("teal_orange")).with("lut_intensity", 70)
                .with("contrast", 12).with("vibrance", 10)
                .with(Params.cg("shadows", "hue"), 200).with(Params.cg("shadows", "sat"), 25)
                .with(Params.cg("high", "hue"), 35).with(Params.cg("high", "sat"), 20)
                .with("vignette_amount", -20)));
        l.add(b("Portra Film", s -> s.withLut(BuiltinLooks.lut("portra")).with("lut_intensity", 85)
                .with("grain_amount", 25).with("grain_size", 30).with("halation_amount", 18).with("temp", 6)
                .with("blacks", 10)));
        l.add(b("Velvia Landscape", s -> s.withLut(BuiltinLooks.lut("velvia")).with("lut_intensity", 55)
                .with("clarity", 25).with("dehaze", 18).with("vibrance", 20).with("sharp_amount", 40)));
        l.add(b("Black & White Contrast", s -> s.with("saturation", -100).with("contrast", 30).with("clarity", 22)
                .with("blacks", -15).with("whites", 10).with("grain_amount", 18).with("vignette_amount", -15)));
        l.add(b("Moody Dark", s -> s.with("exposure", -0.3).with("contrast", 25).with("shadows", -20)
                .with("highlights", -30).with("saturation", -15).with("vignette_amount", -35)
                .with(Params.cg("shadows", "hue"), 215).with(Params.cg("shadows", "sat"), 18)));
        l.add(b("Bright & Airy", s -> s.with("exposure", 0.5).with("shadows", 40).with("contrast", -15)
                .with("vibrance", 15).with("temp", 8).with("highlights", -20).with("blacks", 20)));
        l.add(b("Cyberpunk Night", s -> s.withLut(BuiltinLooks.lut("cyberpunk")).with("lut_intensity", 80)
                .with("contrast", 15).with("halation_amount", 35).with("halation_threshold", 55)));
        l.add(b("Halation Glow", s -> s.with("halation_amount", 60).with("halation_radius", 55)
                .with("halation_threshold", 60).with("grain_amount", 20).with("contrast", 10)));
        l.add(b("Vintage 70s", s -> s.withLut(BuiltinLooks.lut("vintage70")).with("lut_intensity", 90)
                .with("grain_amount", 30).with("vignette_amount", -25).with("halation_amount", 12)));
        l.add(b("Bleach Bypass", s -> s.withLut(BuiltinLooks.lut("bleach")).with("lut_intensity", 100)
                .with("contrast", 18).with("clarity", 20).with("grain_amount", 15)));
        return l;
    }

    private static Preset b(String name, UnaryOperator<Settings> f) {
        return new Preset(name, f.apply(Settings.defaults()), true, null);
    }

    public static List<Preset> all() {
        List<Preset> l = new ArrayList<>(builtins());
        l.addAll(userPresets());
        return l;
    }

    @SuppressWarnings("unchecked")
    public static List<Preset> userPresets() {
        List<Preset> l = new ArrayList<>();
        Path dir = directory();
        if (!Files.isDirectory(dir)) {
            return l;
        }
        try (var stream = Files.list(dir)) {
            for (Path f : stream.filter(p -> p.toString().endsWith(".hpreset")).sorted().toList()) {
                try {
                    Map<String, Object> m = (Map<String, Object>) Json.parse(Files.readString(f, StandardCharsets.UTF_8));
                    l.add(new Preset((String) m.getOrDefault("name", f.getFileName().toString()), SettingsIO.fromMap(m), false, f));
                } catch (Exception ignored) {
                    // skip unreadable preset
                }
            }
        } catch (IOException ignored) {
            // no presets
        }
        return l;
    }

    public static Path save(String name, Settings s) throws IOException {
        Files.createDirectories(directory());
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("name", name);
        m.putAll(SettingsIO.toMap(s.geometryStripped()));
        Path f = directory().resolve(name.replaceAll("[^A-Za-z0-9._ -]+", "_") + ".hpreset");
        Files.writeString(f, Json.write(m), StandardCharsets.UTF_8);
        return f;
    }

    public static void delete(Preset p) throws IOException {
        if (p.file() != null) {
            Files.deleteIfExists(p.file());
        }
    }
}
