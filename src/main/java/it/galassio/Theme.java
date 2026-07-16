package it.galassio;

import javafx.scene.paint.Color;

public final class Theme {
    public static final Color BACKGROUND = Color.rgb(23, 23, 24);
    public static final Color CHROME = Color.rgb(31, 31, 32);
    public static final Color MENU = Color.rgb(37, 37, 39);
    public static final Color PANEL = Color.rgb(42, 42, 45);
    public static final Color PANEL_RAISED = Color.rgb(53, 53, 57);
    public static final Color VIEWER = Color.rgb(12, 12, 13);
    public static final Color BORDER = Color.rgb(66, 66, 70);
    public static final Color TEXT_PRIMARY = Color.rgb(232, 232, 234);
    public static final Color TEXT_MUTED = Color.rgb(157, 157, 164);
    public static final Color ACCENT = Color.rgb(74, 136, 221);
    public static final String FONT = "Segoe UI";

    private Theme() {
    }

    public static String rgb(Color color) {
        return "rgb(" + channel(color.getRed()) + "," + channel(color.getGreen()) + "," + channel(color.getBlue()) + ")";
    }

    public static String rgba(Color color, double alpha) {
        return "rgba(" + channel(color.getRed()) + "," + channel(color.getGreen()) + "," + channel(color.getBlue()) + "," + alpha + ")";
    }

    private static int channel(double value) {
        return (int) Math.round(value * 255.0);
    }

    public static void styleDialog(javafx.scene.control.Dialog<?> dialog) {
        String css = ".dialog-pane { -fx-background-color: " + rgb(PANEL) + "; }" +
                ".dialog-pane .label { -fx-text-fill: " + rgb(TEXT_PRIMARY) + "; -fx-font-family: '" + FONT + "'; }" +
                ".dialog-pane .header-panel { -fx-background-color: " + rgb(CHROME) + "; }" +
                ".dialog-pane .header-panel .label { -fx-font-size: 14px; -fx-font-weight: bold; }" +
                ".dialog-pane .text-field { -fx-background-color: " + rgb(BACKGROUND) + "; -fx-text-fill: " + rgb(TEXT_PRIMARY) + "; -fx-border-color: " + rgb(BORDER) + "; -fx-padding: 4; -fx-font-family: '" + FONT + "'; }" +
                ".dialog-pane .combo-box-base { -fx-background-color: " + rgb(BACKGROUND) + "; -fx-border-color: " + rgb(BORDER) + "; }" +
                ".dialog-pane .combo-box .list-cell { -fx-background-color: " + rgb(BACKGROUND) + "; -fx-text-fill: " + rgb(TEXT_PRIMARY) + "; -fx-font-family: '" + FONT + "'; }" +
                ".dialog-pane .combo-box .list-cell:hover { -fx-background-color: " + rgb(PANEL_RAISED) + "; }" +
                ".dialog-pane .button-bar .button { -fx-background-color: " + rgb(PANEL_RAISED) + "; -fx-text-fill: " + rgb(TEXT_PRIMARY) + "; -fx-border-width: 0; -fx-padding: 6 12 6 12; -fx-font-family: '" + FONT + "'; }" +
                ".dialog-pane .button-bar .button:hover { -fx-background-color: " + rgb(BORDER) + "; }";
        try {
            String uri = "data:text/css;charset=utf-8," + java.net.URLEncoder.encode(css, "UTF-8").replace("+", "%20");
            dialog.getDialogPane().getStylesheets().add(uri);
        } catch (Exception ignored) {
        }
    }

    public static void applyGlobalCSS(javafx.scene.Scene scene) {
        String css =
                /* Context menus */
                ".context-menu { -fx-background-color: " + rgb(MENU) + "; -fx-border-color: " + rgb(BORDER) + "; -fx-padding: 4 0 4 0; }" +
                ".menu-item { -fx-padding: 4 16 4 16; }" +
                ".menu-item:focused { -fx-background-color: " + rgb(PANEL_RAISED) + "; }" +
                ".menu-item > .label { -fx-text-fill: " + rgb(TEXT_PRIMARY) + "; -fx-font-family: '" + FONT + "'; -fx-font-size: 13px; }" +
                ".menu-item:focused > .label { -fx-text-fill: white; }" +
                ".separator:horizontal .line { -fx-border-color: " + rgb(BORDER) + "; -fx-border-width: 0.5 0 0 0; }" +
                /* Menu bar */
                ".menu-bar { -fx-background-color: transparent; -fx-padding: 0; }" +
                ".menu-bar > .container > .menu-button { -fx-background-color: transparent; -fx-padding: 4 8 4 8; }" +
                ".menu-bar > .container > .menu-button:hover, .menu-bar > .container > .menu-button:showing { -fx-background-color: " + rgb(PANEL_RAISED) + "; }" +
                ".menu-bar > .container > .menu-button > .label { -fx-text-fill: white; -fx-font-family: '" + FONT + "'; -fx-font-size: 13px; }" +
                /* Scrollbars */
                ".scroll-bar { -fx-background-color: " + rgb(BACKGROUND) + "; }" +
                ".scroll-bar .thumb { -fx-background-color: " + rgb(PANEL_RAISED) + "; -fx-background-radius: 4; }" +
                ".scroll-bar .thumb:hover { -fx-background-color: " + rgb(BORDER) + "; }" +
                ".scroll-bar .increment-button, .scroll-bar .decrement-button { -fx-background-color: transparent; -fx-padding: 0; }" +
                ".scroll-bar .increment-arrow, .scroll-bar .decrement-arrow { -fx-shape: \"\"; -fx-padding: 0; }" +
                ".scroll-bar .track { -fx-background-color: transparent; }" +
                /* Text fields */
                ".text-field { -fx-background-color: " + rgb(BACKGROUND) + "; -fx-text-fill: " + rgb(TEXT_PRIMARY) + "; -fx-border-color: " + rgb(BORDER) + "; -fx-padding: 4; -fx-font-family: '" + FONT + "'; }" +
                ".text-field:focused { -fx-border-color: " + rgb(ACCENT) + "; }" +
                /* Tooltips */
                ".tooltip { -fx-background-color: " + rgb(CHROME) + "; -fx-text-fill: " + rgb(TEXT_PRIMARY) + "; -fx-font-family: '" + FONT + "'; -fx-font-size: 11px; -fx-border-color: " + rgb(BORDER) + "; }";
        try {
            String uri = "data:text/css;charset=utf-8," + java.net.URLEncoder.encode(css, "UTF-8").replace("+", "%20");
            scene.getStylesheets().add(uri);
        } catch (Exception ignored) {
        }
    }
}
