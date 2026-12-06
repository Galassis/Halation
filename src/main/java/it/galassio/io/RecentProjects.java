package it.galassio.io;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Remembers recently opened/saved projects (%APPDATA%/Halation/recent.json) and summarises them for the Home screen. */
public final class RecentProjects {
    public record Summary(Path path, String name, int photos, Path cover, long modified) {
    }

    private static final int MAX = 40;

    private RecentProjects() {
    }

    private static Path file() {
        String appData = System.getenv("APPDATA");
        Path base = appData != null ? Path.of(appData) : Path.of(System.getProperty("user.home"), ".config");
        return base.resolve("Halation").resolve("recent.json");
    }

    @SuppressWarnings("unchecked")
    private static List<String> stored() {
        List<String> out = new ArrayList<>();
        try {
            if (Files.isRegularFile(file())) {
                Object o = Json.parse(Files.readString(file(), StandardCharsets.UTF_8));
                if (o instanceof List<?> l) {
                    for (Object e : l) {
                        out.add(String.valueOf(e));
                    }
                }
            }
        } catch (Exception ignored) {
            // corrupt list: start over
        }
        return out;
    }

    public static void add(Path project) {
        try {
            Set<String> set = new LinkedHashSet<>();
            set.add(project.toAbsolutePath().toString());
            set.addAll(stored());
            List<Object> l = new ArrayList<>(set);
            if (l.size() > MAX) {
                l = l.subList(0, MAX);
            }
            Files.createDirectories(file().getParent());
            Files.writeString(file(), Json.write(l), StandardCharsets.UTF_8);
        } catch (Exception ignored) {
            // best effort
        }
    }

    public static void remove(Path project) {
        try {
            List<Object> l = new ArrayList<>(stored());
            l.remove(project.toAbsolutePath().toString());
            Files.createDirectories(file().getParent());
            Files.writeString(file(), Json.write(l), StandardCharsets.UTF_8);
        } catch (Exception ignored) {
            // best effort
        }
    }

    /** Existing projects, newest first (remembered ones plus those in Documents/Halation Projects). */
    public static List<Path> list() {
        Set<Path> set = new LinkedHashSet<>();
        for (String s : stored()) {
            Path p = Path.of(s);
            if (Files.isRegularFile(p)) {
                set.add(p);
            }
        }
        Path dir = Path.of(System.getProperty("user.home"), "Documents", "Halation Projects");
        if (Files.isDirectory(dir)) {
            try (var st = Files.list(dir)) {
                st.filter(p -> p.getFileName().toString().toLowerCase().endsWith(".hproj")).forEach(p -> set.add(p.toAbsolutePath()));
            } catch (Exception ignored) {
                // skip
            }
        }
        List<Path> l = new ArrayList<>(set);
        l.sort((a, b) -> Long.compare(modified(b), modified(a)));
        return l;
    }

    private static long modified(Path p) {
        try {
            return Files.getLastModifiedTime(p).toMillis();
        } catch (Exception e) {
            return 0;
        }
    }

    @SuppressWarnings("unchecked")
    public static Summary summarize(Path p) {
        String name = p.getFileName().toString().replaceFirst("\\.[^.]+$", "");
        int count = 0;
        Path cover = null;
        try {
            String text = Files.readString(p, StandardCharsets.UTF_8);
            if (text.stripLeading().startsWith("{")) {
                Map<String, Object> m = (Map<String, Object>) Json.parse(text);
                if (m.get("name") instanceof String n && !n.isBlank()) {
                    name = n;
                }
                if (m.get("photos") instanceof List<?> photos) {
                    count = photos.size();
                    for (Object o : photos) {
                        Path c = Path.of(String.valueOf(((Map<String, Object>) o).get("path")));
                        if (Files.isRegularFile(c)) {
                            cover = c;
                            break;
                        }
                    }
                }
            }
        } catch (Exception ignored) {
            // unreadable project: still listed
        }
        return new Summary(p, name, count, cover, modified(p));
    }

}
