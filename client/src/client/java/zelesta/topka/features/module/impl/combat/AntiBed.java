package zelesta.topka.features.module.impl.combat;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.block.BedBlock;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.network.packet.c2s.play.HandSwingC2SPacket;
import net.minecraft.network.packet.c2s.play.PlayerActionC2SPacket;
import net.minecraft.network.packet.c2s.play.PlayerActionC2SPacket.Action;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Direction.Type;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import zelesta.topka.features.module.api.Category;
import zelesta.topka.features.module.api.Module;
import zelesta.topka.features.module.api.ModuleInfo;
import zelesta.topka.features.module.api.settings.impl.BooleanSetting;
import zelesta.topka.other.manager.event_impl.EventUpdate;
import zelesta.topka.other.manager.events.orbit.EventHandler;
import zelesta.topka.other.manager.rotation.Rotation;
import zelesta.topka.other.manager.rotation.RotationComponent;
import zelesta.topka.other.utils.math.InvUtil;
import zelesta.topka.other.utils.other.Instance;
import zelesta.topka.other.utils.player.TargetPlaceUtil;

@ModuleInfo(
    name = "Anti Bed",
    desc = "Blocks bed bombing",
    category = Category.COMBAT
)
@Environment(EnvType.CLIENT)
public class AntiBed extends Module {
    private final BooleanSetting stringTop = new BooleanSetting(this, "String top", false);
    private final BooleanSetting stringMiddle = new BooleanSetting(this, "String middle", true);
    private final BooleanSetting stringBottom = new BooleanSetting(this, "String bottom", false);
    private final BooleanSetting onlyInHole = new BooleanSetting(this, "Only in hole", true);
    private boolean wasBed;

    public static AntiBed get() {
        return Instance.get(AntiBed.class);
    }

    @Override
    public void onDisable() {
        super.onDisable();
        this.wasBed = false;
    }

    @EventHandler
    public void onUpdate(EventUpdate event) {
        if (mc.player != null && mc.world != null && mc.interactionManager != null) {
            boolean flag2 = true;

            for (Direction direction : Type.HORIZONTAL) {
                if (mc.world.getBlockState(mc.player.getBlockPos().offset(direction)).isReplaceable()) {
                    flag2 = false;
                    break;
                }
            }

            if (!this.onlyInHole.getValue() || flag2) {
                BlockPos vec = mc.player.getBlockPos().up();
                boolean flag3 = mc.world.getBlockState(vec).getBlock() instanceof BedBlock;
                if (flag3 && !this.wasBed) {
                    this.aimAndRun(vec, () -> this.sendMinePackets(vec));
                    this.wasBed = true;
                } else if (!flag3 && this.wasBed) {
                    this.aimAndRun(vec, () -> this.sendAbortBreak(vec));
                    this.wasBed = false;
                }

                if (this.stringTop.getValue()) {
                    this.placeString(mc.player.getBlockPos().up(2));
                }

                if (this.stringMiddle.getValue()) {
                    this.placeString(mc.player.getBlockPos().up());
                }

                if (this.stringBottom.getValue()) {
                    this.placeString(mc.player.getBlockPos());
                }
            }
        }
    }

    private void aimAndRun(BlockPos vec, Runnable action) {
        Vec3d ofCenter = Vec3d.ofCenter(vec);
        Vec3d vec3 = ofCenter.subtract(mc.player.getEyePos());
        float degrees = (float)Math.toDegrees(Math.atan2(vec3.z, vec3.x)) - 90.0F;
        float pitch = (float)MathHelper.clamp(-Math.toDegrees(Math.atan2(vec3.y, Math.hypot(vec3.x, vec3.z))), -90.0, 90.0);
        RotationComponent.update(new Rotation(MathHelper.wrapDegrees(degrees), pitch), 180.0F, 180.0F, 0, 3);
        action.run();
    }

    private void placeString(BlockPos pos) {
        if (mc.world.getBlockState(pos).getBlock().asItem() != Items.STRING) {
            int stringSlot = this.findStringSlot();
            if (stringSlot != -1) {
                BlockHitResult placementHit = TargetPlaceUtil.buildPlacementHit(pos);
                if (placementHit != null) {
                    TargetPlaceUtil.place(placementHit, stringSlot, true);
                }
            }
        }
    }

    private int findStringSlot() {
        for (int i = 0; i < 9; i++) {
            ItemStack stack = mc.player.getInventory().getStack(i);
            if (!stack.isEmpty() && stack.isOf(Items.STRING)) {
                return i;
            }
        }

        return -1;
    }

    private void sendMinePackets(BlockPos pos) {
        InvUtil.sendSequencedPacket(sequence -> new PlayerActionC2SPacket(Action.START_DESTROY_BLOCK, pos, Direction.UP, sequence));
        InvUtil.sendSequencedPacket(sequence2 -> new PlayerActionC2SPacket(Action.STOP_DESTROY_BLOCK, pos, Direction.UP, sequence2));
    }

    private void sendAbortBreak(BlockPos pos) {
        mc.player.networkHandler.sendPacket(new PlayerActionC2SPacket(Action.ABORT_DESTROY_BLOCK, pos, Direction.UP));
        mc.player.networkHandler.sendPacket(new HandSwingC2SPacket(Hand.MAIN_HAND));
    }
}
