package zelesta.topka.other.manager;

import java.io.File;
import java.io.FileReader;
import java.io.FileWriter;
import java.io.IOException;
import java.util.Properties;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import zelesta.topka.other.config.ZelestaPaths;

@Environment(EnvType.CLIENT)
public class GuiManager {
    public static final File themeFile = ZelestaPaths.MODULES.resolve("theme/theme.json").toFile();
    private Theme currentTheme = Theme.NIGHT;

    public void init() {
        try {
            File parentFile = themeFile.getParentFile();
            if (parentFile != null && !parentFile.exists()) {
                parentFile.mkdirs();
            }

            if (!themeFile.exists()) {
                themeFile.createNewFile();
                this.saveSettings();
            } else {
                this.loadSettings();
            }
        } catch (Exception exception) {
            exception.printStackTrace();
        }
    }

    public void setGuiTheme(Theme guiTheme) {
        this.currentTheme = guiTheme;
        this.saveSettings();
    }

    public Theme getCurrentTheme() {
        return this.currentTheme;
    }

    private void saveSettings() {
        try (FileWriter fileWriter = new FileWriter(themeFile)) {
            Properties properties = new Properties();
            properties.setProperty("theme", this.currentTheme.name());
            properties.store(fileWriter, "GUI Settings");
        } catch (IOException exception) {
            exception.printStackTrace();
        }
    }

    private void loadSettings() {
        try (FileReader fileReader = new FileReader(themeFile)) {
            Properties properties = new Properties();
            properties.load(fileReader);
            this.currentTheme = Theme.valueOf(properties.getProperty("theme", Theme.NIGHT.name()));
        } catch (IllegalArgumentException | IOException exception) {
            exception.printStackTrace();
        }
    }
}
