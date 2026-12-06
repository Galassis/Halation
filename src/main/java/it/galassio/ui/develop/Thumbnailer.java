package it.galassio.ui.develop;

import it.galassio.engine.FloatImage;
import it.galassio.engine.Pipeline;
import it.galassio.engine.Settings;
import it.galassio.engine.SourceImage;
import it.galassio.model.PhotoModel;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;
import javafx.application.Platform;
import javafx.scene.image.PixelFormat;
import javafx.scene.image.WritableImage;

/** Renders small graded thumbnails for filmstrip / library cells. */
public final class Thumbnailer {
    private static final int SIZE = 320;
    private static final ExecutorService EXEC = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "halation-thumbs");
        t.setDaemon(true);
        return t;
    });

    private Thumbnailer() {
    }

    /** Wires a photo so its thumbnail follows edits and source loading. */
    public static void track(PhotoModel p) {
        if (p.thumbnailProperty().get() != null || p.sourceProperty().get() != null) {
            update(p);
        }
        p.sourceProperty().addListener((o, a, b) -> update(p));
        p.edit().revisionProperty().addListener(new javafx.beans.value.ChangeListener<Number>() {
            private javafx.animation.PauseTransition pause;

            @Override
            public void changed(javafx.beans.value.ObservableValue<? extends Number> obs, Number a, Number b) {
                if (pause == null) {
                    pause = new javafx.animation.PauseTransition(javafx.util.Duration.millis(350));
                    pause.setOnFinished(e -> update(p));
                }
                pause.playFromStart();
            }
        });
    }

    private static final java.util.Map<PhotoModel, AtomicInteger> GENS = new java.util.WeakHashMap<>();

    public static void update(PhotoModel p) {
        SourceImage src = p.sourceProperty().get();
        if (src == null) {
            return;
        }
        final Settings s = p.edit().snapshot();
        final AtomicInteger gen;
        synchronized (GENS) {
            gen = GENS.computeIfAbsent(p, k -> new AtomicInteger());
        }
        final int my = gen.incrementAndGet();
        EXEC.submit(() -> {
            try {
                if (gen.get() != my) {
                    return;
                }
                FloatImage lin = src.proxy(SIZE);
                FloatImage out = Pipeline.render(lin, s, lin.w / (double) src.width, null);
                int[] argb = Pipeline.toArgb(out);
                Platform.runLater(() -> {
                    WritableImage img = new WritableImage(out.w, out.h);
                    img.getPixelWriter().setPixels(0, 0, out.w, out.h, PixelFormat.getIntArgbInstance(), argb, 0, out.w);
                    p.thumbnailProperty().set(img);
                });
            } catch (Throwable t) {
                // thumbnails are best effort
            }
        });
    }
}
