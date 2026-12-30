package modulepath;

import javafx.application.Platform;
import javafx.scene.Scene;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;
import one.jpro.platform.css.DynamicCSSUtil;

/** Started by ModulePathTest in its own JVM; exits with 0 if the stylesheets were added. */
public class ModulePathApp {

    public static void main(String[] args) {
        Platform.startup(() -> {
            if (!DynamicCSSUtil.class.getModule().isNamed()) {
                System.out.println("jpro-dynamic-css is not on the module path");
                System.exit(2);
            }
            VBox parent = new VBox();
            Scene scene = new Scene(parent);
            Stage stage = new Stage();
            stage.setScene(scene);
            stage.show();
            DynamicCSSUtil.setCssString(parent, ".a {}");
            DynamicCSSUtil.setCssString(scene, ".b {}");
            // bindings settle after the current pulse
            Platform.runLater(() -> Platform.runLater(() -> {
                System.out.println("parent: " + parent.getStylesheets() + ", scene: " + scene.getStylesheets());
                System.exit(parent.getStylesheets().isEmpty() || scene.getStylesheets().isEmpty() ? 1 : 0);
            }));
        });
    }
}
