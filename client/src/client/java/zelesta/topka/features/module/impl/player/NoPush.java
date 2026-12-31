package zelesta.topka.features.module.impl.player;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.BubbleColumnBlock;
import net.minecraft.util.math.BlockPos;
import zelesta.topka.features.module.api.Category;
import zelesta.topka.features.module.api.Module;
import zelesta.topka.features.module.api.ModuleInfo;
import zelesta.topka.features.module.api.settings.impl.BooleanSetting;
import zelesta.topka.other.manager.event_impl.MotionEvent;
import zelesta.topka.other.manager.events.orbit.EventHandler;
import zelesta.topka.other.utils.other.Instance;

@ModuleInfo(
    name = "No Push",
    desc = "Stops knockback from pushes",
    category = Category.PLAYER
)
@Environment(EnvType.CLIENT)
public class NoPush extends Module {
    public BooleanSetting block = new BooleanSetting(this, "Blocks", true);
    public BooleanSetting entity = new BooleanSetting(this, "Entities", true);
    public BooleanSetting xyiOblamova = new BooleanSetting(this, "Water [bubbles]", false);
    public BooleanSetting water = new BooleanSetting(this, "Water current", false);
    public BooleanSetting lava = new BooleanSetting(this, "Lava current", false);
    public BooleanSetting worldBorder = new BooleanSetting(this, "World border", false);
    public BooleanSetting powderSnow = new BooleanSetting(this, "Powder snow", true);
    public BooleanSetting berries = new BooleanSetting(this, "Berries", true);

    public static NoPush get() {
        return Instance.get(NoPush.class);
    }

    @EventHandler
    public void onEvent(MotionEvent event) {
        if (mc.player != null && mc.world != null && mc.player.isTouchingWater() && this.xyiOblamova.getValue()) {
            BlockPos blockPos = mc.player.getBlockPos();
            BlockState blockState = mc.world.getBlockState(blockPos);
            boolean flag = blockState.getBlock() == Blocks.BUBBLE_COLUMN && !blockState.get(BubbleColumnBlock.DRAG);
            if (flag) {
                mc.player.setVelocity(mc.player.getVelocity().x, 0.0, mc.player.getVelocity().z);
                boolean pressed = mc.options.sneakKey.isPressed();
                boolean isPressed = mc.options.jumpKey.isPressed();
                float y = 0.6F;
                if (pressed) {
                    mc.player.setVelocity(mc.player.getVelocity().x, -y, mc.player.getVelocity().z);
                } else if (isPressed) {
                    mc.player.setVelocity(mc.player.getVelocity().x, y, mc.player.getVelocity().z);
                }
            }
        }
    }
}
