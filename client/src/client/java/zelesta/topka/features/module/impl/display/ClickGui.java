package zelesta.topka.features.module.impl.display;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import zelesta.engine.Client;
import zelesta.topka.features.module.api.Category;
import zelesta.topka.features.module.api.Module;
import zelesta.topka.features.module.api.ModuleInfo;
import zelesta.topka.features.module.api.settings.impl.BooleanSetting;
import zelesta.topka.features.module.api.settings.impl.ModeSetting;
import zelesta.topka.features.module.api.settings.impl.VisualModeSetting;
import zelesta.topka.features.module.impl.render.hats.HitImages;
import zelesta.topka.features.module.impl.utils.Panic;
import zelesta.topka.other.manager.event_impl.EventDisplayOverlay;
import zelesta.topka.other.manager.event_impl.EventKey;
import zelesta.topka.other.manager.events.orbit.EventHandler;
import zelesta.topka.other.screen.ClickGuiScreen;

@ModuleInfo(
    name = "Click Gui",
    category = Category.RENDER,
    key = 344,
    desc = "ClickGUI customization",
    autoEnabled = true,
    allowDisable = false
)
@Environment(EnvType.CLIENT)
public class ClickGui extends Module {
    public ModeSetting layout = new ModeSetting(this, "Layout", "Classic", "Cards");
    public VisualModeSetting effect = new VisualModeSetting(
        this,
        "Effects",
        2,
        new BooleanSetting("Theme background", true),
        new BooleanSetting("Gray background", false),
        new BooleanSetting("Dim the background", true),
        new BooleanSetting("Particles", true)
    );

    @Override
    public void toggle() {
        Panic panic = Client.get().moduleManager().get(Panic.class);
        if (panic == null || !panic.isEnabled() || panic.getKey() == -1) {
            if (mc.currentScreen != Client.get.clickGuiScreen()) {
                mc.setScreen(Client.get.clickGuiScreen());
            }
        }
    }

    @EventHandler
    public void onKey(EventKey event) {
        if (event.getKey() == this.getKey() && mc.currentScreen == null) {
            this.toggle();
        }
    }

    @EventHandler
    public void onDisplay(EventDisplayOverlay event) {
        if (!(mc.currentScreen instanceof ClickGuiScreen) && !mc.options.hudHidden && this.isEnabled()) {
            HitImages.render(
                mc.getWindow().getFramebufferWidth() / 2.0F, mc.getWindow().getFramebufferHeight() / 2.0F, 1.0F, HitImages.hovered()
            );
        }
    }
}
