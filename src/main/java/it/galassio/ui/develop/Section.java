package it.galassio.ui.develop;

import it.galassio.Theme;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

/** Collapsible panel section with an optional "reset" action. */
public final class Section extends VBox {
    private final VBox body = new VBox(8);
    private final Label arrow = new Label("▾");
    private boolean open;

    public Section(String title, boolean open, Runnable reset, Node... content) {
        this.open = open;
        setSpacing(0);
        setStyle("-fx-border-color: transparent transparent " + Theme.rgb(Theme.BORDER) + " transparent;");
        arrow.setStyle("-fx-text-fill: " + Theme.rgb(Theme.TEXT_MUTED) + "; -fx-font-size: 11px;");
        arrow.setMinWidth(14);
        Label t = new Label(title.toUpperCase());
        t.setStyle("-fx-font-family: '" + Theme.FONT + "'; -fx-font-size: 11px; -fx-font-weight: 700; -fx-text-fill: "
                + Theme.rgb(Theme.TEXT_PRIMARY) + "; -fx-letter-spacing: 1;");
        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        HBox header = new HBox(4, arrow, t, spacer);
        header.setAlignment(Pos.CENTER_LEFT);
        header.setPadding(new Insets(9, 10, 9, 6));
        header.setStyle("-fx-cursor: hand;");
        if (reset != null) {
            Label r = new Label("Reset");
            r.setStyle("-fx-font-size: 10px; -fx-text-fill: " + Theme.rgb(Theme.TEXT_MUTED) + "; -fx-cursor: hand;");
            r.setOnMouseClicked(e -> {
                reset.run();
                e.consume();
            });
            header.getChildren().add(r);
        }
        header.setOnMouseClicked(e -> toggle());
        body.setPadding(new Insets(2, 12, 14, 12));
        body.getChildren().addAll(content);
        getChildren().add(header);
        apply();
    }

    private void toggle() {
        open = !open;
        apply();
    }

    private void apply() {
        arrow.setText(open ? "▾" : "▸");
        if (open && !getChildren().contains(body)) {
            getChildren().add(body);
        } else if (!open) {
            getChildren().remove(body);
        }
    }
}
