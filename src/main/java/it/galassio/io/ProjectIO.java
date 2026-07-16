package it.galassio.io;

import it.galassio.adjustments.AdjustmentRegistry;
import it.galassio.model.LayerModel;
import it.galassio.model.ProjectModel;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

public final class ProjectIO {
    public static final String EXTENSION = "hproj";

    private ProjectIO() {
    }

    public static void save(ProjectModel project, Path path) throws Exception {
        if (path.getParent() != null) {
            Files.createDirectories(path.getParent());
        }
        Properties properties = new Properties();
        properties.setProperty("project.name", project.nameProperty().get());
        properties.setProperty("layer.count", Integer.toString(project.layers().size()));
        for (int i = 0; i < project.layers().size(); i++) {
            LayerModel layer = project.layers().get(i);
            String prefix = "layer." + i + ".";
            properties.setProperty(prefix + "name", layer.nameProperty().get());
            if (layer.sourcePathProperty().get() != null) {
                properties.setProperty(prefix + "path", layer.sourcePathProperty().get().toAbsolutePath().toString());
            }
            properties.setProperty(prefix + "opacity", Integer.toString(layer.opacityPercentProperty().get()));
            AdjustmentRegistry.all().forEach(adjustment ->
                    properties.setProperty(prefix + "adjustment." + adjustment.id(),
                            Integer.toString(layer.adjustment(adjustment.id()).get())));
            properties.setProperty(prefix + "curve.shadows", Integer.toString(layer.curve().shadowsProperty().get()));
            properties.setProperty(prefix + "curve.midtones", Integer.toString(layer.curve().midtonesProperty().get()));
            properties.setProperty(prefix + "curve.highlights", Integer.toString(layer.curve().highlightsProperty().get()));
        }
        try (OutputStream output = Files.newOutputStream(path)) {
            properties.store(output, "Halation project");
        }
        project.projectPathProperty().set(path);
    }

    public static void load(ProjectModel project, Path path) throws Exception {
        Properties properties = new Properties();
        try (InputStream input = Files.newInputStream(path)) {
            properties.load(input);
        }
        project.clear();
        project.nameProperty().set(properties.getProperty("project.name", stripExtension(path.getFileName().toString())));
        project.projectPathProperty().set(path);
        int count = Integer.parseInt(properties.getProperty("layer.count", "0"));
        for (int i = 0; i < count; i++) {
            String prefix = "layer." + i + ".";
            String storedPath = properties.getProperty(prefix + "path", "");
            if (storedPath.isBlank()) {
                continue;
            }
            Path imagePath = Path.of(storedPath);
            if (!Files.isRegularFile(imagePath)) {
                continue;
            }
            LayerModel layer = LayerModel.fromPath(imagePath);
            layer.nameProperty().set(properties.getProperty(prefix + "name", imagePath.getFileName().toString()));
            layer.opacityPercentProperty().set(parse(properties.getProperty(prefix + "opacity"), 100));
            AdjustmentRegistry.all().forEach(adjustment -> layer.adjustment(adjustment.id()).set(
                    parse(properties.getProperty(prefix + "adjustment." + adjustment.id()), adjustment.defaultValue())));
            layer.curve().shadowsProperty().set(parse(properties.getProperty(prefix + "curve.shadows"), 50));
            layer.curve().midtonesProperty().set(parse(properties.getProperty(prefix + "curve.midtones"), 50));
            layer.curve().highlightsProperty().set(parse(properties.getProperty(prefix + "curve.highlights"), 50));
            project.addLayer(layer);
        }
    }

    private static int parse(String value, int fallback) {
        if (value == null) {
            return fallback;
        }
        try {
            return Integer.parseInt(value);
        } catch (NumberFormatException exception) {
            return fallback;
        }
    }

    private static String stripExtension(String name) {
        return name.replaceFirst("\\.[^.]+$", "");
    }
}
