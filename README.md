# Halation

<img width="1919" height="1079" alt="immagine" src="https://github.com/user-attachments/assets/3beb5640-5911-4662-a8e6-93c0f05eb94e" />


Halation is a vibe-coded desktop image colour grading workspace written in JavaFX

## Requirements

- JDK 26 (or a compatible JDK with `javac`, `jar` and `jpackage`)
- Internet access the first time `scripts\run.bat` or `scripts\build-exe.bat` downloads JavaFX and `javafx-customcaption` into `lib`

## Run in development

```bat
scripts\run.bat
```

## Create the Windows executable

```bat
scripts\build-exe.bat
```

The packaged application is written to `dist\Halation`.

Not implemented yet: RAW import, EXIF panel, local masks, command palette, reference-image colour match, FFmpeg video export (the video editor is still preview-only).
