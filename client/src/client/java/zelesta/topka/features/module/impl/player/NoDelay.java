package zelesta.topka.features.module.impl.player;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.item.BlockItem;
import net.minecraft.item.GlassBottleItem;
import net.minecraft.item.Item;
import net.minecraft.item.Items;
import zelesta.topka.features.module.api.Category;
import zelesta.topka.features.module.api.Module;
import zelesta.topka.features.module.api.ModuleInfo;
import zelesta.topka.features.module.api.settings.impl.BooleanSetting;
import zelesta.topka.other.utils.other.Instance;

@ModuleInfo(
    name = "No Delay",
    category = Category.PLAYER,
    desc = "Removes action delays"
)
@Environment(EnvType.CLIENT)
public class NoDelay extends Module {
    public final BooleanSetting jump = new BooleanSetting(this, "Jump", true);
    private final BooleanSetting xpBottle = new BooleanSetting(this, "XP bottle", true);
    public final BooleanSetting attack = new BooleanSetting(this, "Attack", false);
    public final BooleanSetting blockBreak = new BooleanSetting(this, "Block break", true);
    private final BooleanSetting crystal = new BooleanSetting(this, "Crystal", false);
    private final BooleanSetting blockPlace = new BooleanSetting(this, "Block place", false);
    private final BooleanSetting bottles = new BooleanSetting(this, "Bottles", false);
    private final BooleanSetting rightClick = new BooleanSetting(this, "Right click", false);

    public static NoDelay get() {
        return Instance.get(NoDelay.class);
    }

    public boolean skipsUseDelay(ClientPlayerEntity player) {
        return this.isEnabled()
            && (this.rightClick.getValue() || this.isDelayRemoved(player.getMainHandStack().getItem()) || this.isDelayRemoved(player.getOffHandStack().getItem()));
    }

    private boolean isDelayRemoved(Item item) {
        return item == Items.EXPERIENCE_BOTTLE && this.xpBottle.getValue()
            || item == Items.END_CRYSTAL && this.crystal.getValue()
            || item instanceof BlockItem && this.blockPlace.getValue()
            || item instanceof GlassBottleItem && this.bottles.getValue();
    }
}
