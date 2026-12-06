# Halation

Halation is a desktop photo colour grading workspace written in JavaFX, in the spirit of Lightroom's Develop module.
Every control acts on the real pixels, in the preview and in the exported file (same engine).

## Features

- **Float processing engine** (`it.galassio.engine`): linear-light pipeline, multithreaded, preview on a proxy and full-resolution render for export and 100% zoom.
- **Basic**: temperature/tint (with white-balance picker), exposure, contrast, highlights, shadows, whites, blacks, texture, clarity, dehaze, vibrance, saturation.
- **Tone curve**: RGB, R, G, B point curves (monotone spline).
- **HSL / Color mixer**: hue, saturation and luminance for 8 colour bands.
- **Color grading**: shadows / midtones / highlights / global wheels, blending and balance.
- **Look / LUT**: built-in looks are real 3D LUTs; load any `.cube`; **export your current look as a `.cube`**.
- **Detail**: sharpening (amount, radius, detail, masking), luminance and colour noise reduction.
- **Effects**: film **halation**, grain (size, roughness), vignette.
- **Geometry**: crop with aspect ratios, straighten, rotate 90, flip.
- **Scopes**: real histogram, waveform, RGB parade, vectorscope with skin-tone line, clipping overlay.
- **Workflow**: zoom/pan, before/after and split view, undo/redo, presets, snapshots, copy/paste settings, auto tone, rating / flag / colour label, library grid with filters, filmstrip, virtual copies.
- **Export**: JPEG, PNG 8/16-bit, TIFF 8/16-bit, resize, output sharpening, batch.
- Projects are saved as versioned JSON (`.hproj`); old projects are migrated on open.

Not implemented yet: RAW import, EXIF panel, local masks, command palette, reference-image colour match, FFmpeg video export (the video editor is still preview-only).

## Requirements

- JDK 26 (or a compatible JDK with `javac`, `jar` and `jpackage`)
- Internet access the first time `scripts\run.bat` or `scripts\build-exe.bat` downloads JavaFX and `javafx-customcaption` into `lib`

## Run in development

```bat
scripts\run.bat
```

## Run the engine tests

```bat
scripts\test.bat
```

## Create the Windows executable

```bat
scripts\build-exe.bat
```

The packaged application is written to `dist\Halation`.
