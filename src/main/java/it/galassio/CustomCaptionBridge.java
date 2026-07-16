package it.galassio;

import java.lang.reflect.Method;
import javafx.scene.Node;
import javafx.stage.Stage;

public final class CustomCaptionBridge {
    private static final String[] CANDIDATES = {
            "net.yetihafen.javafx.customcaption.CustomCaption",
            "net.yetihafen.customcaption.CustomCaption"
    };

    private CustomCaptionBridge() {
    }

    public static boolean isAvailable() {
        for (String className : CANDIDATES) {
            try {
                Class.forName(className);
                return true;
            } catch (ReflectiveOperationException | LinkageError ignored) {
            }
        }
        return false;
    }

    public static boolean apply(Stage stage, Node captionDragRegion) {
        for (String className : CANDIDATES) {
            try {
                Class<?> caption = Class.forName(className);
                Class<?> configurationClass = Class.forName("net.yetihafen.javafx.customcaption.CaptionConfiguration");
                Object configuration = configurationClass.getConstructor().newInstance();
                configurationClass.getMethod("setCaptionHeight", int.class).invoke(configuration, 34);
                configurationClass.getMethod("useControls", boolean.class).invoke(configuration, false);
                configurationClass.getMethod("setCaptionDragRegion", Node.class).invoke(configuration, captionDragRegion);
                Method useForStage = caption.getMethod("useForStage", Stage.class, configurationClass);
                useForStage.invoke(null, stage, configuration);
                return true;
            } catch (ReflectiveOperationException | LinkageError ignored) {
            }
        }
        return false;
    }
}
