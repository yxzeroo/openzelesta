package zelesta.topka.features.module.impl.combat;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.Box;
import zelesta.engine.Client;
import zelesta.topka.features.module.api.Category;
import zelesta.topka.features.module.api.Module;
import zelesta.topka.features.module.api.ModuleInfo;
import zelesta.topka.features.module.api.settings.impl.BooleanSetting;
import zelesta.topka.features.module.api.settings.impl.SliderSetting;
import zelesta.topka.other.utils.other.Instance;

@ModuleInfo(
    name = "HitBox Expander",
    desc = "Expands target hitboxes",
    category = Category.COMBAT
)
@Environment(EnvType.CLIENT)
public class HitBoxExpander extends Module {
    public final SliderSetting expandXZ = new SliderSetting(this, "Expand XZ", 0.2F, 0.0F, 3.0F, 0.05F);
    public final SliderSetting expandY = new SliderSetting(this, "Expand Y", 0.0F, 0.0F, 3.0F, 0.05F);
    public final BooleanSetting ignoreFriends = new BooleanSetting(this, "Ignore friends", true);

    public static HitBoxExpander get() {
        return Instance.get(HitBoxExpander.class);
    }

    public Box expand(LivingEntity entity, Box box) {
        if (mc.player != null && entity == mc.player) {
            return box;
        } else if (this.expandXZ.getValue() <= 0.0F && this.expandY.getValue() <= 0.0F) {
            return box;
        } else if (this.ignoreFriends.getValue()
            && entity instanceof PlayerEntity player
            && Client.get().friendManager().isFriend(player.getNameForScoreboard())) {
            return box;
        } else {
            double x = this.expandXZ.getValue().floatValue() * 0.5;
            double y = this.expandY.getValue().floatValue() * 0.5;
            return box.expand(x, y, x);
        }
    }
}
