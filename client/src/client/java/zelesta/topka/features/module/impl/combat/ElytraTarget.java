package zelesta.topka.features.module.impl.combat;

import java.util.ArrayList;
import java.util.List;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.VertexConsumerProvider.Immediate;
import net.minecraft.client.util.BufferAllocator;
import net.minecraft.entity.LivingEntity;
import net.minecraft.item.Items;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;
import net.minecraft.world.RaycastContext.FluidHandling;
import net.minecraft.world.RaycastContext.ShapeType;
import org.joml.Matrix4f;
import zelesta.topka.features.module.api.Category;
import zelesta.topka.features.module.api.Module;
import zelesta.topka.features.module.api.ModuleInfo;
import zelesta.topka.features.module.api.settings.impl.BooleanSetting;
import zelesta.topka.features.module.api.settings.impl.ModeSetting;
import zelesta.topka.features.module.impl.render.EntityEsp;
import zelesta.topka.other.manager.event_impl.EventMoveInput;
import zelesta.topka.other.manager.event_impl.EventRender3D;
import zelesta.topka.other.manager.event_impl.EventUpdate;
import zelesta.topka.other.manager.event_impl.WorldLoadEvent;
import zelesta.topka.other.manager.events.orbit.EventHandler;
import zelesta.topka.other.manager.rotation.Rotation;
import zelesta.topka.other.utils.colors.ColorUtil;
import zelesta.topka.other.utils.other.Instance;

@ModuleInfo(
    name = "Elytra Target",
    desc = "Chases aura on elytra",
    category = Category.COMBAT
)
@Environment(EnvType.CLIENT)
public class ElytraTarget extends Module {
    private static final double DEFAULT_TRACKING_RANGE = 64.0;
    private static final double SPEED_TO_KMH = 72.0;
    private static final int VELOCITY_SAMPLE_TICKS = 4;
    private static final int HISTORY_SIZE = 9;
    private static final int ACCELERATION_TICKS = 6;
    private static final int EXTRA_LEAD_TICKS = 2;
    private static final double TELEPORT_DISTANCE = 6.0;
    private static final double MIN_PREDICTED_SPEED = 1.7;
    private static final BypassProfile DEFAULT_PROFILE = new BypassProfile(180.0F, 180.0F, 10, 120.0, true, 5, 4, 7.0, 16);
    private static final BypassProfile GRIM_PROFILE = new BypassProfile(60.0F, 45.0F, 10, 120.0, false, 5, 4, 7.0, 12);
    private static final BypassProfile MATRIX_PROFILE = new BypassProfile(40.0F, 30.0F, 16, 100.0, false, 8, 5, 8.0, 8);
    public final ModeSetting bypass = new ModeSetting(this, "Bypass", "Vanilla", "Grim", "Matrix");
    private final BooleanSetting autoFireworks = new BooleanSetting(this, "Auto fireworks", true);
    private final BooleanSetting pauseWhileEating = new BooleanSetting(this, "Pause while eating", true);
    private final BooleanSetting autoEquipElytra = new BooleanSetting(this, "Auto equip elytra", false);
    private final BooleanSetting peekAssist = new BooleanSetting(this, "Peek assist", true);
    private final BooleanSetting onlyGroundPeek = new BooleanSetting(this, "Only ground peek", true).setVisible(this.peekAssist::getValue);
    private int rocketCooldown;
    private int glideRetryCooldown;
    private int bankTicksLeft;
    private LivingEntity target;
    private Type type = Type.APPROACH;
    private float lastFlightYaw;
    private float bankYaw;
    private double closestDistance;
    private Vec3d predictedOffset = Vec3d.ZERO;
    private int lastRecordedAge;
    private final List<Vec3d> targetPositions = new ArrayList<>(9);
    private final BufferAllocator bufferAllocator = new BufferAllocator(4096);

    public static ElytraTarget get() {
        return Instance.get(ElytraTarget.class);
    }

    double trackingRange() {
        return !this.isAvailable()
                || !mc.player.isGliding() && (this.target == null || mc.player.isOnGround() && !this.canUseRockets())
            ? 0.0
            : DEFAULT_TRACKING_RANGE;
    }

    private boolean isAvailable() {
        return this.isEnabled() && !(MaceElytraTarget.get().trackingRange() > 0.0) && ElytraTargetInventory.ready()
            ? ElytraTargetInventory.hasElytra() || this.autoEquipElytra.getValue() && ElytraTargetInventory.getElytraSlot() >= 0
            : false;
    }

    @Override
    public void onDisable() {
        super.onDisable();
        this.reset();
    }

    @EventHandler
    public void onWorldLoad(WorldLoadEvent event) {
        this.reset();
    }

    @EventHandler
    public void onUpdate(EventUpdate event) {
        LivingEntity entity = this.getAuraTarget();
        if (entity == null) {
            this.reset();
        } else {
            if (this.rocketCooldown > 0) {
                this.rocketCooldown--;
            }

            if (this.glideRetryCooldown > 0) {
                this.glideRetryCooldown--;
            }

            if (!this.isPausedForEating()) {
                if (!ElytraTargetInventory.hasElytra() && this.autoEquipElytra.getValue()) {
                    int elytra = ElytraTargetInventory.getElytraSlot();
                    if (elytra >= 0) {
                        ElytraTargetInventory.swapChest(elytra);
                    }
                }

                if (this.type == Type.APPROACH
                    && mc.player.isOnGround()
                    && this.shouldPeek(entity)
                    && mc.player.squaredDistanceTo(entity) <= 6.25
                    && ElytraTargetInventory.hasElytra()
                    && ElytraTargetInventory.hasRockets()) {
                    this.target = entity;
                    this.bankYaw = Rotation.cameraYaw() + 45.0F;
                    this.type = Type.CLIMB;
                }

                if (mc.player.isGliding() && this.autoFireworks.getValue() && this.rocketCooldown <= 0) {
                    BypassProfile data = this.getBypassProfile();
                    Vec3d velocity = mc.player.getVelocity();
                    boolean flag = this.type == Type.CLIMB && velocity.y < 0.65;
                    if (flag || !(velocity.length() * SPEED_TO_KMH >= data.boostBelowSpeed())) {
                        if (this.type != Type.APPROACH && this.type != Type.DIVE
                            || !AttackAura.get().flightStrikeNear()) {
                            boolean flag2 = data.offhandSwap() || mc.player.getOffHandStack().isOf(Items.FIREWORK_ROCKET);
                            if (ElytraTargetInventory.useRocket(flag2)) {
                                this.rocketCooldown = data.rocketInterval();
                            }
                        }
                    }
                }
            }
        }
    }

    @EventHandler
    public void onMoveInput(EventMoveInput event) {
        if (this.glideRetryCooldown <= 0 && this.getAuraTarget() != null && !this.isPausedForEating()) {
            if (!mc.player.isGliding() && ElytraTargetInventory.hasElytra() && ElytraTargetInventory.hasRockets()) {
                if (!mc.player.isOnGround() || this.canUseRockets()) {
                    ElytraTargetInventory.jump(event);
                    this.glideRetryCooldown = ElytraTargetInventory.glideRetryTicks(this.getBypassProfile().glideRetryTicks());
                }
            }
        }
    }

    private BypassProfile getBypassProfile() {
        if (this.bypass.is("Grim")) {
            return GRIM_PROFILE;
        } else {
            return this.bypass.is("Matrix") ? MATRIX_PROFILE : DEFAULT_PROFILE;
        }
    }

    private LivingEntity getAuraTarget() {
        AttackAura attackAura = AttackAura.get();
        return attackAura.isEnabled() && this.isAvailable() ? AttackAura.target : null;
    }

    boolean steering() {
        return this.getAuraTarget() != null
            && ElytraTargetInventory.hasElytra()
            && !this.isPausedForEating()
            && (mc.player.isGliding() || this.canUseRockets());
    }

    void track(LivingEntity livingEntity) {
        if (this.target != livingEntity) {
            this.target = livingEntity;
            this.type = Type.APPROACH;
            this.bankTicksLeft = 0;
            this.targetPositions.clear();
        }

        this.recordTargetPosition(livingEntity);
        this.predictedOffset = this.predictMovement(livingEntity);
        if (!this.shouldPeek(livingEntity)) {
            this.type = Type.APPROACH;
        } else {
            if (this.canUseRockets() && mc.player.isOnGround()) {
                this.type = Type.CLIMB;
            }

            double d = mc.player.getY() - livingEntity.getY();
            if (this.type == Type.BANK && --this.bankTicksLeft <= 0) {
                this.type = Type.CLIMB;
            }

            if (this.type == Type.CLIMB && d >= this.getBypassProfile().climbHeight()) {
                this.type = Type.DIVE;
                this.closestDistance = Double.POSITIVE_INFINITY;
            }

            if (this.type == Type.DIVE) {
                double distanceTo = mc.player.getEyePos().distanceTo(livingEntity.getBoundingBox().getCenter());
                this.closestDistance = Math.min(this.closestDistance, distanceTo);
                if (mc.player.getVelocity().y < -0.25 && (d < 1.25 && distanceTo > 3.0 || this.closestDistance < 5.0 && distanceTo > this.closestDistance + 1.5)) {
                    this.startBanking();
                }
            }
        }
    }

    private void recordTargetPosition(LivingEntity entity) {
        Vec3d entityPos = entity.getEntityPos();
        if (!this.targetPositions.isEmpty() && (mc.player.age - this.lastRecordedAge > 1 || entityPos.distanceTo(this.targetPositions.getLast()) > TELEPORT_DISTANCE)) {
            this.targetPositions.clear();
        }

        this.lastRecordedAge = mc.player.age;
        this.targetPositions.add(entityPos);
        if (this.targetPositions.size() > 9) {
            this.targetPositions.removeFirst();
        }
    }

    private Vec3d predictMovement(LivingEntity entity) {
        int i = this.targetPositions.size() - 1;
        if (i < 1) {
            return Vec3d.ZERO;
        } else {
            int i2 = Math.min(4, i);
            Vec3d vec = this.targetPositions.get(i).subtract(this.targetPositions.get(i - i2)).multiply(1.0 / i2);
            int i3 = Math.min(4, i - i2);
            Vec3d zero = Vec3d.ZERO;
            if (i3 > 0) {
                Vec3d vec2 = this.targetPositions.get(i - i2).subtract(this.targetPositions.get(i - i2 - i3)).multiply(1.0 / i3);
                zero = vec.subtract(vec2).multiply(2.0 / (i2 + i3));
            }

            if (!entity.isGliding()) {
                vec = new Vec3d(vec.x, 0.0, vec.z);
                zero = new Vec3d(zero.x, 0.0, zero.z);
            }

            if (vec.lengthSquared() < 0.01) {
                return Vec3d.ZERO;
            } else {
                double distanceTo = mc.player.getEyePos().distanceTo(entity.getBoundingBox().getCenter());
                double d2 = Math.min((double)this.getBypassProfile().leadTicks(), distanceTo / Math.max(1.0, mc.player.getVelocity().length()) + 2.0);
                double value2 = Math.max(MIN_PREDICTED_SPEED, vec.length());
                Vec3d zero2 = Vec3d.ZERO;

                for (int j = 0; j < d2; j++) {
                    if (j < ACCELERATION_TICKS) {
                        vec = vec.add(zero);
                    }

                    if (vec.length() > value2) {
                        vec = vec.normalize().multiply(value2);
                    }

                    zero2 = zero2.add(vec.multiply(Math.min(1.0, d2 - j)));
                }

                Vec3d center = entity.getBoundingBox().getCenter();
                BlockHitResult blockHitResult = mc.world
                    .raycast(new RaycastContext(center, center.add(zero2), ShapeType.COLLIDER, FluidHandling.NONE, entity));
                return blockHitResult.getType() == HitResult.Type.MISS ? zero2 : blockHitResult.getPos().subtract(center);
            }
        }
    }

    boolean canAttack() {
        return mc.player.isGliding();
    }

    boolean ignoresLook() {
        return this.bypass.is("Vanilla");
    }

    Rotation rotation(Vec3d vec) {
        if (this.type == Type.BANK) {
            return this.limitRotation(new Rotation(this.bankYaw, -45.0F));
        } else if (this.type == Type.CLIMB) {
            return this.limitRotation(new Rotation(this.bankYaw + 45.0F, -88.0F));
        } else {
            Rotation rotation = Rotation.between(mc.player.getEyePos(), vec);
            Vec3d velocity = mc.player.getVelocity();
            if (velocity.horizontalLengthSquared() >= 0.04) {
                this.lastFlightYaw = Rotation.between(Vec3d.ZERO, velocity).yaw;
            } else if (vec.subtract(mc.player.getEyePos()).horizontalLengthSquared() > 0.5) {
                this.lastFlightYaw = rotation.yaw;
            }

            return this.limitRotation(rotation);
        }
    }

    private Rotation limitRotation(Rotation rotation) {
        BypassProfile data = this.getBypassProfile();
        float value2 = MathHelper.wrapDegrees(rotation.yaw - mc.player.lastYawClient);
        float value3 = rotation.pitch - mc.player.lastPitchClient;
        return new Rotation(
            mc.player.lastYawClient + MathHelper.clamp(value2, -data.yawStep(), data.yawStep()),
            mc.player.lastPitchClient + MathHelper.clamp(value3, -data.pitchStep(), data.pitchStep())
        );
    }

    Vec3d prediction(LivingEntity entity) {
        return entity == this.target ? this.predictedOffset : Vec3d.ZERO;
    }

    @EventHandler
    public void onRender(EventRender3D event) {
        LivingEntity entity = this.getAuraTarget();
        if (entity != null && entity == this.target && this.steering()) {
            Vec3d prediction = this.prediction(entity);
            if (prediction.lengthSquared() != 0.0) {
                Vec3d cameraPos = mc.gameRenderer.getCamera().getCameraPos();
                Vec3d vec = entity.getLerpedPos(event.getTickDelta()).subtract(entity.getEntityPos());
                Box offset = entity.getBoundingBox().offset(vec.add(prediction).subtract(cameraPos));
                Immediate immediate = VertexConsumerProvider.immediate(this.bufferAllocator);
                Matrix4f positionMatrix = event.getMatrixStack().peek().getPositionMatrix();
                int clientColor = ColorUtil.getClientColor1(1);
                int[] ints = new int[]{clientColor, clientColor, clientColor, clientColor};
                EntityEsp.drawBoxFill(
                    immediate.getBuffer(EntityEsp.BOX_FILL_LAYER),
                    positionMatrix,
                    offset.minX,
                    offset.minY,
                    offset.minZ,
                    offset.maxX,
                    offset.maxY,
                    offset.maxZ,
                    ints,
                    38
                );
                immediate.draw(EntityEsp.BOX_FILL_LAYER);
                EntityEsp.drawBoxOutline(
                    immediate.getBuffer(EntityEsp.BOX_LINE_LAYER),
                    positionMatrix,
                    offset.minX,
                    offset.minY,
                    offset.minZ,
                    offset.maxX,
                    offset.maxY,
                    offset.maxZ,
                    ints,
                    255,
                    1000000.0,
                    0.0
                );
                immediate.draw(EntityEsp.BOX_LINE_LAYER);
            }
        }
    }

    void onAuraAttack(LivingEntity entity) {
        if (entity == this.target
            && this.steering()
            && this.shouldPeek(entity)
            && (this.type == Type.APPROACH || this.type == Type.DIVE)) {
            this.startBanking();
        }
    }

    boolean keepsTarget(LivingEntity entity) {
        return this.target == entity && this.trackingRange() > 0.0;
    }

    private boolean shouldPeek(LivingEntity entity) {
        return this.peekAssist.getValue() && (!this.onlyGroundPeek.getValue() || !entity.isGliding());
    }

    private boolean canUseRockets() {
        return this.type != Type.APPROACH && ElytraTargetInventory.hasRockets();
    }

    private void startBanking() {
        this.type = Type.BANK;
        this.bankYaw = this.lastFlightYaw + 45.0F;
        this.bankTicksLeft = this.getBypassProfile().bankTicks();
    }

    private boolean isPausedForEating() {
        return this.pauseWhileEating.getValue() && ElytraTargetInventory.consumingItem();
    }

    private void reset() {
        this.target = null;
        this.type = Type.APPROACH;
        this.rocketCooldown = 0;
        this.glideRetryCooldown = 0;
        this.bankTicksLeft = 0;
        this.lastFlightYaw = 0.0F;
        this.predictedOffset = Vec3d.ZERO;
        this.targetPositions.clear();
    }

    @Environment(EnvType.CLIENT)
    private record BypassProfile(
        float yawStep,
        float pitchStep,
        int rocketInterval,
        double boostBelowSpeed,
        boolean offhandSwap,
        int glideRetryTicks,
        int bankTicks,
        double climbHeight,
        int leadTicks
    ) {
    }

    @Environment(EnvType.CLIENT)
    private static enum Type {
        APPROACH,
        BANK,
        CLIMB,
        DIVE;
    }
}
