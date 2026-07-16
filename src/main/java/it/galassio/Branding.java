package it.galassio;

import java.io.File;
import java.net.URL;
import javafx.scene.image.Image;

public final class Branding {
    private static final String LOGO_RESOURCE = "/Halation Logo.png";
    private static Image logo;

    private Branding() {
    }

    public static Image applicationIcon() {
        return logo();
    }

    private static Image logo() {
        if (logo != null) {
            return logo;
        }
        URL bundledLogo = Branding.class.getResource(LOGO_RESOURCE);
        if (bundledLogo != null) {
            logo = new Image(bundledLogo.toExternalForm());
            return logo;
        }
        File developmentLogo = new File("Logo", "Halation Logo.png");
        if (developmentLogo.isFile()) {
            logo = new Image(developmentLogo.toURI().toString());
        }
        return logo;
    }
}
