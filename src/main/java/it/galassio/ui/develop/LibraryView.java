package it.galassio.ui.develop;

import it.galassio.Theme;
import it.galassio.model.CatalogModel;
import it.galassio.model.PhotoModel;
import java.util.List;
import javafx.collections.ListChangeListener;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TextField;
import javafx.scene.input.MouseButton;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;

/** Library module: grid of all photos with rating / flag / name filters and sorting. */
public final class LibraryView extends BorderPane {
    private final CatalogModel catalog;
    private final FlowPane grid = new FlowPane(10, 10);
    private final ComboBox<String> rating = new ComboBox<>();
    private final ComboBox<String> flag = new ComboBox<>();
    private final ComboBox<String> sort = new ComboBox<>();
    private final TextField search = new TextField();
    private final Label count = new Label();
    private final java.util.function.Consumer<PhotoModel> onOpen;

    public LibraryView(CatalogModel catalog, Runnable onImport, java.util.function.Consumer<PhotoModel> onOpen) {
        this.catalog = catalog;
        this.onOpen = onOpen;
        setStyle("-fx-background-color: " + Theme.rgb(Theme.BACKGROUND) + ";");
        HBox bar = new HBox(8);
        bar.setAlignment(Pos.CENTER_LEFT);
        bar.setPadding(new Insets(8, 12, 8, 12));
        bar.setStyle("-fx-background-color: " + Theme.rgb(Theme.CHROME) + ";");
        Button imp = new Button("+ Import");
        imp.setOnAction(e -> onImport.run());
        rating.getItems().addAll("Any rating", "★ and up", "★★ and up", "★★★ and up", "★★★★ and up", "★★★★★ only");
        rating.getSelectionModel().selectFirst();
        flag.getItems().addAll("Any flag", "Picked", "Rejected", "Unflagged");
        flag.getSelectionModel().selectFirst();
        sort.getItems().addAll("Import order", "Name", "Rating (high first)");
        sort.getSelectionModel().selectFirst();
        search.setPromptText("Search by name");
        search.setPrefWidth(180);
        Region sp = new Region();
        HBox.setHgrow(sp, Priority.ALWAYS);
        count.setStyle("-fx-text-fill: " + Theme.rgb(Theme.TEXT_MUTED) + ";");
        bar.getChildren().addAll(imp, rating, flag, sort, search, sp, count);
        setTop(bar);
        grid.setPadding(new Insets(14));
        ScrollPane sc = new ScrollPane(grid);
        sc.setFitToWidth(true);
        sc.setStyle("-fx-background: " + Theme.rgb(Theme.BACKGROUND) + "; -fx-background-color: " + Theme.rgb(Theme.BACKGROUND) + ";");
        setCenter(sc);
        Runnable r = this::rebuild;
        rating.setOnAction(e -> r.run());
        flag.setOnAction(e -> r.run());
        sort.setOnAction(e -> r.run());
        search.textProperty().addListener((o, a, b) -> r.run());
        catalog.photos().addListener((ListChangeListener<PhotoModel>) c -> r.run());
        rebuild();
    }

    private void rebuild() {
        grid.getChildren().clear();
        int minRating = rating.getSelectionModel().getSelectedIndex();
        boolean only5 = minRating == 5;
        String q = search.getText() == null ? "" : search.getText().trim().toLowerCase();
        List<PhotoModel> list = catalog.photos().stream().filter(p -> {
            int r = p.ratingProperty().get();
            if (only5 ? r != 5 : r < minRating) {
                return false;
            }
            int f = flag.getSelectionModel().getSelectedIndex();
            if (f == 1 && p.flagProperty().get() != 1 || f == 2 && p.flagProperty().get() != -1 || f == 3 && p.flagProperty().get() != 0) {
                return false;
            }
            return q.isEmpty() || p.nameProperty().get().toLowerCase().contains(q);
        }).sorted((a, b) -> switch (sort.getSelectionModel().getSelectedIndex()) {
            case 1 -> a.nameProperty().get().compareToIgnoreCase(b.nameProperty().get());
            case 2 -> Integer.compare(b.ratingProperty().get(), a.ratingProperty().get());
            default -> 0;
        }).toList();
        for (PhotoModel p : list) {
            PhotoCell cell = new PhotoCell(p, catalog, 190, true);
            cell.setOnMouseClicked(e -> {
                if (e.getButton() == MouseButton.PRIMARY) {
                    catalog.activeProperty().set(p);
                    if (e.getClickCount() == 2) {
                        onOpen.accept(p);
                    }
                }
            });
            grid.getChildren().add(cell);
        }
        count.setText(list.size() + " of " + catalog.photos().size() + " photos");
        if (catalog.photos().isEmpty()) {
            Label empty = new Label("Drop images here or use Import");
            empty.setStyle("-fx-text-fill: " + Theme.rgb(Theme.TEXT_MUTED) + "; -fx-font-size: 15px;");
            grid.getChildren().add(empty);
        }
    }
}
