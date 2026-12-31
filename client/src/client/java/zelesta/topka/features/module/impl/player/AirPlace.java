package zelesta.topka.features.module.impl.player;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.item.BlockItem;
import net.minecraft.item.ItemStack;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult.Type;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;
import zelesta.topka.features.module.api.Category;
import zelesta.topka.features.module.api.Module;
import zelesta.topka.features.module.api.ModuleInfo;
import zelesta.topka.features.module.api.settings.impl.SliderSetting;
import zelesta.topka.other.manager.event_impl.EventUpdate;
import zelesta.topka.other.manager.events.orbit.EventHandler;
import zelesta.topka.other.utils.other.Instance;
import zelesta.topka.other.utils.player.PlacementUtil;
import zelesta.topka.other.utils.player.TargetPlaceUtil;

@ModuleInfo(
    name = "Air Place",
    desc = "Place blocks mid-air",
    category = Category.PLAYER
)
@Environment(EnvType.CLIENT)
public class AirPlace extends Module {
    private final SliderSetting range = new SliderSetting(this, "Range", 4.5F, 1.0F, 6.0F, 0.1F);
    private boolean wasUsePressed;

    public static AirPlace get() {
        return Instance.get(AirPlace.class);
    }

    @Override
    public void onDisable() {
        super.onDisable();
        this.wasUsePressed = false;
    }

    @EventHandler
    public void onUpdate(EventUpdate event) {
        if (mc.player != null && mc.world != null && mc.interactionManager != null) {
            boolean pressed = mc.options.useKey.isPressed();
            boolean flag2 = pressed && !this.wasUsePressed;
            this.wasUsePressed = pressed;
            if (flag2) {
                ItemStack mainHandStack = mc.player.getMainHandStack();
                if (mainHandStack.getItem() instanceof BlockItem) {
                    if (mc.crosshairTarget == null || mc.crosshairTarget.getType() != Type.BLOCK) {
                        Vec3d eyePos = mc.player.getEyePos();
                        Vec3d rotationVec = mc.player.getRotationVec(1.0F);
                        Vec3d pos = eyePos.add(rotationVec.multiply(this.range.getValue().floatValue()));
                        BlockPos blockPos = BlockPos.ofFloored(pos);
                        if (!mc.world.getBlockState(blockPos).isReplaceable()) {
                            blockPos = blockPos.offset(Direction.getFacing(rotationVec.x, rotationVec.y, rotationVec.z).getOpposite());
                            if (!mc.world.getBlockState(blockPos).isReplaceable()) {
                                return;
                            }
                        }

                        Direction facing = Direction.getFacing(-rotationVec.x, -rotationVec.y, -rotationVec.z);
                        if (facing == Direction.UP && rotationVec.y > 0.0) {
                            facing = Direction.DOWN;
                        }

                        BlockHitResult blockHitResult = new BlockHitResult(
                            Vec3d.ofCenter(blockPos).add(facing.getOffsetX() * 0.5, facing.getOffsetY() * 0.5, facing.getOffsetZ() * 0.5),
                            facing,
                            blockPos,
                            false
                        );
                        PlacementUtil.aimAt(blockHitResult.getPos());
                        TargetPlaceUtil.place(blockHitResult, mc.player.getInventory().getSelectedSlot(), true);
                    }
                }
            }
        }
    }
}
