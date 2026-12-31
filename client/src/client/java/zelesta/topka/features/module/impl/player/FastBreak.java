package zelesta.topka.features.module.impl.player;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.block.BlockState;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.VertexConsumerProvider.Immediate;
import net.minecraft.client.util.BufferAllocator;
import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.enchantment.Enchantments;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffectUtil;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.item.ItemStack;
import net.minecraft.network.packet.c2s.play.PlayerActionC2SPacket;
import net.minecraft.network.packet.c2s.play.PlayerActionC2SPacket.Action;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.tag.FluidTags;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;
import zelesta.topka.features.module.api.Category;
import zelesta.topka.features.module.api.Module;
import zelesta.topka.features.module.api.ModuleInfo;
import zelesta.topka.features.module.api.settings.impl.BooleanSetting;
import zelesta.topka.features.module.api.settings.impl.ModeSetting;
import zelesta.topka.features.module.api.settings.impl.SliderSetting;
import zelesta.topka.features.module.impl.render.EntityEsp;
import zelesta.topka.other.manager.event_impl.EventRender3D;
import zelesta.topka.other.manager.event_impl.EventTick;
import zelesta.topka.other.manager.event_impl.WorldLoadEvent;
import zelesta.topka.other.manager.events.orbit.EventHandler;
import zelesta.topka.other.utils.colors.ColorUtil;
import zelesta.topka.other.utils.math.InvUtil;
import zelesta.topka.other.utils.other.Instance;

@ModuleInfo(
    name = "Fast Break",
    category = Category.PLAYER,
    desc = "Speeds up block breaking"
)
@Environment(EnvType.CLIENT)
public class FastBreak extends Module {
    private static final int FINISH_TIMEOUT_TICKS = 6;
    private static final int MAX_RETRIES = 3;
    private final ModeSetting mode = new ModeSetting(this, "Mode", "Damage", "Packet", "Double", "Instant");
    private final SliderSetting threshold = new SliderSetting(this, "Threshold", 0.3F, 0.05F, 0.9F, 0.05F)
        .setVisible(() -> this.mode.is("Damage"));
    private final SliderSetting multiplier = new SliderSetting(this, "Multiplier", 1.0F, 1.0F, 5.0F, 1.0F)
        .setVisible(() -> this.mode.is("Damage"));
    private final BooleanSetting haste = new BooleanSetting(this, "Haste", false).setVisible(() -> this.mode.is("Damage"));
    private final ModeSetting hasteWhen = new ModeSetting(this, "Haste when", "Always", "Air", "Water")
        .setVisible(() -> this.mode.is("Damage"));
    private final SliderSetting breakAt = new SliderSetting(this, "Break at", 1.0F, 0.7F, 1.0F, 0.05F)
        .setVisible(() -> !this.mode.is("Damage"));
    private final BooleanSetting render = new BooleanSetting(this, "Render", true).setVisible(() -> !this.mode.is("Damage"));
    private final BufferAllocator bufferAllocator = new BufferAllocator(4096);
    private boolean hasteApplied;
    private BreakTarget breakTarget;
    private BreakTarget secondaryTarget;
    private BreakTarget finishingTarget;
    private int finishTicks;
    private int toolSlot = -1;
    private int previousSlot = -1;

    public static FastBreak get() {
        return Instance.get(FastBreak.class);
    }

    @Override
    public void onDisable() {
        if (this.hasteApplied && mc.player != null) {
            mc.player.removeStatusEffect(StatusEffects.HASTE);
            this.hasteApplied = false;
        }

        this.abortMining();
        super.onDisable();
    }

    @EventHandler
    public void onWorldLoad(WorldLoadEvent event) {
        this.hasteApplied = false;
        this.clearTargets();
        this.previousSlot = -1;
    }

    public boolean mine(BlockPos pos, Direction direction, boolean flag2) {
        if (!this.isEnabled()
            || this.mode.is("Damage")
            || mc.player == null
            || mc.world == null
            || mc.interactionManager == null
            || mc.player.getAbilities().creativeMode
            || !this.canMine(pos)) {
            return false;
        } else if (!isTargeting(this.breakTarget, pos) && !isTargeting(this.secondaryTarget, pos)) {
            boolean flag3 = this.breakTarget != null && !mc.world.getBlockState(this.breakTarget.blockPos).isAir();
            if (flag3 && !flag2) {
                return true;
            } else {
                if (flag3) {
                    if (this.mode.is("Double") && this.secondaryTarget == null) {
                        this.sendAction(Action.STOP_DESTROY_BLOCK, this.breakTarget);
                        this.secondaryTarget = this.breakTarget;
                    } else {
                        this.sendAction(Action.ABORT_DESTROY_BLOCK, this.breakTarget);
                    }
                }

                this.breakTarget = new BreakTarget(pos.toImmutable(), direction);
                this.startBreaking(this.breakTarget);
                return true;
            }
        } else {
            return true;
        }
    }

    @EventHandler
    public void onTick(EventTick event) {
        if (mc.player != null && mc.world != null && mc.interactionManager != null && mc.player.networkHandler != null) {
            this.updateHaste();
            if (this.mode.is("Damage")) {
                this.abortMining();
                this.tickDamageMode();
            } else if (mc.player.isAlive() && !mc.player.getAbilities().creativeMode) {
                this.tickPacketMining();
            } else {
                this.abortMining();
            }
        }
    }

    private void tickDamageMode() {
        Direction direction = mc.crosshairTarget instanceof BlockHitResult blockHitResult ? blockHitResult.getSide() : Direction.UP;
        BlockPos currentBreakingPos = mc.interactionManager.currentBreakingPos;
        float currentBreakingProgress = mc.interactionManager.currentBreakingProgress;
        if (currentBreakingPos != null && currentBreakingProgress > 0.0F && currentBreakingProgress <= this.threshold.getValue() && this.multiplier.getValue() > 1.0F) {
            for (int i = 1; i < this.multiplier.getValue().intValue(); i++) {
                mc.interactionManager.updateBlockBreakingProgress(currentBreakingPos, direction);
            }
        }

        if (currentBreakingPos != null && mc.interactionManager.currentBreakingProgress > this.threshold.getValue()) {
            mc.player.networkHandler.sendPacket(new PlayerActionC2SPacket(Action.STOP_DESTROY_BLOCK, currentBreakingPos, direction));
            mc.interactionManager.currentBreakingProgress = 0.0F;
        }
    }

    private void tickPacketMining() {
        if (mc.interactionManager.isBreakingBlock()) {
            this.breakTarget = null;
        }

        if (this.breakTarget != null && !mc.player.canInteractWithBlockAt(this.breakTarget.blockPos, 1.0)) {
            this.breakTarget = null;
        }

        this.updateProgress(this.breakTarget);
        this.updateProgress(this.secondaryTarget);
        if (this.finishingTarget != null) {
            this.tickFinishing();
        } else {
            if (this.secondaryTarget != null && mc.world.getBlockState(this.secondaryTarget.blockPos).isAir()) {
                this.secondaryTarget = null;
            }

            if (this.breakTarget != null && !this.mode.is("Instant") && mc.world.getBlockState(this.breakTarget.blockPos).isAir()) {
                this.breakTarget = null;
            }

            if (!mc.player.isUsingItem()) {
                if (this.secondaryTarget != null && this.secondaryTarget.progress >= 1.0F) {
                    this.startFinishing(this.secondaryTarget);
                } else if (this.breakTarget != null
                    && this.breakTarget.progress >= this.breakAt.getValue()
                    && mc.player.canInteractWithBlockAt(this.breakTarget.blockPos, 0.0)) {
                    this.startFinishing(this.breakTarget);
                    this.sendAction(Action.STOP_DESTROY_BLOCK, this.breakTarget);
                    mc.player.swingHand(Hand.MAIN_HAND);
                }
            }
        }
    }

    private void updateProgress(BreakTarget helper) {
        if (helper != null) {
            helper.ticks++;
            helper.previousProgress = helper.progress;
            BlockState blockState = mc.world.getBlockState(helper.blockPos);
            helper.progress = blockState.isAir()
                ? 0.0F
                : Math.min(1.0F, this.breakingDelta(blockState, helper.blockPos, this.findBestToolSlot(blockState, helper.blockPos)) * helper.ticks);
        }
    }

    private void startFinishing(BreakTarget finishingTarget) {
        BlockState blockState = mc.world.getBlockState(finishingTarget.blockPos);
        int bestToolSlot = this.findBestToolSlot(blockState, finishingTarget.blockPos);
        int selectedSlot = mc.player.getInventory().getSelectedSlot();
        if (bestToolSlot != selectedSlot) {
            this.previousSlot = selectedSlot;
            this.toolSlot = bestToolSlot;
            this.selectSlot(bestToolSlot);
        }

        this.finishingTarget = finishingTarget;
        this.finishTicks = 0;
    }

    private void tickFinishing() {
        boolean air = mc.world.getBlockState(this.finishingTarget.blockPos).isAir();
        if (air || ++this.finishTicks > FINISH_TIMEOUT_TICKS) {
            BreakTarget finishingTarget = this.finishingTarget;
            this.finishingTarget = null;
            this.restoreSlot();
            if (finishingTarget == this.secondaryTarget) {
                this.secondaryTarget = null;
            } else if (finishingTarget == this.breakTarget) {
                if (air) {
                    finishingTarget.retries = 0;
                    if (!this.mode.is("Instant")) {
                        this.breakTarget = null;
                    }
                } else if (++finishingTarget.retries < MAX_RETRIES) {
                    this.startBreaking(finishingTarget);
                } else {
                    this.breakTarget = null;
                }
            }
        }
    }

    private void startBreaking(BreakTarget helper) {
        helper.ticks = 0;
        helper.progress = 0.0F;
        helper.previousProgress = 0.0F;
        this.sendAction(Action.START_DESTROY_BLOCK, helper);
        mc.player.swingHand(Hand.MAIN_HAND);
    }

    private void sendAction(Action action, BreakTarget helper) {
        InvUtil.sendSequencedPacket(sequence -> new PlayerActionC2SPacket(action, helper.blockPos, helper.direction, sequence));
    }

    private void abortMining() {
        if (mc.player != null && mc.world != null && mc.interactionManager != null) {
            this.restoreSlot();
            if (this.breakTarget != null && !mc.world.getBlockState(this.breakTarget.blockPos).isAir()) {
                this.sendAction(Action.ABORT_DESTROY_BLOCK, this.breakTarget);
            }
        }

        this.clearTargets();
    }

    private void clearTargets() {
        this.breakTarget = null;
        this.secondaryTarget = null;
        this.finishingTarget = null;
        this.finishTicks = 0;
    }

    private void selectSlot(int slot) {
        mc.player.getInventory().setSelectedSlot(slot);
        mc.interactionManager.syncSelectedSlot();
    }

    private void restoreSlot() {
        if (this.previousSlot != -1 && mc.player.getInventory().getSelectedSlot() == this.toolSlot) {
            this.selectSlot(this.previousSlot);
        }

        this.previousSlot = -1;
    }

    private boolean canMine(BlockPos pos) {
        BlockState blockState = mc.world.getBlockState(pos);
        return !blockState.isAir()
            && blockState.getHardness(mc.world, pos) >= 0.0F
            && mc.player.canInteractWithBlockAt(pos, 0.0)
            && !mc.player.isBlockBreakingRestricted(mc.world, pos, mc.interactionManager.getCurrentGameMode());
    }

    private static boolean isTargeting(BreakTarget helper, BlockPos o) {
        return helper != null && helper.blockPos.equals(o);
    }

    private int findBestToolSlot(BlockState state, BlockPos pos) {
        int selectedSlot = mc.player.getInventory().getSelectedSlot();
        float f = this.breakingDelta(state, pos, selectedSlot);

        for (int i = 0; i < 9; i++) {
            float f2 = this.breakingDelta(state, pos, i);
            if (f2 > f) {
                selectedSlot = i;
                f = f2;
            }
        }

        return selectedSlot;
    }

    private float breakingDelta(BlockState state, BlockPos pos, int i) {
        float hardness = state.getHardness(mc.world, pos);
        if (hardness < 0.0F) {
            return 0.0F;
        } else if (hardness == 0.0F) {
            return 1.0F;
        } else {
            ItemStack stack = mc.player.getInventory().getStack(i);
            float miningSpeedMultiplier = stack.getMiningSpeedMultiplier(state);
            if (miningSpeedMultiplier > 1.0F) {
                int i2 = mc.world
                    .getRegistryManager()
                    .getOrThrow(RegistryKeys.ENCHANTMENT)
                    .getEntry(Enchantments.EFFICIENCY.getValue())
                    .map(enchantment -> EnchantmentHelper.getLevel(enchantment, stack))
                    .orElse(0);
                if (i2 > 0) {
                    miningSpeedMultiplier += i2 * i2 + 1;
                }
            }

            if (StatusEffectUtil.hasHaste(mc.player)) {
                miningSpeedMultiplier *= 1.0F + (StatusEffectUtil.getHasteAmplifier(mc.player) + 1) * 0.2F;
            }

            StatusEffectInstance statusEffect = mc.player.getStatusEffect(StatusEffects.MINING_FATIGUE);
            if (statusEffect != null) {
                miningSpeedMultiplier *= switch (statusEffect.getAmplifier()) {
                    case 0 -> 0.3F;
                    case 1 -> 0.09F;
                    case 2 -> 0.0027F;
                    default -> 8.1E-4F;
                };
            }

            miningSpeedMultiplier *= (float)mc.player.getAttributeValue(EntityAttributes.BLOCK_BREAK_SPEED);
            if (mc.player.isSubmergedIn(FluidTags.WATER)) {
                miningSpeedMultiplier *= (float)mc.player.getAttributeValue(EntityAttributes.SUBMERGED_MINING_SPEED);
            }

            if (!mc.player.isOnGround()) {
                miningSpeedMultiplier /= 5.0F;
            }

            boolean flag2 = !state.isToolRequired() || stack.isSuitableFor(state);
            return miningSpeedMultiplier / hardness / (flag2 ? 30.0F : 100.0F);
        }
    }

    @EventHandler
    public void onRender(EventRender3D event) {
        if (this.render.getValue() && mc.world != null && (this.breakTarget != null || this.secondaryTarget != null)) {
            this.renderTarget(event, this.breakTarget);
            this.renderTarget(event, this.secondaryTarget);
        }
    }

    private void renderTarget(EventRender3D event, BreakTarget helper) {
        if (helper != null && !mc.world.getBlockState(helper.blockPos).isAir()) {
            Vec3d vec = Vec3d.ofCenter(helper.blockPos).subtract(mc.gameRenderer.getCamera().getCameraPos());
            double d = 0.5 * MathHelper.lerp(event.getTickDelta(), helper.previousProgress, helper.progress);
            Immediate immediate = VertexConsumerProvider.immediate(this.bufferAllocator);
            Matrix4f positionMatrix = event.getMatrixStack().peek().getPositionMatrix();
            int clientColor = ColorUtil.getClientColor1(1);
            int[] ints = new int[]{clientColor, clientColor, clientColor, clientColor};
            EntityEsp.drawBoxFill(
                immediate.getBuffer(EntityEsp.BOX_FILL_LAYER),
                positionMatrix,
                vec.x - d,
                vec.y - d,
                vec.z - d,
                vec.x + d,
                vec.y + d,
                vec.z + d,
                ints,
                60
            );
            immediate.draw(EntityEsp.BOX_FILL_LAYER);
            EntityEsp.drawBoxOutline(
                immediate.getBuffer(EntityEsp.BOX_LINE_LAYER),
                positionMatrix,
                vec.x - 0.5,
                vec.y - 0.5,
                vec.z - 0.5,
                vec.x + 0.5,
                vec.y + 0.5,
                vec.z + 0.5,
                ints,
                255,
                1000000.0,
                0.0
            );
            immediate.draw(EntityEsp.BOX_LINE_LAYER);
        }
    }

    private void updateHaste() {
        boolean flag3 = switch (this.hasteWhen.getValue()) {
            case "Air" -> !mc.player.isOnGround();
            case "Water" -> mc.player.isTouchingWater() || mc.player.isInLava();
            default -> true;
        };
        if (this.haste.getValue() && this.mode.is("Damage") && flag3) {
            if (!mc.player.hasStatusEffect(StatusEffects.HASTE)) {
                mc.player.addStatusEffect(new StatusEffectInstance(StatusEffects.HASTE, 40, 0, true, false, false));
                this.hasteApplied = true;
            }
        } else if (this.hasteApplied) {
            mc.player.removeStatusEffect(StatusEffects.HASTE);
            this.hasteApplied = false;
        }
    }

    @Environment(EnvType.CLIENT)
    private static final class BreakTarget {
        private final BlockPos blockPos;
        private final Direction direction;
        private int ticks;
        private int retries;
        private float progress;
        private float previousProgress;

        private BreakTarget(BlockPos blockPos, Direction direction) {
            this.blockPos = blockPos;
            this.direction = direction;
        }
    }
}
