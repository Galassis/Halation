package it.galassio;

import it.galassio.model.CatalogModel;
import it.galassio.model.PhotoModel;
import it.galassio.ui.develop.DevelopView;
import it.galassio.undo.UndoManager;
import java.awt.Color;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.File;
import java.nio.file.Path;
import javafx.animation.PauseTransition;
import javafx.application.Application;
import javafx.application.Platform;
import javafx.scene.Scene;
import javafx.stage.Stage;
import javafx.util.Duration;
import javax.imageio.ImageIO;

/** Launches the Develop module on a synthetic photo, edits it and saves a screenshot (args: workdir). */
public final class UiSmoke extends Application {
    @Override
    public void start(Stage stage) throws Exception {
        Path work = Path.of(getParameters().getRaw().get(0));
        File img = work.resolve("smoke.png").toFile();
        BufferedImage bi = new BufferedImage(1800, 1200, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = bi.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setPaint(new GradientPaint(0, 0, new Color(250, 190, 120), 0, 1200, new Color(30, 50, 110)));
        g.fillRect(0, 0, 1800, 1200);
        g.setColor(new Color(240, 240, 235));
        g.fillOval(1250, 150, 160, 160);
        g.setColor(new Color(40, 90, 50));
        g.fillPolygon(new int[] {0, 500, 900, 1300, 1800, 1800, 0}, new int[] {900, 650, 800, 600, 850, 1200, 1200}, 7);
        g.setColor(new Color(200, 70, 60));
        g.fillRect(300, 800, 200, 160);
        g.dispose();
        ImageIO.write(bi, "png", img);

        CatalogModel catalog = new CatalogModel();
        UndoManager undo = new UndoManager();
        DevelopView view = new DevelopView(stage, catalog, undo, () -> { }, () -> { }, () -> { });
        Scene scene = new Scene(view, 1500, 900);
        Theme.applyGlobalCSS(scene);
        stage.setScene(scene);
        stage.show();
        PhotoModel p = new PhotoModel(img.toPath());
        catalog.add(p);
        PauseTransition t1 = new PauseTransition(Duration.seconds(2.5));
        t1.setOnFinished(e -> {
            shot(scene, work.resolve("shot1_default.png"));
            undo.run(new it.galassio.undo.SimpleAction(() -> p.edit().resetAll(), () -> {
                p.edit().prop("exposure").set(0.35);
                p.edit().prop("contrast").set(25);
                p.edit().prop("vibrance").set(35);
                p.edit().prop("clarity").set(30);
                p.edit().prop("vignette_amount").set(-30);
                p.edit().prop("cg_shadows_hue").set(210);
                p.edit().prop("cg_shadows_sat").set(35);
                p.edit().prop("halation_amount").set(40);
                p.edit().prop("grain_amount").set(25); p.edit().prop("wh_lift_hue").set(220); p.edit().prop("wh_lift_sat").set(60); p.edit().prop("wh_gain_hue").set(30); p.edit().prop("wh_gain_sat").set(50);
            }));
            PauseTransition t2 = new PauseTransition(Duration.seconds(2.5));
            t2.setOnFinished(e2 -> {
                shot(scene, work.resolve("shot2_graded.png"));
                Platform.exit();
            });
            t2.play();
        });
        t1.play();
    }

    private static void shot(Scene scene, Path out) {
        try {
            javafx.scene.image.WritableImage wi = scene.snapshot(null);
            int w = (int) wi.getWidth();
            int h = (int) wi.getHeight();
            BufferedImage o = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
            var r = wi.getPixelReader();
            for (int y = 0; y < h; y++) {
                for (int x = 0; x < w; x++) {
                    o.setRGB(x, y, r.getArgb(x, y));
                }
            }
            ImageIO.write(o, "png", out.toFile());
        } catch (Exception ex) {
            ex.printStackTrace();
        }
    }
}
