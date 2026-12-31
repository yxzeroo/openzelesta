package zelesta.topka.features.module.impl.combat;

import java.util.Iterator;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.enchantment.Enchantments;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.decoration.ArmorStandEntity;
import net.minecraft.entity.mob.Monster;
import net.minecraft.entity.passive.AnimalEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.network.packet.c2s.play.PlayerInteractItemC2SPacket;
import net.minecraft.network.packet.c2s.play.UpdateSelectedSlotC2SPacket;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec2f;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;
import net.minecraft.world.RaycastContext.FluidHandling;
import net.minecraft.world.RaycastContext.ShapeType;
import zelesta.engine.Client;
import zelesta.engine.PreLaunch;
import zelesta.topka.features.module.api.Category;
import zelesta.topka.features.module.api.Module;
import zelesta.topka.features.module.api.ModuleInfo;
import zelesta.topka.features.module.api.settings.impl.BooleanSetting;
import zelesta.topka.features.module.api.settings.impl.ModeSetting;
import zelesta.topka.features.module.api.settings.impl.MultiBooleanSetting;
import zelesta.topka.features.module.api.settings.impl.SliderSetting;
import zelesta.topka.features.module.impl.combat.aura.rotation.GrimRotation;
import zelesta.topka.other.manager.event_impl.EventTick;
import zelesta.topka.other.manager.event_impl.EventUpdate;
import zelesta.topka.other.manager.event_impl.WorldLoadEvent;
import zelesta.topka.other.manager.events.orbit.EventHandler;
import zelesta.topka.other.manager.rotation.Rotation;
import zelesta.topka.other.manager.rotation.RotationComponent;
import zelesta.topka.other.utils.aura.CombatUtil;
import zelesta.topka.other.utils.aura.ReloadTimer;
import zelesta.topka.other.utils.math.InvUtil;
import zelesta.topka.other.utils.other.Instance;
import zelesta.topka.other.utils.player.ArmorUtil;

@ModuleInfo(
    name = "Mace Aura",
    desc = "Auto mace smash loop",
    category = Category.COMBAT
)
@Environment(EnvType.CLIENT)
public class MaceAura extends Module {
    private static volatile boolean nativeModuleGate = false;

    static {
        PreLaunch.confirmNativeTrust(MaceAura.class);
    }

    public final MultiBooleanSetting targets = new MultiBooleanSetting(
        this, "Targets", new BooleanSetting("Players", true), new BooleanSetting("Hostiles", true), new BooleanSetting("Animals", false)
    );
    public final SliderSetting range = new SliderSetting(this, "Range", 24.0F, 6.0F, 64.0F, 1.0F);
    public final SliderSetting attackRange = new SliderSetting(this, "Attack range", 3.0F, 2.5F, 6.0F, 0.1F);
    public final BooleanSetting autoWindCharge = new BooleanSetting(this, "Auto wind charge", true);
    public final SliderSetting launchRange = new SliderSetting(this, "Launch range", 3.0F, 1.0F, 6.0F, 0.5F)
        .setVisible(this.autoWindCharge::getValue);
    public final BooleanSetting ceilingCheck = new BooleanSetting(this, "Ceiling check", true).setVisible(this.autoWindCharge::getValue);
    public final ModeSetting swapMode = new ModeSetting(this, "Swap mode", "Silent", "Legit");
    public final BooleanSetting swapBack = new BooleanSetting(this, "Swap back", true).setVisible(() -> this.swapMode.is("Legit"));
    public final BooleanSetting pauseWhileEating = new BooleanSetting(this, "Pause while eating", true);
    public final BooleanSetting disableAfterAttack = new BooleanSetting(this, "Disable after attack", false);
    public final SliderSetting smashCharge = new SliderSetting(this, "Smash charge", 0.0F, 0.0F, 1.0F, 0.05F);
    private static final int ROTATION_PRIORITY = 19;
    private static final double MIN_FALL_DISTANCE = 1.5;
    private static final float MIN_WIND_CHARGE_PITCH = 80.0F;
    private static final float AIR_AIM_SPEED = 0.8F;
    private static final float CLOSE_AIM_SPEED = 1.0F;
    private static final float ROTATION_SMOOTHING = 0.85F;
    private static final int JUMP_TIMEOUT_TICKS = 4;
    private static final long MACE_PULL_DELAY_MS = 150L;
    private static final double VELOCITY_SMOOTHING = 0.6;
    private static final int MIN_VELOCITY_SAMPLES = 2;
    private Type type = Type.GROUND;
    private LivingEntity currentTarget;
    private float lastYaw;
    private float lastPitch;
    private float yawVelocity;
    private float pitchVelocity;
    private boolean jumpPressed;
    private boolean windChargePending;
    private int jumpTicks;
    private double lastGroundY;
    private Vec3d targetVelocity = Vec3d.ZERO;
    private Vec3d lastTargetPos;
    private int velocitySamples;
    private int previousSlot = -1;
    private boolean swapped;
    private final ReloadTimer reloadTimer = new ReloadTimer();

    public static MaceAura get() {
        return Instance.get(MaceAura.class);
    }

    @Override
    public void onEnable() {
        super.onEnable();
        this.reset();
    }

    @Override
    public void onDisable() {
        super.onDisable();
        this.restoreSlot();
        this.releaseJump();
        this.reset();
    }

    @EventHandler
    public void onWorldLoad(WorldLoadEvent event) {
        this.reset();
    }

    private void reset() {
        this.currentTarget = null;
        this.type = Type.GROUND;
        this.yawVelocity = 0.0F;
        this.pitchVelocity = 0.0F;
        this.windChargePending = false;
        this.jumpTicks = 0;
        this.swapped = false;
        this.previousSlot = -1;
        this.velocitySamples = 0;
        this.targetVelocity = Vec3d.ZERO;
        this.lastTargetPos = null;
    }

    public LivingEntity currentTarget() {
        return this.currentTarget;
    }

    @EventHandler
    public void onUpdate(EventUpdate event) {
        if (nativeModuleGate && mc.player != null) {
            this.lastYaw = mc.player.getYaw();
            this.lastPitch = mc.player.getPitch();
        }
    }

    @EventHandler
    public void onTick(EventTick event) {
        if (nativeModuleGate && mc.player != null && mc.world != null && mc.interactionManager != null) {
            if (AttackAura.get().isEnabled() && MaceElytraTarget.get().trackingRange() > 0.0) {
                this.releaseJump();
                this.currentTarget = null;
                this.lastTargetPos = null;
                this.resetToGround();
            } else {
                this.update(mc.player.getVelocity().y);
            }
        }
    }

    private void update(double d) {
        if (mc.player.isOnGround() || d >= 0.0) {
            this.lastGroundY = mc.player.getY();
        }

        this.currentTarget = this.pickTarget();
        if (this.currentTarget != null && !this.isPaused()) {
            this.updateTargetVelocity();
            if (!this.trySmashAttack()) {
                if (mc.player.isOnGround() && this.type != Type.JUMP) {
                    this.resetToGround();
                }

                if (!mc.player.isOnGround() && this.type == Type.GROUND) {
                    this.type = Type.AIR;
                }

                if (this.type != Type.GROUND) {
                    AttackAura.stoptick = Math.max(AttackAura.stoptick, 2);
                }

                int ordinal = this.type.ordinal();
                if (ordinal != 0) {
                    if (ordinal != 1) {
                        if (ordinal - 1 == 1) {
                            this.tickAirborne(d);
                        }
                    } else {
                        this.tickJump(d);
                    }
                } else {
                    this.tickGround();
                }
            }
        } else {
            this.releaseJump();
            if (this.currentTarget == null) {
                this.lastTargetPos = null;
            }

            if (mc.player.isOnGround()) {
                this.resetToGround();
            }
        }
    }

    private boolean isPaused() {
        if (mc.player.isTouchingWater()) {
            return true;
        }

        if (mc.player.isInLava()) {
            return true;
        }

        if (!this.pauseWhileEating.getValue()) {
            return false;
        }

        if (!mc.player.isUsingItem()) {
            return false;
        }

        ItemStack activeItem = mc.player.getActiveItem();
        return activeItem.contains(DataComponentTypes.FOOD) || activeItem.contains(DataComponentTypes.POTION_CONTENTS);
    }

    private void resetToGround() {
        this.type = Type.GROUND;
        this.windChargePending = false;
    }

    private void tickGround() {
        this.releaseJump();
        if (this.swapBack.getValue()) {
            this.restoreSlot();
        }

        if (this.charged() && this.getMaceSlot() != -1 && !(this.getHorizontalDistance() > this.launchRange.getValue().floatValue()) && this.canUseWindCharge()) {
            this.windChargePending = true;
            this.jumpTicks = 0;
            this.type = Type.JUMP;
            this.lookDown();
            this.pressJump();
        } else {
            this.aimAt(this.predictAimPoint(), 0.8F);
        }
    }

    public boolean charged() {
        return mc.player != null && mc.player.getAttackCooldownProgress(0.0F) >= this.smashCharge.getValue();
    }

    private void tickJump(double d) {
        this.jumpTicks++;
        if (this.windChargePending) {
            this.lookDown();
        }

        if (mc.player.isOnGround()) {
            if (this.jumpTicks > JUMP_TIMEOUT_TICKS) {
                this.releaseJump();
                this.resetToGround();
            }
        } else {
            this.releaseJump();
            if (this.windChargePending && d > 0.0 && this.lastPitch >= MIN_WIND_CHARGE_PITCH) {
                this.useWindCharge();
                this.windChargePending = false;
            }

            if (!this.windChargePending || d <= 0.0) {
                this.windChargePending = false;
                this.type = Type.AIR;
            }
        }
    }

    private void tickAirborne(double d) {
        boolean flag4 = this.getEyeDistance(this.currentTarget) < this.attackRange.getValue().floatValue() + 3.0;
        Vec3d predictAimPoint = this.predictAimPoint();
        this.aimAt(predictAimPoint, flag4 ? 1.0F : 0.8F);
        if (d < 0.0 && this.swapMode.is("Legit")) {
            this.swapToMace();
        }
    }

    private boolean trySmashAttack() {
        if (mc.player.isOnGround()) {
            return false;
        }

        if (ArmorUtil.isChestEquippedWith(Items.ELYTRA)) {
            return false;
        }

        if (mc.player.isGliding()) {
            return false;
        }

        Vec3d velocity = mc.player.getVelocity();
        if (velocity.y >= 0.0) {
            return false;
        }

        if (this.lastGroundY - mc.player.getY() <= MIN_FALL_DISTANCE) {
            return false;
        }

        if (!this.charged()) {
            return false;
        }

        double eyeDistance = this.getEyeDistance(this.currentTarget);
        if (eyeDistance > this.attackRange.getValue().floatValue()) {
            return false;
        }

        boolean flag4 = !mc.world.isSpaceEmpty(mc.player, mc.player.getBoundingBox().offset(velocity.add(0.0, -0.08, 0.0)));
        boolean flag5 = flag4 || this.distanceToBox(mc.player.getEyePos().add(velocity), this.currentTarget) > eyeDistance;
        if (!this.isAimedAtTarget(this.lastYaw, this.lastPitch) && !flag5) {
            return false;
        }

        int maceSlot = this.getMaceSlot();
        if (maceSlot == -1 || maceSlot >= 9) {
            this.pullMaceToHotbar();
            return false;
        }

        this.attackWithSlot(maceSlot);
        if (this.disableAfterAttack.getValue()) {
            this.setEnabled(false, true);
            return true;
        }

        this.yawVelocity *= 0.5F;
        this.pitchVelocity *= 0.5F;
        this.type = Type.AIR;
        return true;
    }

    private void attackWithSlot(int i) {
        int selectedSlot = mc.player.getInventory().getSelectedSlot();
        boolean flag4;
        if (i == selectedSlot) {
            flag4 = false;
        } else {
            flag4 = true;
            mc.player.networkHandler.sendPacket(new UpdateSelectedSlotC2SPacket(i));
        }

        mc.interactionManager.attackEntity(mc.player, this.currentTarget);
        mc.player.swingHand(Hand.MAIN_HAND);
        if (flag4) {
            mc.player.networkHandler.sendPacket(new UpdateSelectedSlotC2SPacket(selectedSlot));
        }
    }

    private boolean isAimedAtTarget(float f, float f2) {
        Vec3d eyePos = mc.player.getEyePos();
        Box expand = this.currentTarget.getBoundingBox().expand(0.1);
        return expand.contains(eyePos)
            || expand.raycast(eyePos, eyePos.add(Vec3d.fromPolar(f2, f).multiply(this.attackRange.getValue().floatValue() + 0.5))).isPresent();
    }

    private void lookDown() {
        this.yawVelocity = 0.0F;
        this.pitchVelocity = 0.0F;
        Rotation rotation = new Rotation(mc.player.getYaw(), 90.0F);
        RotationComponent.update(rotation, 180.0F, 180.0F, 45.0F, 45.0F, 1, 19, false);
    }

    private void aimAt(Vec3d vec, float f) {
        if (vec != null) {
            Vec2f vecTAKSA = CombatUtil.getVecTAKSA1(vec);
            this.rotateTowards(vecTAKSA.x, vecTAKSA.y, f);
        }
    }

    private void rotateTowards(float f, float f2, float f3) {
        float yaw = mc.player.getYaw();
        float pitch = mc.player.getPitch();
        float f4 = MathHelper.wrapDegrees(f - yaw);
        float f5 = MathHelper.clamp(f2, -90.0F, 90.0F);
        this.yawVelocity = MathHelper.lerp(0.85F, this.yawVelocity, GrimRotation.towards(f4, f3, 1.2F));
        float start = this.pitchVelocity;
        float f6 = f5 - pitch;
        this.pitchVelocity = MathHelper.lerp(0.85F, start, GrimRotation.towards(f6, f3, 0.8F));
        Rotation rotation = new Rotation(
            MathHelper.clamp(this.yawVelocity, -Math.abs(f4), Math.abs(f4)) + yaw,
            MathHelper.clamp(pitch + MathHelper.clamp(this.pitchVelocity, -Math.abs(f6), Math.abs(f6)), -90.0F, 90.0F)
        );
        RotationComponent.update(rotation, 180.0F, 180.0F, 45.0F, 45.0F, 1, 19, false);
    }

    private boolean canUseWindCharge() {
        return this.autoWindCharge.getValue()
            && this.getItemSlot(Items.WIND_CHARGE, false) != -1
            && !mc.player.getItemCooldownManager().isCoolingDown(Items.WIND_CHARGE.getDefaultStack())
            && (!this.ceilingCheck.getValue() || !this.hasCeilingAbove());
    }

    private void useWindCharge() {
        int selectedSlot = mc.player.getInventory().getSelectedSlot();
        int itemSlot = this.getItemSlot(Items.WIND_CHARGE, true);
        int slotId = itemSlot == -1 ? this.getItemSlot(Items.WIND_CHARGE, false) : itemSlot;
        if (slotId == -1) {
            return;
        }

        boolean flag4 = itemSlot == -1;
        int syncId = mc.player.playerScreenHandler.syncId;
        if (flag4) {
            mc.interactionManager.clickSlot(syncId, slotId, selectedSlot, SlotActionType.SWAP, mc.player);
        } else if (slotId != selectedSlot) {
            mc.player.networkHandler.sendPacket(new UpdateSelectedSlotC2SPacket(slotId));
        }

        float yaw = this.lastYaw;
        float pitch = this.lastPitch;
        InvUtil.sendSequencedPacket(sequence -> new PlayerInteractItemC2SPacket(Hand.MAIN_HAND, sequence, yaw, pitch));
        if (flag4) {
            mc.interactionManager.clickSlot(syncId, slotId, selectedSlot, SlotActionType.SWAP, mc.player);
        } else if (slotId != selectedSlot) {
            mc.player.networkHandler.sendPacket(new UpdateSelectedSlotC2SPacket(selectedSlot));
        }
    }

    private boolean hasCeilingAbove() {
        Vec3d eyePos = mc.player.getEyePos();
        return mc.world.raycast(new RaycastContext(
            eyePos,
            eyePos.add(0.0, 3.0, 0.0),
            ShapeType.COLLIDER,
            FluidHandling.NONE,
            mc.player
        )).getType() != HitResult.Type.MISS;
    }

    private void swapToMace() {
        if (mc.player.getMainHandStack().isOf(Items.MACE)) {
            return;
        }

        int slot = this.getMaceSlot();
        if (slot != -1 && slot < 9) {
            if (!this.swapped) {
                this.previousSlot = mc.player.getInventory().getSelectedSlot();
            }

            this.swapped = true;
            mc.player.getInventory().setSelectedSlot(slot);
            mc.interactionManager.syncSelectedSlot();
        } else {
            this.pullMaceToHotbar();
        }
    }

    private void restoreSlot() {
        if (this.swapped && this.previousSlot != -1 && mc.player != null && mc.interactionManager != null) {
            mc.player.getInventory().setSelectedSlot(this.previousSlot);
            mc.interactionManager.syncSelectedSlot();
        }

        this.swapped = false;
        this.previousSlot = -1;
    }

    private void pullMaceToHotbar() {
        if (this.reloadTimer.finished(150.0)) {
            int slotId = this.getMaceSlot();
            if (slotId >= 9) {
                mc.interactionManager.clickSlot(
                    mc.player.playerScreenHandler.syncId,
                    slotId,
                    mc.player.getInventory().getSelectedSlot(),
                    SlotActionType.SWAP,
                    mc.player
                );
                this.reloadTimer.reset();
            }
        }
    }

    private int getMaceSlot() {
        int i = -1;

        for (int j = 0; j < 36; j++) {
            ItemStack stack = mc.player.getInventory().getStack(j);
            if (stack.isOf(Items.MACE)) {
                if (this.hasWindBurst(stack)) {
                    i = j;
                    break;
                }

                i = i != -1 ? i : j;
            }
        }

        return i;
    }

    private boolean hasWindBurst(ItemStack stack) {
        return !(mc.world.getRegistryManager().getOrThrow(RegistryKeys.ENCHANTMENT).getEntry(Enchantments.WIND_BURST.getValue()).map(enchantment -> EnchantmentHelper.getLevel(enchantment, stack)).orElse(0) <= 0);
    }

    private int getItemSlot(Item item, boolean flag4) {
        int i;
        int i2;
        if (flag4) {
            i = 9;
            i2 = 0;
        } else {
            i = 36;
            i2 = 0;
        }

        while (i2 < i) {
            if (mc.player.getInventory().getStack(i2).isOf(item)) {
                return i2;
            }

            i2++;
        }

        return -1;
    }

    private void pressJump() {
        mc.options.jumpKey.setPressed(true);
        this.jumpPressed = true;
    }

    private void releaseJump() {
        if (this.jumpPressed) {
            mc.options.jumpKey.setPressed(false);
            this.jumpPressed = false;
        }
    }

    private void updateTargetVelocity() {
        Vec3d entityPos = this.currentTarget.getEntityPos();
        if (this.lastTargetPos == null) {
            this.targetVelocity = Vec3d.ZERO;
            this.velocitySamples = 0;
        } else {
            Vec3d vec = entityPos.subtract(this.lastTargetPos);
            this.targetVelocity = this.targetVelocity.multiply(VELOCITY_SMOOTHING).add(vec.multiply(0.4));
            int velocitySamples = this.velocitySamples;
            if (velocitySamples < 40) {
                this.velocitySamples++;
            }
        }

        this.lastTargetPos = entityPos;
    }

    public Vec3d predictedTargetEye() {
        return this.currentTarget == null ? null : this.predictAimPoint();
    }

    private Vec3d predictAimPoint() {
        Vec3d eyePos = this.currentTarget.getEyePos();
        if (this.velocitySamples < 2) {
            return eyePos;
        }

        double d = Math.max(mc.player.getVelocity().length(), 0.5);
        double d2 = Math.min(10.0, mc.player.getEyePos().distanceTo(eyePos) / d);
        return eyePos.add(this.targetVelocity.x * d2, 0.0, this.targetVelocity.z * d2);
    }

    private double getHorizontalDistance() {
        return Math.hypot(this.currentTarget.getX() - mc.player.getX(), this.currentTarget.getZ() - mc.player.getZ());
    }

    private double getEyeDistance(LivingEntity entity) {
        return this.distanceToBox(mc.player.getEyePos(), entity);
    }

    private double distanceToBox(Vec3d vec, LivingEntity entity) {
        Box boundingBox = entity.getBoundingBox();
        return vec.distanceTo(new Vec3d(
            MathHelper.clamp(vec.x, boundingBox.minX, boundingBox.maxX),
            MathHelper.clamp(vec.y, boundingBox.minY, boundingBox.maxY),
            MathHelper.clamp(vec.z, boundingBox.minZ, boundingBox.maxZ)
        ));
    }

    private LivingEntity pickTarget() {
        float maxRange = this.range.getValue();
        if (this.isValidTarget(this.currentTarget, maxRange)) {
            return this.currentTarget;
        }

        LivingEntity closest = null;
        double closestDistance = Double.MAX_VALUE;

        for (Entity entity : mc.world.getEntities()) {
            if (entity instanceof LivingEntity livingEntity && this.isValidTarget(livingEntity, maxRange)) {
                double distance = mc.player.squaredDistanceTo(livingEntity);
                if (distance < closestDistance) {
                    closest = livingEntity;
                    closestDistance = distance;
                }
            }
        }

        return closest;
    }

    private boolean isValidTarget(LivingEntity entity, double d) {
        if (entity == null) {
            return false;
        }

        if (entity == mc.player) {
            return false;
        }

        if (!entity.isAlive()) {
            return false;
        }

        if (entity.isRemoved()) {
            return false;
        }

        if (entity.isSpectator()) {
            return false;
        }

        if (entity instanceof ArmorStandEntity) {
            return false;
        }

        if (mc.player.distanceTo(entity) > d) {
            return false;
        }

        if (entity instanceof PlayerEntity player) {
            return this.targets.getValue("Players") && !Client.get().friendManager().isFriend(player.getName().getString());
        }

        return entity instanceof Monster ? this.targets.getValue("Hostiles") : entity instanceof AnimalEntity && this.targets.getValue("Animals");
    }

    @Environment(EnvType.CLIENT)
    private static enum Type {
        GROUND,
        JUMP,
        AIR;
    }
}
