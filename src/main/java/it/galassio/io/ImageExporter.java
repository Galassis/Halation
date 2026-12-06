package it.galassio.io;

import it.galassio.engine.FloatImage;
import it.galassio.engine.Pipeline;
import it.galassio.engine.Resample;
import it.galassio.engine.Settings;
import it.galassio.engine.SourceImage;
import java.awt.Transparency;
import java.awt.color.ColorSpace;
import java.awt.image.BufferedImage;
import java.awt.image.ComponentColorModel;
import java.awt.image.DataBuffer;
import java.awt.image.DataBufferUShort;
import java.awt.image.WritableRaster;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.function.BooleanSupplier;
import javax.imageio.IIOImage;
import javax.imageio.ImageIO;
import javax.imageio.ImageWriteParam;
import javax.imageio.ImageWriter;
import javax.imageio.stream.ImageOutputStream;

/** Renders a photo with the full pipeline at export resolution and writes it to disk. */
public final class ImageExporter {
    public enum Format {
        JPEG("JPEG", "jpg"), PNG8("PNG 8-bit", "png"), PNG16("PNG 16-bit", "png"), TIFF8("TIFF 8-bit", "tif"), TIFF16("TIFF 16-bit", "tif");

        public final String label;
        public final String extension;

        Format(String label, String extension) {
            this.label = label;
            this.extension = extension;
        }
    }

    public enum ResizeMode { ORIGINAL, LONG_EDGE, PERCENT }

    public record Options(Format format, int quality, ResizeMode resize, int resizeValue, int sharpen) {
    }

    private ImageExporter() {
    }

    public static void export(SourceImage src, Settings s, Options o, Path target, BooleanSupplier cancelled) throws IOException {
        FloatImage lin = src.full();
        FloatImage out = Pipeline.render(lin, s, 1.0, cancelled);
        lin = null;
        int nw = out.w;
        int nh = out.h;
        switch (o.resize()) {
            case LONG_EDGE -> {
                double f = o.resizeValue() / (double) Math.max(out.w, out.h);
                nw = Math.max(1, (int) Math.round(out.w * f));
                nh = Math.max(1, (int) Math.round(out.h * f));
            }
            case PERCENT -> {
                nw = Math.max(1, (int) Math.round(out.w * o.resizeValue() / 100.0));
                nh = Math.max(1, (int) Math.round(out.h * o.resizeValue() / 100.0));
            }
            default -> { }
        }
        if (nw != out.w || nh != out.h) {
            out = Resample.resize(out, nw, nh);
            Resample.outputSharpen(out, o.sharpen());
        } else if (o.sharpen() > 0) {
            Resample.outputSharpen(out, o.sharpen());
        }
        if (target.getParent() != null) {
            Files.createDirectories(target.getParent());
        }
        write(out, o, target);
    }

    private static void write(FloatImage img, Options o, Path target) throws IOException {
        BufferedImage bi;
        String fmt;
        switch (o.format()) {
            case PNG16, TIFF16 -> {
                ComponentColorModel cm = new ComponentColorModel(ColorSpace.getInstance(ColorSpace.CS_sRGB), false, false,
                        Transparency.OPAQUE, DataBuffer.TYPE_USHORT);
                WritableRaster raster = cm.createCompatibleWritableRaster(img.w, img.h);
                short[] data = ((DataBufferUShort) raster.getDataBuffer()).getData();
                System.arraycopy(Pipeline.toRgb16(img), 0, data, 0, data.length);
                bi = new BufferedImage(cm, raster, false, null);
                fmt = o.format() == Format.PNG16 ? "png" : "tiff";
            }
            default -> {
                bi = new BufferedImage(img.w, img.h, BufferedImage.TYPE_INT_RGB);
                bi.setRGB(0, 0, img.w, img.h, Pipeline.toArgb(img), 0, img.w);
                fmt = switch (o.format()) {
                    case JPEG -> "jpeg";
                    case TIFF8 -> "tiff";
                    default -> "png";
                };
            }
        }
        var writers = ImageIO.getImageWritersByFormatName(fmt);
        if (!writers.hasNext()) {
            throw new IOException("No encoder available for " + fmt);
        }
        ImageWriter w = writers.next();
        try (ImageOutputStream out = ImageIO.createImageOutputStream(target.toFile())) {
            w.setOutput(out);
            ImageWriteParam p = w.getDefaultWriteParam();
            if (o.format() == Format.JPEG) {
                p.setCompressionMode(ImageWriteParam.MODE_EXPLICIT);
                p.setCompressionQuality(Math.max(0.05f, Math.min(1f, o.quality() / 100f)));
            }
            w.write(null, new IIOImage(bi, null, null), p);
        } finally {
            w.dispose();
        }
    }
}
