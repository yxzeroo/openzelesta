package zelesta.topka.features.module.impl.combat;

import java.util.HashMap;
import java.util.Map;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.block.Blocks;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.entity.projectile.thrown.EnderPearlEntity;
import net.minecraft.fluid.FluidState;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.network.packet.c2s.play.UpdateSelectedSlotC2SPacket;
import net.minecraft.registry.tag.FluidTags;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult.Type;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;
import net.minecraft.world.RaycastContext.FluidHandling;
import net.minecraft.world.RaycastContext.ShapeType;
import zelesta.engine.Client;
import zelesta.topka.features.module.api.Category;
import zelesta.topka.features.module.api.Module;
import zelesta.topka.features.module.api.ModuleInfo;
import zelesta.topka.features.module.api.settings.impl.BooleanSetting;
import zelesta.topka.features.module.api.settings.impl.SliderSetting;
import zelesta.topka.other.manager.event_impl.EventMoveInput;
import zelesta.topka.other.manager.event_impl.EventUpdate;
import zelesta.topka.other.manager.event_impl.WorldLoadEvent;
import zelesta.topka.other.manager.events.orbit.EventHandler;
import zelesta.topka.other.manager.rotation.InteractionRotation;
import zelesta.topka.other.manager.rotation.Rotation;
import zelesta.topka.other.utils.aura.ReloadTimer;
import zelesta.topka.other.utils.other.Instance;
import zelesta.topka.other.utils.player.MoveUtil;

@ModuleInfo(
    name = "TargetPearl",
    desc = "Follows enemy pearls",
    category = Category.COMBAT
)
@Environment(EnvType.CLIENT)
public class TargetPearl extends Module {
    private static final long THROW_COOLDOWN_MS = 300L;
    private static final long LANDING_GRACE_MS = 2000L;
    private static final long AIM_RETRY_DELAY_MS = 250L;
    private static final long MS_PER_TICK = 50L;
    private static final int MAX_SIMULATION_TICKS = 160;
    private static final double PEARL_SPEED = 1.5;
    private static final double MAX_LANDING_DISTANCE = 120.0;
    private static final double MAX_AIM_ERROR_SQUARED = 2.25;
    private static final double MIN_ACCEPTABLE_ERROR_SQUARED = 6.25;
    private static final double ERROR_DISTANCE_FACTOR = 0.5;
    private static final double OWNER_SEARCH_DISTANCE_SQUARED = 16.0;
    private final SliderSetting minDistance = new SliderSetting(this, "Min distance", 10.0F, 8.0F, 20.0F, 1.0F);
    private final SliderSetting minHealth = new SliderSetting(this, "Min health", 0.0F, 0.0F, 20.0F, 0.5F);
    private final BooleanSetting ignoreFriends = new BooleanSetting(this, "Ignore friends", true);
    private final BooleanSetting onlyAuraTarget = new BooleanSetting(this, "Only aura target", false);
    private final BooleanSetting stopMotion = new BooleanSetting(this, "Stop motion", false);
    private final BooleanSetting pauseAura = new BooleanSetting(this, "Pause aura", false);
    private final BooleanSetting throwInWeb = new BooleanSetting(this, "Throw in web", true);
    private final Map<Integer, TrackedPearl> trackedPearls = new HashMap<>();
    private final ReloadTimer reloadTimer = new ReloadTimer();
    private Vec3d previousPlayerPos;
    private Vec3d playerMotion = Vec3d.ZERO;
    private long lastThrowTime;
    private long rotationHoldUntil;
    private boolean rotating;
    private float aimYaw;

    public static TargetPearl get() {
        return Instance.get(TargetPearl.class);
    }

    @EventHandler
    public void onUpdate(EventUpdate event) {
        if (mc.player != null && mc.world != null && mc.interactionManager != null) {
            long currentTimeMillis = System.currentTimeMillis();
            Vec3d entityPos = mc.player.getEntityPos();
            this.playerMotion = this.previousPlayerPos == null ? Vec3d.ZERO : entityPos.subtract(this.previousPlayerPos);
            this.previousPlayerPos = entityPos;
            this.trackPearls(currentTimeMillis);
            if (mc.currentScreen == null && !mc.player.isSpectator() && !mc.player.isGliding()) {
                if (!(this.minHealth.getValue() > 0.0F)
                    || !(mc.player.getHealth() + mc.player.getAbsorptionAmount() < this.minHealth.getValue())) {
                    if (this.rotationHoldUntil > 0L && currentTimeMillis >= this.rotationHoldUntil) {
                        this.rotating = false;
                        this.rotationHoldUntil = 0L;
                    }

                    if (this.throwInWeb.getValue()) {
                        BlockPos blockPos = mc.player.getBlockPos();
                        boolean flag2 = mc.world.getBlockState(blockPos).isOf(Blocks.COBWEB)
                            || mc.world.getBlockState(blockPos.up()).isOf(Blocks.COBWEB);
                        if (flag2
                            && this.reloadTimer.finished(1500.0)
                            && this.throwPearl(new Rotation(mc.player.getYaw(), mc.player.getPitch()))) {
                            this.lastThrowTime = currentTimeMillis;
                            this.reloadTimer.reset();
                            return;
                        }
                    }

                    this.attemptThrow(currentTimeMillis);
                }
            }
        }
    }

    @EventHandler
    public void onMoveInput(EventMoveInput event) {
        if (this.rotating && mc.player != null && mc.world != null) {
            MoveUtil.fixMovement(event, mc.player.getYaw(), this.aimYaw);
        }
    }

    @EventHandler
    public void onWorldLoad(WorldLoadEvent event) {
        this.reset();
    }

    @Override
    protected void onDisable() {
        this.reset();
        super.onDisable();
    }

    private void reset() {
        this.trackedPearls.clear();
        this.previousPlayerPos = null;
        this.playerMotion = Vec3d.ZERO;
        this.lastThrowTime = 0L;
        this.rotating = false;
        this.rotationHoldUntil = 0L;
    }

    private void trackPearls(long l) {
        this.trackedPearls.entrySet().removeIf(entry -> l >= entry.getValue().expiresAt && mc.world.getEntityById(entry.getKey()) == null);

        for (Entity entity : mc.world.getEntities()) {
            if (entity instanceof EnderPearlEntity enderPearlEntity && enderPearlEntity.isAlive()) {
                TrackedPearl ifAbsent = this.trackedPearls
                    .computeIfAbsent(enderPearlEntity.getId(), i -> new TrackedPearl(this.resolveOwner(enderPearlEntity), l + 2000L));
                if (!ifAbsent.handled) {
                    if (ifAbsent.entity == null) {
                        ifAbsent.entity = enderPearlEntity.getOwner();
                    }

                    Spot spot = this.simulateLanding(enderPearlEntity.getEntityPos(), enderPearlEntity.getVelocity(), enderPearlEntity, enderPearlEntity.hasNoGravity());
                    if (spot != null) {
                        ifAbsent.spot = spot;
                        ifAbsent.expiresAt = l + spot.ticks() * 50L + 2000L;
                    }
                }
            }
        }
    }

    private void attemptThrow(long lastThrowTime) {
        if (lastThrowTime - this.lastThrowTime >= THROW_COOLDOWN_MS) {
            if (this.hasReadyPearl()) {
                if (!mc.player.isUsingItem()) {
                    TrackedPearl helper = this.selectPearl(lastThrowTime);
                    if (helper != null) {
                        Vec3d vec = mc.player.getEyePos().add(0.0, -0.1, 0.0);
                        Vec3d vec2 = new Vec3d(this.playerMotion.x, mc.player.isOnGround() ? 0.0 : this.playerMotion.y, this.playerMotion.z);
                        Pose pose = this.solveAim(vec, vec2, helper.spot);
                        if (pose == null) {
                            helper.retryAt = lastThrowTime + AIM_RETRY_DELAY_MS;
                        } else {
                            this.rotating = true;
                            this.aimYaw = pose.rotation().yaw;
                            if (this.throwPearl(pose.rotation())) {
                                helper.handled = true;
                                this.lastThrowTime = lastThrowTime;
                                this.rotationHoldUntil = lastThrowTime + 50L;
                            } else {
                                this.rotating = false;
                                this.rotationHoldUntil = 0L;
                            }
                        }
                    }
                }
            }
        }
    }

    private TrackedPearl selectPearl(long l) {
        TrackedPearl helper = null;
        double maxValue = Double.MAX_VALUE;
        double floatValue = this.minDistance.getValue().floatValue();

        for (TrackedPearl helper2 : this.trackedPearls.values()) {
            if (!helper2.handled && helper2.spot != null && l >= helper2.retryAt && l < helper2.expiresAt && !this.isIgnoredOwner(helper2.entity)) {
                double distanceTo = mc.player.getEntityPos().distanceTo(helper2.spot.pos());
                if (distanceTo >= floatValue && distanceTo <= MAX_LANDING_DISTANCE && distanceTo < maxValue) {
                    helper = helper2;
                    maxValue = distanceTo;
                }
            }
        }

        return helper;
    }

    private boolean isIgnoredOwner(Entity entity) {
        if (entity != null && entity != mc.player) {
            if (this.onlyAuraTarget.getValue()) {
                LivingEntity target = AttackAura.target;
                if (target == null || entity != target) {
                    return true;
                }
            }

            return this.ignoreFriends.getValue() && entity instanceof PlayerEntity player
                ? Client.get().friendManager().isFriend(player.getName().getString())
                : false;
        } else {
            return true;
        }
    }

    private Entity resolveOwner(EnderPearlEntity entity) {
        Entity owner = entity.getOwner();
        if (owner != null) {
            return owner;
        } else {
            PlayerEntity player = null;
            double d = 16.0;

            for (PlayerEntity player2 : mc.world.getPlayers()) {
                double squaredDistanceTo = player2.squaredDistanceTo(entity);
                if (squaredDistanceTo < d) {
                    d = squaredDistanceTo;
                    player = player2;
                }
            }

            return player;
        }
    }

    private Pose solveAim(Vec3d vec, Vec3d vec2, Spot spot) {
        Vec3d vec3 = spot.face() == null
            ? spot.pos()
            : spot.pos().add(-spot.face().getOffsetX() * 0.04, -spot.face().getOffsetY() * 0.04, -spot.face().getOffsetZ() * 0.04);
        float yaw = (float)MathHelper.wrapDegrees(Math.toDegrees(Math.atan2(vec3.z - vec.z, vec3.x - vec.x)) - 90.0);
        Pose pose = null;

        for (float pitch = -89.0F; pitch <= 89.0F; pitch += 2.0F) {
            Pose pose2 = this.evaluateAim(vec, vec2, new Rotation(yaw, pitch), spot);
            if (pose2 != null && isBetterAim(pose2, pose)) {
                pose = pose2;
            }
        }

        if (pose == null) {
            return null;
        } else {
            Pose pose3 = this.refineAim(vec, vec2, spot, pose);
            double d = mc.player.getEntityPos().distanceTo(spot.pos()) * ERROR_DISTANCE_FACTOR;
            return pose3.errorSq() <= Math.max(MIN_ACCEPTABLE_ERROR_SQUARED, d * d) ? pose3 : null;
        }
    }

    private Pose refineAim(Vec3d vec, Vec3d vec2, Spot spot, Pose pose) {
        Pose pose2 = pose;
        float[] floats = new float[]{1.0F, 0.25F, 0.0625F};

        for (float f : floats) {
            boolean flag2 = true;

            while (flag2) {
                flag2 = false;
                Rotation rotation = pose2.rotation();

                for (int i = 0; i < 2; i++) {
                    for (int i2 : new int[]{-1, 1}) {
                        float yaw = rotation.yaw + (i == 0 ? i2 * f : 0.0F);
                        float pitch = MathHelper.clamp(rotation.pitch + (i == 1 ? i2 * f : 0.0F), -89.5F, 89.5F);
                        Pose pose3 = this.evaluateAim(vec, vec2, new Rotation(yaw, pitch), spot);
                        if (pose3 != null && isBetterAim(pose3, pose2)) {
                            pose2 = pose3;
                            flag2 = true;
                        }
                    }
                }
            }
        }

        return pose2;
    }

    private Pose evaluateAim(Vec3d vec, Vec3d vec2, Rotation rotation, Spot spot) {
        Vec3d vec3d = directionFromRotation(rotation.yaw, rotation.pitch);
        Vec3d vec3 = vec3d.multiply(PEARL_SPEED).add(vec2);
        Spot spot2 = this.simulateLanding(vec, vec3, mc.player, false);
        if (spot2 == null) {
            return null;
        } else {
            double errorSq = spot2.pos().squaredDistanceTo(spot.pos());
            return new Pose(rotation, errorSq, spot2.ticks());
        }
    }

    private static boolean isBetterAim(Pose pose, Pose pose2) {
        if (pose2 == null) {
            return true;
        } else {
            boolean flag2 = pose.errorSq() <= MAX_AIM_ERROR_SQUARED;
            boolean flag3 = pose2.errorSq() <= MAX_AIM_ERROR_SQUARED;
            if (flag2 != flag3) {
                return flag2;
            } else {
                return flag2
                    ? pose.errorSq() + pose.ticks() * 0.002 < pose2.errorSq() + pose2.ticks() * 0.002
                    : pose.errorSq() < pose2.errorSq();
            }
        }
    }

    private Spot simulateLanding(Vec3d vec, Vec3d vec2, Entity entity, boolean flag2) {
        if (isFinite(vec) && isFinite(vec2)) {
            Vec3d pos = vec;
            Vec3d vec3 = vec2;
            double d = mc.world.getBottomY() - 16.0;

            for (int i = 1; i <= MAX_SIMULATION_TICKS; i++) {
                BlockPos ofFloored = BlockPos.ofFloored(pos);
                if (!mc.world.isChunkLoaded(ofFloored.getX() >> 4, ofFloored.getZ() >> 4) || pos.y < d) {
                    return null;
                }

                if (mc.world.getBlockState(ofFloored).isOf(Blocks.BUBBLE_COLUMN)) {
                    return null;
                }

                double value = this.isInWater(pos) ? 0.8 : 0.99;
                vec3 = vec3.add(0.0, flag2 ? 0.0 : -0.03, 0.0).multiply(value);
                Vec3d end = pos.add(vec3);
                BlockHitResult blockHitResult = mc.world.raycast(new RaycastContext(pos, end, ShapeType.COLLIDER, FluidHandling.NONE, entity));
                if (blockHitResult != null && blockHitResult.getType() == Type.BLOCK) {
                    return new Spot(blockHitResult.getPos(), blockHitResult.getSide(), i);
                }

                pos = end;
            }

            return null;
        } else {
            return null;
        }
    }

    private boolean isInWater(Vec3d vec) {
        Box contract = new Box(vec.x - 0.125, vec.y, vec.z - 0.125, vec.x + 0.125, vec.y + 0.25, vec.z + 0.125).contract(0.001);

        for (BlockPos pos : BlockPos.iterate(
            MathHelper.floor(contract.minX),
            MathHelper.floor(contract.minY),
            MathHelper.floor(contract.minZ),
            MathHelper.floor(contract.maxX),
            MathHelper.floor(contract.maxY),
            MathHelper.floor(contract.maxZ)
        )) {
            FluidState fluidState = mc.world.getFluidState(pos);
            if (fluidState.isIn(FluidTags.WATER) && pos.getY() + fluidState.getHeight(mc.world, pos) >= contract.minY) {
                return true;
            }
        }

        return false;
    }

    private static Vec3d directionFromRotation(float f, float f2) {
        float value = f2 * (float) (Math.PI / 180.0);
        float value2 = -f * (float) (Math.PI / 180.0);
        float f3 = MathHelper.cos(value2);
        float f4 = MathHelper.sin(value2);
        float f5 = MathHelper.cos(value);
        float f6 = MathHelper.sin(value);
        return new Vec3d(f4 * f5, -f6, f3 * f5);
    }

    private static boolean isFinite(Vec3d vec) {
        return Double.isFinite(vec.x) && Double.isFinite(vec.y) && Double.isFinite(vec.z);
    }

    private boolean hasReadyPearl() {
        if (!this.isReadyPearl(mc.player.getMainHandStack())
            && !this.isReadyPearl(mc.player.getOffHandStack())) {
            PlayerInventory inventory = mc.player.getInventory();

            for (int i = 0; i < 36; i++) {
                if (this.isReadyPearl(inventory.getStack(i))) {
                    return true;
                }
            }

            return false;
        } else {
            return true;
        }
    }

    private boolean isReadyPearl(ItemStack stack) {
        return stack.isOf(Items.ENDER_PEARL) && !mc.player.getItemCooldownManager().isCoolingDown(stack);
    }

    private boolean throwPearl(Rotation rotation) {
        if (this.isReadyPearl(mc.player.getMainHandStack())) {
            return this.throwFromHand(Hand.MAIN_HAND, rotation);
        }

        if (this.isReadyPearl(mc.player.getOffHandStack())) {
            return this.throwFromHand(Hand.OFF_HAND, rotation);
        }

        PlayerInventory inventory = mc.player.getInventory();
        int selectedSlot = inventory.getSelectedSlot();

        for (int i = 0; i < 36; i++) {
            if (this.isReadyPearl(inventory.getStack(i))) {
                if (i < 9) {
                    inventory.setSelectedSlot(i);

                    try {
                        return this.throwFromHand(Hand.MAIN_HAND, rotation);
                    } finally {
                        inventory.setSelectedSlot(selectedSlot);
                        mc.player.networkHandler.sendPacket(new UpdateSelectedSlotC2SPacket(selectedSlot));
                    }
                }

                if (mc.player.currentScreenHandler == mc.player.playerScreenHandler) {
                    int syncId = mc.player.playerScreenHandler.syncId;
                    mc.interactionManager.clickSlot(syncId, i, selectedSlot, SlotActionType.SWAP, mc.player);

                    try {
                        if (this.isReadyPearl(mc.player.getMainHandStack())) {
                            return this.throwFromHand(Hand.MAIN_HAND, rotation);
                        }

                        return false;
                    } finally {
                        mc.interactionManager.clickSlot(syncId, i, selectedSlot, SlotActionType.SWAP, mc.player);
                    }
                }

                return false;
            }
        }

        return false;
    }

    private boolean throwFromHand(Hand hand, Rotation rotation) {
        ActionResult actionResult = ((InteractionRotation)mc.interactionManager).zelesta$interactItemWithRotation(mc.player, hand, rotation);
        if (!actionResult.isAccepted()) {
            return false;
        } else {
            mc.player.swingHand(hand);
            if (this.stopMotion.getValue()) {
                mc.player.setVelocity(0.0, 0.0, 0.0);
            }

            if (this.pauseAura.getValue()) {
                AttackAura.stoptick = 5;
            }

            return true;
        }
    }

    @Environment(EnvType.CLIENT)
    private static final class TrackedPearl {
        private Entity entity;
        private Spot spot;
        private long expiresAt;
        private long retryAt;
        private boolean handled;

        private TrackedPearl(Entity entity, long expiresAt) {
            this.entity = entity;
            this.expiresAt = expiresAt;
        }
    }

    @Environment(EnvType.CLIENT)
    private record Pose(Rotation rotation, double errorSq, int ticks) {
    }

    @Environment(EnvType.CLIENT)
    private record Spot(Vec3d pos, Direction face, int ticks) {
    }
}
