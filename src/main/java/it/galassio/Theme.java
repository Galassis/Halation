package it.galassio;

import javafx.scene.paint.Color;

public final class Theme {
    public static final Color BACKGROUND = Color.rgb(23, 23, 24);
    public static final Color CHROME = Color.rgb(31, 31, 32);
    public static final Color MENU = Color.rgb(37, 37, 39);
    public static final Color PANEL = Color.rgb(42, 42, 42);
    public static final Color PANEL_RAISED = Color.rgb(58, 58, 58);
    public static final Color VIEWER = Color.rgb(12, 12, 13);
    public static final Color BORDER = Color.rgb(58, 58, 58);
    public static final Color TEXT_PRIMARY = Color.rgb(224, 224, 224);
    public static final Color TEXT_MUTED = Color.rgb(150, 150, 150);
    public static final Color ACCENT = Color.rgb(76, 175, 80);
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
                /* Lists */
                ".list-view { -fx-background-color: " + rgb(BACKGROUND) + "; -fx-border-color: " + rgb(BORDER) + "; -fx-control-inner-background: " + rgb(BACKGROUND) + "; }" +
                ".list-cell { -fx-background-color: transparent; -fx-text-fill: " + rgb(TEXT_PRIMARY) + "; -fx-font-family: '" + FONT + "'; -fx-font-size: 12px; }" +
                ".list-cell:filled:hover { -fx-background-color: " + rgb(PANEL_RAISED) + "; }" +
                ".list-cell:filled:selected { -fx-background-color: " + rgb(ACCENT) + "; -fx-text-fill: white; }" +
                /* Buttons, toggles, combos, sliders: same look as the Home screen */
                ".button, .toggle-button { -fx-background-color: " + rgb(PANEL_RAISED) + "; -fx-text-fill: " + rgb(TEXT_PRIMARY) + "; -fx-background-radius: 8; -fx-font-family: '" + FONT + "'; -fx-font-size: 12px; -fx-font-weight: 600; -fx-padding: 6 13 6 13; -fx-cursor: hand; -fx-border-color: transparent; -fx-border-radius: 8; }" +
                ".button:hover, .toggle-button:hover { -fx-background-color: rgb(70,70,70); }" +
                ".button:pressed { -fx-background-color: rgb(50,50,50); }" +
                ".button.primary { -fx-background-color: " + rgb(ACCENT) + "; -fx-text-fill: white; -fx-padding: 9 18 9 18; -fx-font-size: 13px; }" +
                ".button.primary:hover { -fx-background-color: rgb(92,190,96); }" +
                ".toggle-button:selected { -fx-background-color: " + rgb(ACCENT) + "; -fx-text-fill: white; }" +
                ".button:focused, .toggle-button:focused { -fx-background-insets: 0; }" +
                ".combo-box-base { -fx-background-color: rgb(30,30,30); -fx-background-radius: 6; -fx-border-color: " + rgb(BORDER) + "; -fx-border-radius: 6; }" +
                ".combo-box-base:hover { -fx-border-color: " + rgb(ACCENT) + "; }" +
                ".combo-box .list-cell { -fx-text-fill: " + rgb(TEXT_PRIMARY) + "; -fx-background-color: transparent; }" +
                ".combo-box-popup .list-view { -fx-background-color: " + rgb(MENU) + "; -fx-background-radius: 6; }" +
                ".slider .track { -fx-background-color: rgb(70,70,70); -fx-background-radius: 3; -fx-pref-height: 3; -fx-padding: 1; }" +
                ".slider .thumb { -fx-background-color: rgb(235,235,235); -fx-background-radius: 8; -fx-background-insets: 0; -fx-padding: 5; }" +
                ".slider:hover .thumb { -fx-background-color: " + rgb(ACCENT) + "; }" +
                ".text-field { -fx-background-radius: 6; -fx-border-radius: 6; }" +
                ".scroll-pane { -fx-background-color: transparent; }" +
                ".scroll-pane > .viewport { -fx-background-color: transparent; }" +
                ".alert .dialog-pane, .dialog-pane { -fx-background-radius: 10; }" +
                /* Tooltips */
                ".tooltip { -fx-background-color: " + rgb(CHROME) + "; -fx-text-fill: " + rgb(TEXT_PRIMARY) + "; -fx-font-family: '" + FONT + "'; -fx-font-size: 11px; -fx-border-color: " + rgb(BORDER) + "; }";
        try {
            String uri = "data:text/css;charset=utf-8," + java.net.URLEncoder.encode(css, "UTF-8").replace("+", "%20");
            scene.getStylesheets().add(uri);
        } catch (Exception ignored) {
        }
    }
}
