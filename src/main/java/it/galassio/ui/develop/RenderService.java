package it.galassio.ui.develop;

import it.galassio.engine.Analysis;
import it.galassio.engine.FloatImage;
import it.galassio.engine.Pipeline;
import it.galassio.engine.Settings;
import it.galassio.engine.SourceImage;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Consumer;
import javafx.application.Platform;
import javafx.scene.image.PixelFormat;
import javafx.scene.image.WritableImage;

/**
 * Runs the {@link Pipeline} off the FX thread. A new request supersedes (and cancels) the previous one of the
 * same kind, so dragging a slider never queues stale work. Preview (proxy) and full-resolution renders have
 * independent lanes so a slow 100% render never blocks interactive feedback.
 */
public final class RenderService {
    public record Output(WritableImage image, int[] argb, int w, int h, int fullW, int fullH, Analysis.Result analysis,
                         boolean full) {
    }

    private final ExecutorService previewLane = lane("halation-preview");
    private final ExecutorService fullLane = lane("halation-full");
    private final AtomicLong previewGen = new AtomicLong();
    private final AtomicLong fullGen = new AtomicLong();

    private static ExecutorService lane(String name) {
        return Executors.newSingleThreadExecutor(r -> {
            Thread t = new Thread(r, name);
            t.setDaemon(true);
            return t;
        });
    }

    public void cancelFull() {
        fullGen.incrementAndGet();
    }

    public void requestPreview(SourceImage src, Settings s, int maxDim, boolean analyze, Consumer<Output> done) {
        submit(previewLane, previewGen, src, s, maxDim, analyze, false, done, null);
    }

    public void requestFull(SourceImage src, Settings s, Consumer<Output> done, Consumer<Throwable> error) {
        submit(fullLane, fullGen, src, s, 0, false, true, done, error);
    }

    private void submit(ExecutorService lane, AtomicLong gen, SourceImage src, Settings s, int maxDim, boolean analyze,
                        boolean full, Consumer<Output> done, Consumer<Throwable> error) {
        final long my = gen.incrementAndGet();
        lane.submit(() -> {
            try {
                if (gen.get() != my) {
                    return;
                }
                FloatImage lin = maxDim > 0 ? src.proxy(maxDim) : src.full();
                double scale = lin.w / (double) src.width;
                FloatImage out = Pipeline.render(lin, s, scale, () -> gen.get() != my);
                int[] size = Pipeline.outputSize(src.width, src.height, s);
                int[] argb = Pipeline.toArgb(out);
                Analysis.Result an = analyze ? Analysis.analyze(out) : null;
                if (gen.get() != my) {
                    return;
                }
                Platform.runLater(() -> {
                    if (gen.get() != my) {
                        return;
                    }
                    WritableImage img = new WritableImage(out.w, out.h);
                    img.getPixelWriter().setPixels(0, 0, out.w, out.h, PixelFormat.getIntArgbInstance(), argb, 0, out.w);
                    done.accept(new Output(img, argb, out.w, out.h, size[0], size[1], an, full));
                });
            } catch (Pipeline.Cancelled c) {
                // superseded
            } catch (Throwable t) {
                if (error != null) {
                    Platform.runLater(() -> error.accept(t));
                } else {
                    t.printStackTrace();
                }
            }
        });
    }
}
