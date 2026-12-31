package zelesta.topka.features.module.impl.player;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import zelesta.topka.features.module.api.Category;
import zelesta.topka.features.module.api.Module;
import zelesta.topka.features.module.api.ModuleInfo;
import zelesta.topka.features.module.impl.combat.AutoGApple;
import zelesta.topka.other.utils.other.Instance;

@ModuleInfo(
    name = "Multi Task",
    category = Category.PLAYER,
    desc = "Attack and mine while using items"
)
@Environment(EnvType.CLIENT)
public class MultiTask extends Module {
    public static MultiTask get() {
        return Instance.get(MultiTask.class);
    }

    public static boolean active() {
        MultiTask multiTask = get();
        return multiTask != null && multiTask.isEnabled();
    }

    public static boolean keepsAttackInput() {
        return active() && (mc.options.useKey.isPressed() || AutoGApple.get().isUsingGapple());
    }
}
