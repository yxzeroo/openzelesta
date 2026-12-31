package zelesta.topka.features.module.impl.utils;

import java.io.IOException;
import java.io.PrintStream;
import java.util.ArrayList;
import java.util.List;
import lombok.Getter;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.Icons;
import zelesta.engine.Client;
import zelesta.topka.features.module.api.Category;
import zelesta.topka.features.module.api.Module;
import zelesta.topka.features.module.api.ModuleInfo;

@ModuleInfo(
    name = "Panic",
    desc = "Hides client instantly",
    category = Category.OTHER
)
@Environment(EnvType.CLIENT)
public class Panic extends Module {
    @Getter
    private static boolean panicActive = false;
    private final List<Module> disabledModules = new ArrayList<>();

    @Override
    public void onEnable() {
        super.onEnable();
        panicActive = true;
        Client.get().commandManager().setCommandsEnabled(false);
        this.disabledModules.clear();

        for (Module module : Client.get().moduleManager().values()) {
            if (module != this && module.isEnabled()) {
                this.disabledModules.add(module);
                module.setEnabled(false, false);
            }
        }

        KeyBinding.unpressAll();
        if (mc.currentScreen != null) {
            mc.setScreen(null);
        }

        this.refreshWindowIcon();
    }

    @Override
    public void onDisable() {
        super.onDisable();
        panicActive = false;
        Client.get().commandManager().setCommandsEnabled(true);

        for (Module module : this.disabledModules) {
            if (!module.isEnabled()) {
                module.setEnabled(true, false);
            }
        }

        this.disabledModules.clear();
        this.refreshWindowIcon();
    }

    private void refreshWindowIcon() {
        mc.updateWindowTitle();

        try {
            mc.getWindow().setIcon(mc.getDefaultResourcePack(), Icons.RELEASE);
        } catch (IOException exception) {
            System.err.println("[Zelesta] window icon refresh failed: " + exception.getMessage());
        }
    }
}
