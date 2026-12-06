package it.galassio;

import it.galassio.ui.StartScreen;
import java.awt.image.BufferedImage;
import java.nio.file.Path;
import javafx.animation.PauseTransition;
import javafx.application.Application;
import javafx.application.Platform;
import javafx.scene.Scene;
import javafx.stage.Stage;
import javafx.util.Duration;

public final class HomeSmoke extends Application {
    public static void main(String[] a) { Application.launch(HomeSmoke.class, a); }

    @Override
    public void start(Stage stage) {
        Path work = Path.of(getParameters().getRaw().get(0));
        StartScreen s = new StartScreen(stage, new StartScreen.StartScreenHandler() {
            public void onNewProject() { }
            public void onOpenFile() { }
            public void onImportPhotos() { }
            public void onOpenRecent(Path p) { }
        });
        Scene scene = new Scene(s, 1400, 850);
        Theme.applyGlobalCSS(scene);
        stage.setScene(scene);
        stage.show();
        PauseTransition t = new PauseTransition(Duration.seconds(2));
        t.setOnFinished(e -> {
            try {
                var wi = scene.snapshot(null);
                int w = (int) wi.getWidth(), h = (int) wi.getHeight();
                BufferedImage o = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
                for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) o.setRGB(x, y, wi.getPixelReader().getArgb(x, y));
                javax.imageio.ImageIO.write(o, "png", work.resolve("home.png").toFile());
            } catch (Exception ex) { ex.printStackTrace(); }
            Platform.exit();
        });
        t.play();
    }
}
