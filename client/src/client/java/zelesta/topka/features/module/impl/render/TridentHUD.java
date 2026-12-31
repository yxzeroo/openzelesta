package zelesta.topka.features.module.impl.render;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.item.ItemStack;
import net.minecraft.item.TridentItem;
import net.minecraft.util.math.MathHelper;
import zelesta.engine.Client;
import zelesta.topka.features.module.api.Category;
import zelesta.topka.features.module.api.Module;
import zelesta.topka.features.module.api.ModuleInfo;
import zelesta.topka.features.module.api.settings.impl.ColorSetting;
import zelesta.topka.features.module.api.settings.impl.SliderSetting;
import zelesta.topka.other.manager.event_impl.EventDisplayOverlay;
import zelesta.topka.other.manager.events.orbit.EventHandler;
import zelesta.topka.other.utils.other.Instance;
import zelesta.topka.other.utils.render.font.Fonts;

@ModuleInfo(
    name = "Trident HUD",
    category = Category.RENDER,
    desc = "Trident charge HUD"
)
@Environment(EnvType.CLIENT)
public class TridentHUD extends Module {
    private final ColorSetting readyColor = new ColorSetting(this, "Ready color", -12779716);
    private final ColorSetting chargingColor = new ColorSetting(this, "Charging color", -196);
    private final SliderSetting offsetY = new SliderSetting(this, "Offset Y", 20.0F, -300.0F, 300.0F, 1.0F);
    private final SliderSetting fontSize = new SliderSetting(this, "Font size", 10.0F, 5.0F, 20.0F, 0.5F);
    private static final int FULL_CHARGE_TICKS = 15;

    public static TridentHUD get() {
        return Instance.get(TridentHUD.class);
    }

    @EventHandler
    public void onDisplay(EventDisplayOverlay event) {
        if (mc.player != null && mc.world != null) {
            ItemStack mainHandStack = mc.player.getMainHandStack();
            if (mainHandStack.getItem() instanceof TridentItem) {
                if (mc.player.isUsingItem()) {
                    float f = MathHelper.clamp(mc.player.getItemUseTime() / 15.0F, 0.0F, 1.0F);
                    float f2 = f * 100.0F;
                    boolean flag = f2 >= 100.0F;
                    String text = String.format("Trident [%.0f%%]", f2);
                    int i = flag ? this.readyColor.getValue() : this.chargingColor.getValue();
                    float fontSize = this.fontSize.getValue();
                    float width = Fonts.sf_bold.getWidth(text, fontSize);
                    float f4 = mc.getWindow().getScaledWidth() / 2.0F - width / 2.0F;
                    float f5 = mc.getWindow().getScaledHeight() / 2.0F - this.offsetY.getValue();
                    Client.get().render2D().flushAll();
                    Fonts.sf_bold.draw(text, f4, f5, fontSize, i);
                }
            }
        }
    }
}
