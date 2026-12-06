package it.galassio.io;

import it.galassio.engine.Settings;
import it.galassio.model.CatalogModel;
import it.galassio.model.PhotoModel;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Properties;

/** Reads/writes .hproj catalogs (versioned JSON) and migrates the legacy Properties format. */
public final class CatalogIO {
    public static final String EXTENSION = "hproj";
    public static final int VERSION = 2;

    private CatalogIO() {
    }

    public static void save(CatalogModel catalog, Path path) throws Exception {
        if (path.getParent() != null) {
            Files.createDirectories(path.getParent());
        }
        Map<String, Object> root = new LinkedHashMap<>();
        root.put("version", VERSION);
        root.put("name", catalog.nameProperty().get());
        List<Object> photos = new ArrayList<>();
        for (PhotoModel p : catalog.photos()) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("name", p.nameProperty().get());
            m.put("path", p.path().toAbsolutePath().toString());
            m.put("rating", p.ratingProperty().get());
            m.put("flag", p.flagProperty().get());
            m.put("label", p.labelProperty().get());
            m.put("edit", SettingsIO.toMap(p.edit().snapshot()));
            List<Object> snaps = new ArrayList<>();
            for (PhotoModel.Snapshot s : p.snapshots()) {
                Map<String, Object> sm = new LinkedHashMap<>(SettingsIO.toMap(s.settings()));
                sm.put("name", s.name());
                snaps.add(sm);
            }
            if (!snaps.isEmpty()) {
                m.put("snapshots", snaps);
            }
            photos.add(m);
        }
        root.put("photos", photos);
        Path tmp = path.resolveSibling(path.getFileName() + ".tmp");
        Files.writeString(tmp, Json.write(root), StandardCharsets.UTF_8);
        Files.move(tmp, path, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
        catalog.projectPathProperty().set(path);
    }

    @SuppressWarnings("unchecked")
    public static void load(CatalogModel catalog, Path path) throws Exception {
        String text = Files.readString(path, StandardCharsets.UTF_8);
        if (!text.stripLeading().startsWith("{")) {
            loadLegacy(catalog, path, text);
            return;
        }
        Map<String, Object> root = (Map<String, Object>) Json.parse(text);
        catalog.clear();
        catalog.nameProperty().set((String) root.getOrDefault("name", stripExt(path.getFileName().toString())));
        catalog.projectPathProperty().set(path);
        List<Object> photos = (List<Object>) root.getOrDefault("photos", List.of());
        for (Object o : photos) {
            Map<String, Object> m = (Map<String, Object>) o;
            Path img = Path.of((String) m.get("path"));
            PhotoModel p = new PhotoModel(img);
            p.nameProperty().set((String) m.getOrDefault("name", img.getFileName().toString()));
            p.ratingProperty().set(((Number) m.getOrDefault("rating", 0)).intValue());
            p.flagProperty().set(((Number) m.getOrDefault("flag", 0)).intValue());
            p.labelProperty().set((String) m.getOrDefault("label", ""));
            if (m.get("edit") instanceof Map<?, ?> em) {
                p.edit().apply(SettingsIO.fromMap((Map<String, Object>) em));
            }
            if (m.get("snapshots") instanceof List<?> sl) {
                for (Object so : sl) {
                    Map<String, Object> sm = (Map<String, Object>) so;
                    p.snapshots().add(new PhotoModel.Snapshot((String) sm.get("name"), SettingsIO.fromMap(sm)));
                }
            }
            catalog.photos().add(p);
            p.load();
        }
        if (!catalog.photos().isEmpty()) {
            catalog.activeProperty().set(catalog.photos().get(0));
        }
    }

    /** Old format: layer.N.adjustment.* integers 0..100 (50 = neutral), mapped onto the closest real parameters. */
    private static void loadLegacy(CatalogModel catalog, Path path, String text) throws Exception {
        Properties pr = new Properties();
        pr.load(new java.io.StringReader(text));
        catalog.clear();
        catalog.nameProperty().set(pr.getProperty("project.name", stripExt(path.getFileName().toString())));
        catalog.projectPathProperty().set(path);
        int count = Integer.parseInt(pr.getProperty("layer.count", "0"));
        for (int i = 0; i < count; i++) {
            String pre = "layer." + i + ".";
            String sp = pr.getProperty(pre + "path", "");
            if (sp.isBlank() || !Files.isRegularFile(Path.of(sp))) {
                continue;
            }
            PhotoModel p = new PhotoModel(Path.of(sp));
            p.nameProperty().set(pr.getProperty(pre + "name", p.nameProperty().get()));
            Settings s = Settings.defaults()
                    .with("exposure", sg(pr, pre, "brightness"))
                    .with("contrast", sg(pr, pre, "contrast") * 100)
                    .with("saturation", sg(pr, pre, "saturation") * 100)
                    .with("vibrance", sg(pr, pre, "vibrance") * 100)
                    .with("shadows", sg(pr, pre, "shadows") * 100)
                    .with("clarity", sg(pr, pre, "clarity") * 100)
                    .with("texture", sg(pr, pre, "texture") * 100)
                    .with("grain_amount", Math.max(0, parse(pr.getProperty(pre + "adjustment.grain"), 0)))
                    .with("vignette_amount", -Math.max(0, parse(pr.getProperty(pre + "adjustment.vignette"), 0)));
            p.edit().apply(s);
            catalog.photos().add(p);
            p.load();
        }
        if (!catalog.photos().isEmpty()) {
            catalog.activeProperty().set(catalog.photos().get(0));
        }
    }

    private static double sg(Properties pr, String pre, String id) {
        return (parse(pr.getProperty(pre + "adjustment." + id), 50) - 50) / 50.0;
    }

    private static int parse(String v, int def) {
        try {
            return v == null ? def : Integer.parseInt(v.trim());
        } catch (NumberFormatException e) {
            return def;
        }
    }

    private static String stripExt(String n) {
        return n.replaceFirst("\\.[^.]+$", "");
    }
}
