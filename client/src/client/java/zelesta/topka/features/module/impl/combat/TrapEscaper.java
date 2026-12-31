package zelesta.topka.features.module.impl.combat;

import java.util.ArrayList;
import java.util.List;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.LeverBlock;
import net.minecraft.entity.Entity;
import net.minecraft.entity.decoration.ArmorStandEntity;
import net.minecraft.entity.decoration.ItemFrameEntity;
import net.minecraft.entity.decoration.painting.PaintingEntity;
import net.minecraft.entity.vehicle.AbstractMinecartEntity;
import net.minecraft.item.BlockItem;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.tag.ItemTags;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Direction.Type;
import net.minecraft.util.math.Vec3d;
import zelesta.topka.features.module.api.Category;
import zelesta.topka.features.module.api.Module;
import zelesta.topka.features.module.api.ModuleInfo;
import zelesta.topka.features.module.api.settings.impl.BooleanSetting;
import zelesta.topka.features.module.api.settings.impl.SliderSetting;
import zelesta.topka.other.manager.event_impl.EventUpdate;
import zelesta.topka.other.manager.events.orbit.EventHandler;
import zelesta.topka.other.utils.aura.ReloadTimer;
import zelesta.topka.other.utils.other.Instance;

@ModuleInfo(
    name = "TrapEscaper",
    desc = "Escapes block traps",
    category = Category.COMBAT
)
@Environment(EnvType.CLIENT)
public class TrapEscaper extends Module {
    public final SliderSetting range = new SliderSetting(this, "Range", 4.5F, 1.0F, 6.0F, 0.1F);
    public final BooleanSetting throughWalls = new BooleanSetting(this, "Through Walls", false);
    public final BooleanSetting returnToSlot = new BooleanSetting(this, "Return To Slot", true);
    public final BooleanSetting breakMinecarts = new BooleanSetting(this, "Break Minecarts", true);
    public final BooleanSetting breakArmorStands = new BooleanSetting(this, "Break ArmorStands", true);
    public final BooleanSetting swordForMinecart = new BooleanSetting(this, "Sword For Minecart", true);
    public final BooleanSetting autoObsidian = new BooleanSetting(this, "Auto Obsidian", false);
    public final SliderSetting delay = new SliderSetting(this, "Delay", 0.0F, 0.0F, 500.0F, 10.0F);
    public final BooleanSetting waterLever = new BooleanSetting(this, "Water Lever", true);
    private final ReloadTimer reloadTimer = new ReloadTimer();
    private int selectedSlot = -1;
    private BlockPos targetPos;

    public static TrapEscaper get() {
        return Instance.get(TrapEscaper.class);
    }

    @Override
    public void onDisable() {
        super.onDisable();
        this.restoreSlot();
        this.targetPos = null;
    }

    @EventHandler
    public void onUpdate(EventUpdate event) {
        if (mc.player != null && mc.world != null && mc.interactionManager != null) {
            if (this.reloadTimer.finished(this.delay.getValue().longValue())) {
                if (this.attackTrappingEntity()) {
                    this.reloadTimer.reset();
                } else if (this.interactWithEscapeBlock()) {
                    this.reloadTimer.reset();
                } else {
                    this.restoreSlot();
                }
            }
        }
    }

    private boolean attackTrappingEntity() {
        double d = this.range.getValue() * this.range.getValue();
        Box expand = mc.player.getBoundingBox().expand(this.range.getValue().floatValue());

        for (Entity otherEntity : mc.world.getOtherEntities(mc.player, expand)) {
            if (!(mc.player.squaredDistanceTo(otherEntity) > d) && (this.throughWalls.getValue() || mc.player.canSee(otherEntity))) {
                boolean flag = otherEntity instanceof AbstractMinecartEntity;
                boolean flag2 = otherEntity instanceof ArmorStandEntity;
                boolean flag3 = otherEntity instanceof ItemFrameEntity || otherEntity instanceof PaintingEntity;
                if (flag && this.breakMinecarts.getValue() || flag2 && this.breakArmorStands.getValue() || flag3) {
                    if (flag && this.swordForMinecart.getValue()) {
                        this.selectSword();
                    }

                    mc.interactionManager.attackEntity(mc.player, otherEntity);
                    mc.player.swingHand(Hand.MAIN_HAND);
                    return true;
                }
            }
        }

        return false;
    }

    private boolean interactWithEscapeBlock() {
        BlockPos blockPos = mc.player.getBlockPos();
        if (this.waterLever.getValue()) {
            for (BlockPos blockPos3 : BlockPos.iterate(blockPos.add(-2, -1, -2), blockPos.add(2, 2, 2))) {
                BlockState blockState = mc.world.getBlockState(blockPos3);
                if (blockState.getBlock() instanceof LeverBlock) {
                    BlockHitResult hitResult = new BlockHitResult(Vec3d.ofCenter(blockPos3), Direction.UP, blockPos3, false);
                    mc.interactionManager.interactBlock(mc.player, Hand.MAIN_HAND, hitResult);
                    mc.player.swingHand(Hand.MAIN_HAND);
                    return true;
                }
            }
        }

        List<BlockPos> pos = new ArrayList<>();
        pos.add(blockPos);
        pos.add(blockPos.up());

        for (Direction direction : Type.HORIZONTAL) {
            pos.add(blockPos.offset(direction));
        }

        for (BlockPos targetPos : pos) {
            BlockState state = mc.world.getBlockState(targetPos);
            if (state.isOf(Blocks.COBWEB)
                || state.isOf(Blocks.ANVIL)
                || state.isOf(Blocks.CHIPPED_ANVIL)
                || state.isOf(Blocks.DAMAGED_ANVIL)) {
                this.selectBestTool(state);
                mc.interactionManager.attackBlock(targetPos, Direction.UP);
                mc.interactionManager.updateBlockBreakingProgress(targetPos, Direction.UP);
                mc.player.swingHand(Hand.MAIN_HAND);
                this.targetPos = targetPos;
                return true;
            }
        }

        if (this.autoObsidian.getValue()) {
            BlockPos blockPos4 = blockPos.up(2);
            if (mc.world.getBlockState(blockPos4).isAir()) {
                int obsidianSlot = this.getObsidianSlot();
                if (obsidianSlot != -1) {
                    this.selectSlot(obsidianSlot);
                    BlockHitResult hitResult2 = new BlockHitResult(Vec3d.ofCenter(blockPos4), Direction.UP, blockPos4, false);
                    mc.interactionManager.interactBlock(mc.player, Hand.MAIN_HAND, hitResult2);
                    mc.player.swingHand(Hand.MAIN_HAND);
                    return true;
                }
            }
        }

        return false;
    }

    private void selectSword() {
        for (int i = 0; i < 9; i++) {
            ItemStack stack = mc.player.getInventory().getStack(i);
            if (stack.isIn(ItemTags.SWORDS)) {
                this.selectSlot(i);
                return;
            }
        }
    }

    private void selectBestTool(BlockState state) {
        int slot = -1;
        float f = 1.0F;

        for (int j = 0; j < 9; j++) {
            ItemStack stack = mc.player.getInventory().getStack(j);
            float miningSpeedMultiplier = stack.getMiningSpeedMultiplier(state);
            if (miningSpeedMultiplier > f) {
                f = miningSpeedMultiplier;
                slot = j;
            }
        }

        if (slot != -1) {
            this.selectSlot(slot);
        }
    }

    private int getObsidianSlot() {
        for (int i = 0; i < 9; i++) {
            ItemStack stack = mc.player.getInventory().getStack(i);
            if (stack.getItem() instanceof BlockItem blockItem
                && (blockItem.getBlock() == Blocks.OBSIDIAN || blockItem.getBlock() == Blocks.CRYING_OBSIDIAN)) {
                return i;
            }
        }

        return -1;
    }

    private void selectSlot(int slot) {
        if (this.selectedSlot == -1) {
            this.selectedSlot = mc.player.getInventory().getSelectedSlot();
        }

        mc.player.getInventory().setSelectedSlot(slot);
        mc.interactionManager.syncSelectedSlot();
    }

    private void restoreSlot() {
        if (this.returnToSlot.getValue() && this.selectedSlot != -1 && mc.player != null) {
            mc.player.getInventory().setSelectedSlot(this.selectedSlot);
            mc.interactionManager.syncSelectedSlot();
        }

        this.selectedSlot = -1;
    }
}
