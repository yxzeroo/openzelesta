package zelesta.topka.features.module.impl.movement;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.block.Blocks;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult.Type;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;
import zelesta.topka.features.module.api.Category;
import zelesta.topka.features.module.api.Module;
import zelesta.topka.features.module.api.ModuleInfo;
import zelesta.topka.features.module.api.settings.impl.BooleanSetting;
import zelesta.topka.features.module.api.settings.impl.ModeSetting;
import zelesta.topka.features.module.api.settings.impl.SliderSetting;
import zelesta.topka.other.manager.event_impl.EventUpdate;
import zelesta.topka.other.manager.events.orbit.EventHandler;
import zelesta.topka.other.utils.aura.CombatUtil;
import zelesta.topka.other.utils.other.Instance;
import zelesta.topka.other.utils.player.MoveUtil;

@ModuleInfo(
    name = "NoWeb",
    desc = "Bypasses cobweb slowdown",
    category = Category.MOVEMENT
)
@Environment(EnvType.CLIENT)
public class NoWeb extends Module {
    public final ModeSetting mode = new ModeSetting(this, "Mode", "Grim", "Ignore Web", "Fast", "Forward");
    public final SliderSetting webSpeed = new SliderSetting(this, "Web Speed", 0.4F, 0.1F, 1.2F, 0.02F)
        .setVisible(() -> !this.mode.is("Grim"));
    public final BooleanSetting noBreak = new BooleanSetting(this, "No Break", false).setVisible(() -> this.mode.is("Grim"));
    private boolean breakingWeb;

    @Override
    public void onDisable() {
        super.onDisable();
        this.stopBreaking();
    }

    @EventHandler
    public void onUpdate(EventUpdate event) {
        if (mc.player != null && mc.world != null) {
            boolean flag2 = CombatUtil.isPlayerInWeb() || this.isTouchingCobweb();
            if (!flag2) {
                this.stopBreaking();
            } else {
                if (this.mode.is("Grim")) {
                    if (!this.noBreak.getValue() && mc.interactionManager != null) {
                        this.breakWeb();
                    } else {
                        this.stopBreaking();
                    }
                } else if (this.mode.is("Ignore Web") || this.mode.is("Fast")) {
                    this.stopBreaking();
                    this.moveThroughWeb();
                } else if (this.mode.is("Forward") && mc.options.forwardKey.isPressed()) {
                    this.stopBreaking();
                    MoveUtil.setSpeed(this.webSpeed.getValue().floatValue());
                }
            }
        }
    }

    private boolean isTouchingCobweb() {
        Box boundingBox = mc.player.getBoundingBox();
        int i = (int)Math.floor(boundingBox.minX);
        int i2 = (int)Math.ceil(boundingBox.maxX);
        int i3 = (int)Math.floor(boundingBox.minY);
        int i4 = (int)Math.ceil(boundingBox.maxY);
        int i5 = (int)Math.floor(boundingBox.minZ);
        int i6 = (int)Math.ceil(boundingBox.maxZ);

        for (int j = i; j < i2; j++) {
            for (int k = i3; k < i4; k++) {
                for (int l = i5; l < i6; l++) {
                    if (mc.world.getBlockState(new BlockPos(j, k, l)).isOf(Blocks.COBWEB)) {
                        return true;
                    }
                }
            }
        }

        return false;
    }

    private void moveThroughWeb() {
        double floatValue = this.webSpeed.getValue().floatValue();
        double d = Math.max(0.18, Math.min(1.15, floatValue * 3.8));
        double y = mc.player.getVelocity().y;
        if (mc.options.jumpKey.isPressed()) {
            y = d;
        } else if (mc.options.sneakKey.isPressed()) {
            y = -d;
        }

        if (MoveUtil.isMoving()) {
            MoveUtil.setSpeed(floatValue);
            mc.player.setVelocity(mc.player.getVelocity().x, y, mc.player.getVelocity().z);
        } else {
            mc.player.setVelocity(0.0, y, 0.0);
        }
    }

    public static NoWeb get() {
        return Instance.get(NoWeb.class);
    }

    private void stopBreaking() {
        if (this.breakingWeb && mc.interactionManager != null) {
            mc.interactionManager.cancelBlockBreaking();
        }

        this.breakingWeb = false;
    }

    private void breakWeb() {
        BlockPos blockPos = this.cobwebToBreak();
        if (blockPos == null) {
            this.stopBreaking();
        } else {
            Vec3d vec = mc.player.getEyePos().subtract(Vec3d.ofCenter(blockPos));
            Direction facing = Direction.getFacing(vec.x, vec.y, vec.z);
            this.breakingWeb = true;
            if (mc.interactionManager.updateBlockBreakingProgress(blockPos, facing)) {
                mc.player.swingHand(Hand.MAIN_HAND);
            }
        }
    }

    private BlockPos cobwebToBreak() {
        BlockPos ofFloored = BlockPos.ofFloored(mc.player.getEyePos());
        if (mc.world.getBlockState(ofFloored).isOf(Blocks.COBWEB)) {
            return ofFloored;
        } else {
            if (mc.crosshairTarget instanceof BlockHitResult blockHitResult && blockHitResult.getType() == Type.BLOCK) {
                BlockPos blockPos = blockHitResult.getBlockPos();
                if (mc.world.getBlockState(blockPos).isOf(Blocks.COBWEB) && mc.player.getBoundingBox().expand(0.05).intersects(new Box(blockPos))) {
                    return blockPos;
                }
            }

            return null;
        }
    }
}
