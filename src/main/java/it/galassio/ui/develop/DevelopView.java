package it.galassio.ui.develop;

import it.galassio.Theme;
import it.galassio.engine.AutoTone;
import it.galassio.engine.BuiltinLooks;
import it.galassio.engine.CubeLut;
import it.galassio.engine.LutExporter;
import it.galassio.engine.Param;
import it.galassio.engine.Params;
import it.galassio.engine.Settings;
import it.galassio.engine.SourceImage;
import it.galassio.io.PresetStore;
import it.galassio.io.SettingsIO;
import it.galassio.model.CatalogModel;
import it.galassio.model.EditModel;
import it.galassio.model.PhotoModel;
import it.galassio.undo.SimpleAction;
import it.galassio.undo.UndoManager;
import java.io.File;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import javafx.application.Platform;
import javafx.collections.FXCollections;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ListView;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TextInputControl;
import javafx.scene.control.TextInputDialog;
import javafx.scene.control.ToggleButton;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.stage.FileChooser;
import javafx.stage.Stage;

/** The Develop module: viewer, tool bar, preset/snapshot panel, adjustment panels and filmstrip. */
public final class DevelopView extends BorderPane {
    private static Settings clipboard;

    private final Stage owner;
    private final CatalogModel catalog;
    private final UndoManager undo;
    private final DevelopViewer viewer;
    private final ScopesView scopes = new ScopesView();
    private final VBox rightContent = new VBox();
    private final VBox leftContent = new VBox();
    private final Label title = new Label();
    private final Runnable onImport;
    private final Runnable onExport;
    private final Runnable onLibrary;
    private final ToggleButton cropBtn = new ToggleButton("Crop");
    private final ToggleButton wbBtn = new ToggleButton("WB Picker");
    private final ToggleButton beforeBtn = new ToggleButton("Before");
    private final ToggleButton splitBtn = new ToggleButton("Split");
    private final ToggleButton clipBtn = new ToggleButton("Clipping");
    private final javafx.event.EventHandler<KeyEvent> keyFilter = this::onKey;
    private final BorderPane centerBox = new BorderPane();
    private PhotoModel shown;

    public DevelopView(Stage owner, CatalogModel catalog, UndoManager undo, Runnable onImport, Runnable onExport, Runnable onLibrary) {
        this.owner = owner;
        this.catalog = catalog;
        this.undo = undo;
        this.onImport = onImport;
        this.onExport = onExport;
        this.onLibrary = onLibrary;
        viewer = new DevelopViewer(undo);
        viewer.setAnalysisSink(scopes::update);
        viewer.setOnCropChanged(() -> {
            cropBtn.setSelected(viewer.cropActiveProperty().get());
            wbBtn.setSelected(viewer.tool() == DevelopViewer.Tool.WHITE_BALANCE);
            rebuildRight();
        });
        setStyle("-fx-background-color: " + Theme.rgb(Theme.BACKGROUND) + ";");

        centerBox.setCenter(viewer);
        setTop(buildToolbar());
        setCenter(centerBox);
        setBottom(new Filmstrip(catalog, undo));

        ScrollPane left = scroll(leftContent, 252);
        setLeft(left);
        ScrollPane right = scroll(rightContent, 326);
        setRight(right);

        catalog.activeProperty().addListener((o, a, b) -> show(b));
        show(catalog.activeProperty().get());

        sceneProperty().addListener((o, a, b) -> {
            if (a != null) {
                a.removeEventFilter(KeyEvent.KEY_PRESSED, keyFilter);
            }
            if (b != null) {
                b.addEventFilter(KeyEvent.KEY_PRESSED, keyFilter);
            }
        });
    }

    private ScrollPane scroll(VBox content, double width) {
        content.setStyle("-fx-background-color: " + Theme.rgb(Theme.PANEL) + ";");
        ScrollPane sp = new ScrollPane(content);
        sp.setFitToWidth(true);
        sp.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        sp.setPrefWidth(width);
        sp.setMinWidth(width);
        sp.setStyle("-fx-background: " + Theme.rgb(Theme.PANEL) + "; -fx-background-color: " + Theme.rgb(Theme.PANEL)
                + "; -fx-border-color: " + Theme.rgb(Theme.BORDER) + ";");
        return sp;
    }

    // ------------------------------------------------------------------ toolbar

    private Node buildToolbar() {
        HBox bar = new HBox(6);
        bar.setAlignment(Pos.CENTER_LEFT);
        bar.setPadding(new Insets(6, 10, 6, 10));
        bar.setStyle("-fx-background-color: " + Theme.rgb(Theme.CHROME) + "; -fx-border-color: transparent transparent "
                + Theme.rgb(Theme.BORDER) + " transparent;");
        Button imp = btn("+ Import", onImport);
        Button exp = btn("Export", onExport);
        title.setStyle("-fx-text-fill: " + Theme.rgb(Theme.TEXT_MUTED) + "; -fx-font-size: 12px;");
        Region sp = new Region();
        HBox.setHgrow(sp, Priority.ALWAYS);

        cropBtn.setOnAction(e -> toggleCrop());
        wbBtn.setOnAction(e -> toggleWb());
        beforeBtn.setOnAction(e -> setCompare(beforeBtn.isSelected() ? DevelopViewer.Compare.BEFORE : DevelopViewer.Compare.OFF));
        splitBtn.setOnAction(e -> setCompare(splitBtn.isSelected() ? DevelopViewer.Compare.SPLIT : DevelopViewer.Compare.OFF));
        clipBtn.setOnAction(e -> viewer.toggleClipping());
        for (ToggleButton t : new ToggleButton[] {cropBtn, wbBtn, beforeBtn, splitBtn, clipBtn}) {
            t.setFocusTraversable(false);
            t.setStyle("-fx-font-size: 11px; -fx-padding: 4 9 4 9;");
        }
        Button fit = btn("Fit", viewer::setFit);
        Button z100 = btn("100%", viewer::zoomTo100);
        Button auto = btn("Auto", this::autoTone);
        auto.setTooltip(new javafx.scene.control.Tooltip("Auto tone (Ctrl+U)"));
        Button copy = btn("Copy", this::copySettings);
        Button paste = btn("Paste", this::pasteSettings);
        Button undoB = btn("↶", undo::undo);
        Button redoB = btn("↷", undo::redo);
        bar.getChildren().addAll(imp, exp, sep(), cropBtn, wbBtn, sep(), beforeBtn, splitBtn, clipBtn, sep(), fit, z100,
                sep(), auto, copy, paste, sp, title, sep(), undoB, redoB);
        return bar;
    }

    private Button btn(String text, Runnable r) {
        Button b = new Button(text);
        b.setFocusTraversable(false);
        b.setStyle("-fx-font-size: 11px; -fx-padding: 4 9 4 9;");
        b.setOnAction(e -> r.run());
        return b;
    }

    private Node sep() {
        Region r = new Region();
        r.setPrefWidth(1);
        r.setMinWidth(1);
        r.setPrefHeight(18);
        r.setStyle("-fx-background-color: " + Theme.rgb(Theme.BORDER) + ";");
        HBox.setMargin(r, new Insets(0, 4, 0, 4));
        return r;
    }

    private void setCompare(DevelopViewer.Compare c) {
        beforeBtn.setSelected(c == DevelopViewer.Compare.BEFORE);
        splitBtn.setSelected(c == DevelopViewer.Compare.SPLIT);
        viewer.setCompare(c);
    }

    private void toggleCrop() {
        if (shown == null) {
            cropBtn.setSelected(false);
            return;
        }
        if (viewer.cropActiveProperty().get()) {
            viewer.commitCrop();
        } else {
            wbBtn.setSelected(false);
            viewer.setTool(DevelopViewer.Tool.CROP);
        }
        cropBtn.setSelected(viewer.cropActiveProperty().get());
        rebuildRight();
    }

    private void toggleWb() {
        if (shown == null) {
            wbBtn.setSelected(false);
            return;
        }
        if (wbBtn.isSelected()) {
            cropBtn.setSelected(false);
            viewer.setTool(DevelopViewer.Tool.WHITE_BALANCE);
        } else {
            viewer.setTool(DevelopViewer.Tool.NONE);
        }
    }

    // ------------------------------------------------------------------ photo switching

    private void show(PhotoModel p) {
        shown = p;
        cropBtn.setSelected(false);
        wbBtn.setSelected(false);
        viewer.setPhoto(p);
        title.textProperty().unbind();
        if (p != null) {
            title.textProperty().bind(p.nameProperty());
        } else {
            title.setText("");
        }
        centerBox.setBottom(p == null ? null : new WheelsPanel(p.edit(), undo));
        rebuildLeft();
        rebuildRight();
    }

    // ------------------------------------------------------------------ left panel

    private void rebuildLeft() {
        leftContent.getChildren().clear();
        if (shown == null) {
            return;
        }
        PhotoModel p = shown;
        ListView<PresetStore.Preset> presets = new ListView<>(FXCollections.observableArrayList(PresetStore.all()));
        presets.setPrefHeight(240);
        presets.setFocusTraversable(false);
        presets.setOnMouseClicked(e -> {
            var sel = presets.getSelectionModel().getSelectedItem();
            if (sel != null && e.getClickCount() == 2) {
                applyPreset(p, sel);
            }
        });
        Button apply = btn("Apply", () -> {
            var sel = presets.getSelectionModel().getSelectedItem();
            if (sel != null) {
                applyPreset(p, sel);
            }
        });
        Button save = btn("Save current...", () -> {
            TextInputDialog d = new TextInputDialog("My preset");
            Theme.styleDialog(d);
            d.initOwner(owner);
            d.setHeaderText("Save the current look as a preset (geometry is not included)");
            d.setContentText("Name");
            d.showAndWait().ifPresent(n -> {
                if (!n.isBlank()) {
                    try {
                        PresetStore.save(n.trim(), p.edit().snapshot());
                        presets.setItems(FXCollections.observableArrayList(PresetStore.all()));
                    } catch (Exception ex) {
                        alert("Could not save preset: " + ex.getMessage());
                    }
                }
            });
        });
        Button del = btn("Delete", () -> {
            var sel = presets.getSelectionModel().getSelectedItem();
            if (sel != null && !sel.builtin()) {
                try {
                    PresetStore.delete(sel);
                } catch (Exception ignored) {
                    // ignore
                }
                presets.setItems(FXCollections.observableArrayList(PresetStore.all()));
            }
        });
        HBox pb = new HBox(6, apply, save, del);

        ListView<PhotoModel.Snapshot> snaps = new ListView<>(p.snapshots());
        snaps.setPrefHeight(130);
        snaps.setFocusTraversable(false);
        snaps.setOnMouseClicked(e -> {
            var sel = snaps.getSelectionModel().getSelectedItem();
            if (sel != null && e.getClickCount() == 2) {
                applyUndoable(p, sel.settings());
            }
        });
        Button addSnap = btn("Add snapshot", () -> {
            TextInputDialog d = new TextInputDialog("Snapshot " + (p.snapshots().size() + 1));
            Theme.styleDialog(d);
            d.initOwner(owner);
            d.setHeaderText("Name this snapshot");
            d.setContentText("Name");
            d.showAndWait().ifPresent(n -> {
                if (!n.isBlank()) {
                    p.snapshots().add(new PhotoModel.Snapshot(n.trim(), p.edit().snapshot()));
                }
            });
        });
        Button delSnap = btn("Remove", () -> {
            var sel = snaps.getSelectionModel().getSelectedItem();
            if (sel != null) {
                p.snapshots().remove(sel);
            }
        });
        Button cmp = btn("Compare A/B", () -> {
            var sel = snaps.getSelectionModel().getSelectedItem();
            if (sel != null) {
                Settings cur = p.edit().snapshot();
                applyUndoable(p, sel.settings());
                p.snapshots().add(new PhotoModel.Snapshot("(previous state)", cur));
            }
        });
        HBox sb = new HBox(6, addSnap, delSnap);
        Label hint = hint("Double-click to apply. 'Compare A/B' swaps to the selected snapshot and keeps your previous state as a new snapshot.");

        leftContent.getChildren().addAll(
                new Section("Presets", true, null, presets, pb),
                new Section("Snapshots", true, null, snaps, sb, cmp, hint),
                new Section("Keyboard", false, null, hint(
                        "R crop  |  W white balance picker  |  \\ before/after  |  J clipping\n"
                                + "0-5 rating  |  P pick  |  X reject  |  U unflag  |  6-9 colour label\n"
                                + "Z fit/100%  |  ← → previous/next photo\n"
                                + "Ctrl+Z / Ctrl+Y undo/redo  |  Ctrl+U auto tone\n"
                                + "Ctrl+Shift+C / V copy/paste settings  |  Ctrl+E export\n"
                                + "Double-click a slider label to reset it")));
    }

    private Label hint(String t) {
        Label l = new Label(t);
        l.setWrapText(true);
        l.setStyle("-fx-font-size: 10px; -fx-text-fill: " + Theme.rgb(Theme.TEXT_MUTED) + ";");
        return l;
    }

    private void applyPreset(PhotoModel p, PresetStore.Preset preset) {
        Settings before = p.edit().snapshot();
        Settings s = preset.settings();
        double[] v = before.v.clone();
        for (Param param : Params.all()) {
            if (PresetStore.APPLIED_GROUPS.contains(param.group())) {
                v[Params.index(param.id())] = s.get(param.id());
            }
        }
        applyUndoable(p, new Settings(v, s.curves, s.lut));
    }

    // ------------------------------------------------------------------ right panel

    private void rebuildRight() {
        rightContent.getChildren().clear();
        if (shown == null) {
            Label l = new Label("No photo selected");
            l.setPadding(new Insets(20));
            l.setStyle("-fx-text-fill: " + Theme.rgb(Theme.TEXT_MUTED) + ";");
            rightContent.getChildren().add(l);
            return;
        }
        PhotoModel p = shown;
        EditModel ed = p.edit();
        rightContent.getChildren().addAll(
                scopes,
                new Section("Basic", true, () -> resetGroupIds(p, "temp", "tint", "exposure", "contrast", "highlights", "shadows",
                        "whites", "blacks", "texture", "clarity", "dehaze", "vibrance", "saturation"),
                        sliders(ed, "temp", "tint", "exposure", "contrast", "highlights", "shadows", "whites", "blacks"),
                        new Label(""),
                        sliders(ed, "texture", "clarity", "dehaze", "vibrance", "saturation")),
                new Section("Tone Curve", false, () -> resetCurves(p), new ToneCurvePanel(ed, undo)),
                new Section("HSL / Color", false, () -> resetGroupAll(p, Params.G_HSL), new HslPanel(ed, undo)),
                new Section("Color Grading", false, () -> resetGroupAll(p, Params.G_GRADING), new GradingPanel(ed, undo)),
                lookSection(p),
                new Section("Detail", false, () -> resetGroupAll(p, Params.G_DETAIL),
                        hint("Sharpening"),
                        sliders(ed, "sharp_amount", "sharp_radius", "sharp_detail", "sharp_masking"),
                        hint("Noise reduction"),
                        sliders(ed, "nr_luma", "nr_color")),
                new Section("Effects", false, () -> resetGroupAll(p, Params.G_EFFECTS),
                        hint("Halation (film highlight glow)"),
                        sliders(ed, "halation_amount", "halation_radius", "halation_threshold"),
                        hint("Grain"),
                        sliders(ed, "grain_amount", "grain_size", "grain_rough"),
                        hint("Vignette"),
                        sliders(ed, "vignette_amount", "vignette_midpoint", "vignette_roundness", "vignette_feather")),
                geometrySection(p),
                infoSection(p));
    }

    private VBox sliders(EditModel ed, String... ids) {
        VBox box = new VBox(8);
        for (String id : ids) {
            box.getChildren().add(new ParamSlider(Params.get(id), ed.prop(id), undo));
        }
        return box;
    }

    private void resetGroupIds(PhotoModel p, String... ids) {
        Settings before = p.edit().snapshot();
        Settings after = before;
        for (String id : ids) {
            after = after.with(id, Params.get(id).def());
        }
        applyUndoable(p, after);
    }

    private void resetGroupAll(PhotoModel p, String group) {
        Settings before = p.edit().snapshot();
        Settings after = before;
        for (Param param : Params.group(group)) {
            after = after.with(param.id(), param.def());
        }
        applyUndoable(p, after);
    }

    private void resetCurves(PhotoModel p) {
        Settings before = p.edit().snapshot();
        applyUndoable(p, new Settings(before.v, new double[4][], before.lut));
    }

    private Section lookSection(PhotoModel p) {
        EditModel ed = p.edit();
        List<String> names = new ArrayList<>();
        names.add("None");
        for (var l : BuiltinLooks.all()) {
            names.add(l.name());
        }
        ComboBox<String> combo = new ComboBox<>(FXCollections.observableArrayList(names));
        combo.setMaxWidth(Double.MAX_VALUE);
        CubeLut current = ed.lutProperty().get();
        final boolean[] syncing = {false};
        Runnable sync = () -> {
            syncing[0] = true;
            CubeLut c = ed.lutProperty().get();
            if (c == null) {
                combo.getSelectionModel().select(0);
            } else {
                String label = "Custom: " + c.name;
                int idx = -1;
                for (int i = 1; i < names.size(); i++) {
                    if (c.source != null && c.source.equals("builtin:" + BuiltinLooks.all().get(i - 1).id())) {
                        idx = i;
                    }
                }
                if (idx < 0) {
                    if (!combo.getItems().contains(label)) {
                        combo.getItems().add(label);
                    }
                    combo.getSelectionModel().select(label);
                } else {
                    combo.getSelectionModel().select(idx);
                }
            }
            syncing[0] = false;
        };
        sync.run();
        ed.lutProperty().addListener((o, a, b) -> sync.run());
        combo.getSelectionModel().selectedIndexProperty().addListener((o, a, b) -> {
            if (syncing[0] || b.intValue() < 0) {
                return;
            }
            int i = b.intValue();
            if (i >= names.size()) {
                return; // custom entry already active
            }
            CubeLut lut = i == 0 ? null : BuiltinLooks.lut(BuiltinLooks.all().get(i - 1).id());
            Settings before = ed.snapshot();
            applyUndoable(p, before.withLut(lut));
        });
        Button load = btn("Load .cube...", () -> {
            FileChooser fc = new FileChooser();
            fc.setTitle("Load 3D LUT");
            fc.getExtensionFilters().add(new FileChooser.ExtensionFilter("3D LUT (.cube)", "*.cube"));
            File f = fc.showOpenDialog(owner);
            if (f != null) {
                try {
                    CubeLut lut = CubeLut.load(f.toPath());
                    applyUndoable(p, ed.snapshot().withLut(lut));
                } catch (Exception ex) {
                    alert("Could not load LUT: " + ex.getMessage());
                }
            }
        });
        Button export = btn("Export look as .cube...", () -> {
            FileChooser fc = new FileChooser();
            fc.setTitle("Export look as 3D LUT");
            fc.getExtensionFilters().add(new FileChooser.ExtensionFilter("3D LUT (.cube)", "*.cube"));
            fc.setInitialFileName(p.nameProperty().get().replaceFirst("\\.[^.]+$", "") + "_look.cube");
            File f = fc.showSaveDialog(owner);
            if (f != null) {
                try {
                    String n = f.getName().replaceFirst("\\.[^.]+$", "");
                    LutExporter.bake(ed.snapshot(), 33, n).write(f.toPath());
                    info("Saved " + f.getName() + " (33x33x33). Spatial effects (clarity, grain, vignette, sharpening, crop) are not part of a LUT.");
                } catch (Exception ex) {
                    alert("Could not export LUT: " + ex.getMessage());
                }
            }
        });
        HBox row = new HBox(6, load);
        return new Section("Look / LUT", false, () -> applyUndoable(p, ed.snapshot().withLut(null).with("lut_intensity", 100)),
                combo, row, new ParamSlider(Params.get("lut_intensity"), ed.prop("lut_intensity"), undo), export);
    }

    private Section geometrySection(PhotoModel p) {
        EditModel ed = p.edit();
        boolean cropping = viewer.cropActiveProperty().get();
        Button crop = btn(cropping ? "Done (Enter)" : "Crop overlay (R)", this::toggleCrop);
        ComboBox<String> aspect = new ComboBox<>(FXCollections.observableArrayList("Free", "Original", "1:1", "5:4", "4:3", "3:2",
                "16:9", "4:5", "3:4", "2:3", "9:16"));
        aspect.getSelectionModel().selectFirst();
        aspect.setMaxWidth(Double.MAX_VALUE);
        aspect.setOnAction(e -> {
            String s = aspect.getValue();
            double ratio = switch (s) {
                case "Original" -> -1;
                case "1:1" -> 1;
                case "5:4" -> 5 / 4.0;
                case "4:3" -> 4 / 3.0;
                case "3:2" -> 3 / 2.0;
                case "16:9" -> 16 / 9.0;
                case "4:5" -> 4 / 5.0;
                case "3:4" -> 3 / 4.0;
                case "2:3" -> 2 / 3.0;
                case "9:16" -> 9 / 16.0;
                default -> 0;
            };
            viewer.setCropAspect(ratio);
        });
        Button cancel = btn("Cancel", viewer::cancelCrop);
        Button resetCrop = btn("Reset crop", () -> {
            if (viewer.cropActiveProperty().get()) {
                viewer.resetCrop();
            } else {
                resetGroupIds(p, "crop_x", "crop_y", "crop_w", "crop_h");
            }
        });
        HBox cropRow = new HBox(6, crop);
        if (cropping) {
            cropRow.getChildren().add(cancel);
        }
        Button rl = btn("↺ 90°", () -> rotate(p, -1));
        Button rr = btn("↻ 90°", () -> rotate(p, 1));
        Button fh = btn("Flip H", () -> flip(p, "flip_h"));
        Button fv = btn("Flip V", () -> flip(p, "flip_v"));
        return new Section("Geometry", cropping, () -> applyUndoable(p, geometryReset(ed.snapshot())),
                cropRow, aspect, resetCrop,
                new ParamSlider(Params.get("straighten"), ed.prop("straighten"), undo),
                new HBox(6, rl, rr, fh, fv));
    }

    private Settings geometryReset(Settings s) {
        Settings r = s;
        for (Param param : Params.group(Params.G_GEOMETRY)) {
            r = r.with(param.id(), param.def());
        }
        return r;
    }

    private void rotate(PhotoModel p, int dir) {
        Settings before = p.edit().snapshot();
        int rot = (int) before.get("rot90");
        Settings after = before.with("rot90", ((rot + dir) % 4 + 4) % 4).with("crop_x", 0).with("crop_y", 0)
                .with("crop_w", 1).with("crop_h", 1);
        applyUndoable(p, after);
    }

    private void flip(PhotoModel p, String id) {
        Settings before = p.edit().snapshot();
        Settings after = before.with(id, before.get(id) > 0.5 ? 0 : 1).with("crop_x", 0).with("crop_y", 0)
                .with("crop_w", 1).with("crop_h", 1);
        applyUndoable(p, after);
    }

    private Section infoSection(PhotoModel p) {
        VBox box = new VBox(4);
        box.getChildren().add(hint("File: " + p.path()));
        try {
            box.getChildren().add(hint("Size on disk: " + String.format("%.2f MB", Files.size(p.path()) / 1048576.0)));
            box.getChildren().add(hint("Modified: " + Files.getLastModifiedTime(p.path())));
        } catch (Exception ignored) {
            // file may be gone
        }
        SourceImage src = p.sourceProperty().get();
        if (src != null) {
            box.getChildren().add(hint("Dimensions: " + src.width + " x " + src.height + " px ("
                    + String.format("%.1f", src.width * (double) src.height / 1e6) + " MP)"));
        }
        return new Section("Info", false, null, box);
    }

    // ------------------------------------------------------------------ actions

    private void applyUndoable(PhotoModel p, Settings after) {
        Settings before = p.edit().snapshot();
        undo.run(new SimpleAction(() -> p.edit().apply(before), () -> p.edit().apply(after)));
    }

    public void autoTone() {
        PhotoModel p = shown;
        if (p == null || p.sourceProperty().get() == null) {
            return;
        }
        SourceImage src = p.sourceProperty().get();
        Settings base = p.edit().snapshot().geometryStripped();
        Thread t = new Thread(() -> {
            try {
                Settings result = AutoTone.compute(src.proxy(1024), base);
                Platform.runLater(() -> {
                    if (shown == p) {
                        Settings cur = p.edit().snapshot();
                        Settings merged = cur;
                        for (String id : new String[] {"exposure", "contrast", "highlights", "shadows", "whites", "blacks", "vibrance"}) {
                            merged = merged.with(id, result.get(id));
                        }
                        applyUndoable(p, merged);
                    }
                });
            } catch (Throwable ex) {
                Platform.runLater(() -> alert("Auto tone failed: " + ex.getMessage()));
            }
        }, "halation-autotone");
        t.setDaemon(true);
        t.start();
    }

    public void copySettings() {
        if (shown != null) {
            clipboard = shown.edit().snapshot();
        }
    }

    public void pasteSettings() {
        if (shown == null || clipboard == null) {
            return;
        }
        Settings before = shown.edit().snapshot();
        double[] v = before.v.clone();
        for (Param param : Params.all()) {
            if (!param.group().equals(Params.G_GEOMETRY)) {
                v[Params.index(param.id())] = clipboard.get(param.id());
            }
        }
        applyUndoable(shown, new Settings(v, clipboard.curves, clipboard.lut));
    }

    public void resetAll() {
        if (shown != null) {
            applyUndoable(shown, Settings.defaults());
        }
    }

    public void toggleBefore() {
        setCompare(beforeBtn.isSelected() ? DevelopViewer.Compare.OFF : DevelopViewer.Compare.BEFORE);
    }

    private void alert(String msg) {
        javafx.scene.control.Alert a = new javafx.scene.control.Alert(javafx.scene.control.Alert.AlertType.WARNING);
        Theme.styleDialog(a);
        a.initOwner(owner);
        a.setHeaderText(null);
        a.setContentText(msg);
        a.showAndWait();
    }

    private void info(String msg) {
        javafx.scene.control.Alert a = new javafx.scene.control.Alert(javafx.scene.control.Alert.AlertType.INFORMATION);
        Theme.styleDialog(a);
        a.initOwner(owner);
        a.setHeaderText(null);
        a.setContentText(msg);
        a.showAndWait();
    }

    // ------------------------------------------------------------------ keyboard

    private void onKey(KeyEvent e) {
        if (getScene() == null || !isVisible()) {
            return;
        }
        if (getScene().getFocusOwner() instanceof TextInputControl) {
            return;
        }
        if (e.isControlDown() || e.isAltDown() || e.isMetaDown()) {
            return;
        }
        PhotoModel p = shown;
        KeyCode c = e.getCode();
        boolean used = true;
        if (viewer.cropActiveProperty().get() && (c == KeyCode.ENTER || c == KeyCode.ESCAPE)) {
            if (c == KeyCode.ENTER) {
                viewer.commitCrop();
            } else {
                viewer.cancelCrop();
            }
            cropBtn.setSelected(false);
            rebuildRight();
        } else if (c == KeyCode.R) {
            cropBtn.setSelected(!viewer.cropActiveProperty().get());
            toggleCrop();
        } else if (c == KeyCode.W) {
            wbBtn.setSelected(!wbBtn.isSelected());
            toggleWb();
        } else if (c == KeyCode.J) {
            clipBtn.setSelected(!clipBtn.isSelected());
            viewer.toggleClipping();
        } else if (c == KeyCode.BACK_SLASH) {
            toggleBefore();
        } else if (c == KeyCode.Z) {
            if (viewer.compare() == DevelopViewer.Compare.OFF || true) {
                viewer.zoomTo100();
            }
        } else if (c == KeyCode.F) {
            viewer.setFit();
        } else if (c == KeyCode.LEFT || c == KeyCode.RIGHT) {
            int idx = catalog.photos().indexOf(p) + (c == KeyCode.LEFT ? -1 : 1);
            if (idx >= 0 && idx < catalog.photos().size()) {
                catalog.activeProperty().set(catalog.photos().get(idx));
            }
        } else if (p != null && c.isDigitKey() && !e.isShiftDown()) {
            int d = c.ordinal() - KeyCode.DIGIT0.ordinal();
            if (d >= 0 && d <= 5) {
                p.ratingProperty().set(d);
            } else if (d >= 6 && d <= 9) {
                p.labelProperty().set(new String[] {"red", "yellow", "green", "blue"}[d - 6]);
            } else {
                used = false;
            }
        } else if (p != null && c == KeyCode.P) {
            p.flagProperty().set(p.flagProperty().get() == 1 ? 0 : 1);
        } else if (p != null && c == KeyCode.X) {
            p.flagProperty().set(p.flagProperty().get() == -1 ? 0 : -1);
        } else if (p != null && c == KeyCode.U) {
            p.flagProperty().set(0);
        } else {
            used = false;
        }
        if (used) {
            e.consume();
        }
    }
}
