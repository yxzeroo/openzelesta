package zelesta.topka.features.module.impl.combat;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.VertexConsumerProvider.Immediate;
import net.minecraft.client.util.BufferAllocator;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.PlayerInput;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;
import zelesta.topka.features.module.api.Category;
import zelesta.topka.features.module.api.Module;
import zelesta.topka.features.module.api.ModuleInfo;
import zelesta.topka.features.module.api.settings.impl.BooleanSetting;
import zelesta.topka.features.module.api.settings.impl.ModeSetting;
import zelesta.topka.features.module.api.settings.impl.MultiBooleanSetting;
import zelesta.topka.features.module.api.settings.impl.SliderSetting;
import zelesta.topka.features.module.impl.movement.Speed;
import zelesta.topka.features.module.impl.render.EntityEsp;
import zelesta.topka.other.manager.event_impl.EventMoveInput;
import zelesta.topka.other.manager.event_impl.EventRender3D;
import zelesta.topka.other.manager.event_impl.EventUpdate;
import zelesta.topka.other.manager.event_impl.WorldLoadEvent;
import zelesta.topka.other.manager.events.orbit.EventHandler;
import zelesta.topka.other.utils.other.Instance;
import zelesta.topka.other.utils.player.MoveUtil;

@ModuleInfo(
    name = "Target Strafe",
    desc = "Orbits aura target",
    category = Category.COMBAT
)
@Environment(EnvType.CLIENT)
public class TargetStrafe extends Module {
    public final ModeSetting style = new ModeSetting(this, "Style", "Basic", "Strafe", "Circle", "Grim", "Matrix", "HvH");
    public final SliderSetting flipDelay = new SliderSetting(this, "Flip delay", 3.0F, 1.0F, 8.0F, 0.5F)
        .setVisible(() -> this.style.is("Strafe"));
    public final BooleanSetting flipOnHit = new BooleanSetting(this, "Flip on hit", true).setVisible(() -> this.style.is("Strafe"));
    public final SliderSetting radius = new SliderSetting(this, "Radius", 1.0F, 0.0F, 3.0F, 0.1F).setVisible(() -> this.style.is("Circle"));
    public final BooleanSetting circleJump = new BooleanSetting(this, "Auto jump", true).setVisible(() -> this.style.is("Circle"));
    public final BooleanSetting showCircle = new BooleanSetting(this, "Show circle", true).setVisible(() -> this.style.is("Circle"));
    public final ModeSetting walkPoint = new ModeSetting(this, "Walk point", "Cube", "Center", "Circle")
        .setVisible(() -> this.style.is("Grim"));
    public final SliderSetting grimRadius = new SliderSetting(this, "Walk radius", 0.87F, 0.1F, 1.5F, 0.01F)
        .setVisible(() -> this.style.is("Grim"));
    public final SliderSetting matrixRadius = new SliderSetting(this, "Orbit radius", 2.5F, 0.1F, 7.0F, 0.1F)
        .setVisible(() -> this.style.is("Matrix"));
    public final ModeSetting typeMatrix = new ModeSetting(this, "Matrix point", "Circle", "Cube").setVisible(() -> this.style.is("Matrix"));
    public final SliderSetting matrixSpeed = new SliderSetting(this, "Orbit speed", 0.3F, 0.1F, 1.0F, 0.01F)
        .setVisible(() -> this.style.is("Matrix"));
    public final MultiBooleanSetting options = new MultiBooleanSetting(
        this,
        "Options",
        new BooleanSetting("Auto jump", true),
        new BooleanSetting("Only while pressing", false),
        new BooleanSetting("Front", false),
        new BooleanSetting("Direction mode", false)
    );
    public final ModeSetting directionMode = new ModeSetting(this, "Direction", "Clockwise", "Counter Clockwise", "Random")
        .setVisible(() -> this.options.getValue("Direction mode"));
    private int strafeSign = 1;
    private int ticksSinceFlip;
    private boolean reversed;
    private long lastFlipTime;
    private int cornerIndex;
    private double orbitAngle = Double.NaN;
    private int lastHitCount;
    private final BufferAllocator bufferAllocator = new BufferAllocator(16384);

    public static TargetStrafe get() {
        return Instance.get(TargetStrafe.class);
    }

    @Override
    public void onDisable() {
        super.onDisable();
        this.reset();
        this.bufferAllocator.clear();
    }

    @EventHandler
    public void onWorldLoad(WorldLoadEvent event) {
        this.reset();
    }

    private void reset() {
        this.strafeSign = 1;
        this.ticksSinceFlip = 0;
        this.reversed = false;
        this.cornerIndex = 0;
        this.orbitAngle = Double.NaN;
        this.lastHitCount = 0;
    }

    boolean ownsMovement() {
        return this.isEnabled() && AttackAura.target != null && AttackAura.get().isEnabled() && !Speed.isTPAuraActive() && this.isMovementAllowed();
    }

    private boolean isDirectStyle() {
        return this.style.is("Basic") || this.style.is("HvH");
    }

    boolean holdsForwardAndJump() {
        return this.ownsMovement()
            && this.isDirectStyle()
            && mc.player != null
            && !mc.player.hasVehicle()
            && !mc.player.getAbilities().flying
            && !mc.player.isGliding();
    }

    private boolean isMovementAllowed() {
        return !this.options.getValue("Only while pressing")
            ? true
            : mc.options.forwardKey.isPressed()
                || mc.options.backKey.isPressed()
                || mc.options.leftKey.isPressed()
                || mc.options.rightKey.isPressed();
    }

    private int getDirection() {
        if (this.options.getValue("Direction mode") && this.directionMode.is("Random")) {
            return System.currentTimeMillis() / 3000L % 2L == 0L ? 1 : -1;
        } else if (this.options.getValue("Direction mode")) {
            return this.directionMode.is("Counter Clockwise") ? -1 : 1;
        } else {
            return this.reversed ? -1 : 1;
        }
    }

    @EventHandler(
        priority = 250
    )
    public void onMoveInput(EventMoveInput event) {
        if (mc.player == null || mc.world == null || !this.ownsMovement()) {
            this.ticksSinceFlip = 0;
            this.orbitAngle = Double.NaN;
        } else if (!event.isFixed()) {
            if (this.isDirectStyle()) {
                if (this.holdsForwardAndJump()) {
                    event.setForward(1.0F);
                    if (this.style.is("HvH")) {
                        event.setStrafe(0.0F);
                    }

                    PlayerInput input = event.getInput();
                    event.setInput(
                        new PlayerInput(
                            input.forward(),
                            input.backward(),
                            input.left(),
                            input.right(),
                            true,
                            input.sneak(),
                            !AttackAura.get().isSprintPaused()
                        )
                    );
                    event.setJumpManaged(true);
                    this.remapToAuraYaw(event);
                    event.setFixed(true);
                }
            } else if (this.style.is("Circle")) {
                this.strafeAroundTarget(event);
            } else {
                event.setFixed(true);
                if (this.style.is("Grim")) {
                    this.strafeGrim(event);
                } else if (this.style.is("Matrix")) {
                    if (mc.player.isOnGround() && (this.options.getValue("Auto jump") || this.isReadyToCritJump())) {
                        this.forceJump(event);
                    }
                } else {
                    int hitCount = AttackAura.get().hitCount;
                    if (event.getStrafe() != 0.0F) {
                        this.strafeSign = event.getStrafe() > 0.0F ? 1 : -1;
                        this.ticksSinceFlip = 0;
                    } else if (mc.player.horizontalCollision
                        || ++this.ticksSinceFlip >= this.flipDelay.getValue().intValue() * 20
                        || this.flipOnHit.getValue() && hitCount != this.lastHitCount) {
                        this.strafeSign = -this.strafeSign;
                        this.ticksSinceFlip = 0;
                    }

                    this.lastHitCount = hitCount;
                    event.setForward(1.0F);
                    event.setStrafe(this.strafeSign);
                    this.remapToAuraYaw(event);
                    if (this.isReadyToCritJump()) {
                        this.forceJump(event);
                    }
                }
            }
        }
    }

    @EventHandler
    public void onUpdate(EventUpdate event) {
        if (mc.player != null && mc.world != null && this.style.is("Matrix")) {
            LivingEntity target = AttackAura.target;
            if (target != null && this.ownsMovement()) {
                float matrixRadius = this.matrixRadius.getValue();
                Vec3d entityPos = mc.player.getEntityPos();
                Vec3d entityPos2 = target.getEntityPos();
                if (this.options.getValue("Front")) {
                    float headYaw = target.getHeadYaw();
                    Vec3d vec = new Vec3d(
                        entityPos2.x - Math.sin(Math.toRadians(headYaw)) * matrixRadius * this.getDirection(),
                        entityPos.y,
                        entityPos2.z + Math.cos(Math.toRadians(headYaw)) * matrixRadius * this.getDirection()
                    );
                    this.setMatrixVelocity(entityPos, vec.x, vec.z);
                } else if (this.typeMatrix.is("Cube")) {
                    double d = matrixRadius;
                    Vec3d[] vecs = new Vec3d[]{
                        new Vec3d(entityPos2.x - d, entityPos.y, entityPos2.z - d),
                        new Vec3d(entityPos2.x - d, entityPos.y, entityPos2.z + d),
                        new Vec3d(entityPos2.x + d, entityPos.y, entityPos2.z + d),
                        new Vec3d(entityPos2.x + d, entityPos.y, entityPos2.z - d)
                    };
                    if (entityPos.squaredDistanceTo(vecs[this.cornerIndex]) < 0.25) {
                        this.cornerIndex = (this.cornerIndex + (this.getDirection() > 0 ? 1 : 3)) % 4;
                    }

                    Vec3d vec2 = vecs[this.cornerIndex];
                    this.setMatrixVelocity(entityPos, vec2.x, vec2.z);
                } else {
                    if (Double.isNaN(this.orbitAngle)) {
                        this.orbitAngle = Math.atan2(entityPos.z - entityPos2.z, entityPos.x - entityPos2.x);
                    }

                    this.orbitAngle = this.orbitAngle + this.getDirection() * this.matrixSpeed.getValue() / Math.max(entityPos.distanceTo(entityPos2), (double)matrixRadius);
                    this.setMatrixVelocity(entityPos, entityPos2.x + matrixRadius * Math.cos(this.orbitAngle), entityPos2.z + matrixRadius * Math.sin(this.orbitAngle));
                }
            } else {
                this.orbitAngle = Double.NaN;
            }
        }
    }

    private void strafeGrim(EventMoveInput event) {
        LivingEntity target = AttackAura.target;
        Vec3d entityPos = mc.player.getEntityPos();
        Vec3d vec = target.getEntityPos().add(AttackAura.get().targetMotion);
        float grimRadius = this.grimRadius.getValue();
        if (mc.player.horizontalCollision && System.currentTimeMillis() - this.lastFlipTime > 500L) {
            this.flipDirection();
        }

        int direction = this.getDirection();
        Vec3d vec2;
        if (this.options.getValue("Front")) {
            float headYaw = target.getHeadYaw();
            vec2 = new Vec3d(
                vec.x - Math.sin(Math.toRadians(headYaw)) * grimRadius * direction, entityPos.y, vec.z + Math.cos(Math.toRadians(headYaw)) * grimRadius * direction
            );
        } else if (this.walkPoint.is("Cube")) {
            double d = grimRadius;
            Vec3d[] vecs = new Vec3d[]{
                new Vec3d(vec.x + d, entityPos.y, vec.z + d),
                new Vec3d(vec.x - d, entityPos.y, vec.z + d),
                new Vec3d(vec.x - d, entityPos.y, vec.z - d),
                new Vec3d(vec.x + d, entityPos.y, vec.z - d)
            };
            if (entityPos.squaredDistanceTo(vecs[this.cornerIndex]) < 0.25) {
                this.cornerIndex = (this.cornerIndex + (direction > 0 ? 1 : 3)) % 4;
            }

            vec2 = vecs[this.cornerIndex];
        } else if (this.walkPoint.is("Circle")) {
            double d2 = Math.atan2(entityPos.z - vec.z, entityPos.x - vec.x) + direction * Math.toRadians(40.0);
            vec2 = new Vec3d(vec.x + Math.cos(d2) * grimRadius, entityPos.y, vec.z + Math.sin(d2) * grimRadius);
        } else {
            vec2 = new Vec3d(vec.x, entityPos.y, vec.z);
        }

        Vec3d vec3 = vec2.subtract(entityPos);
        if (Math.hypot(vec3.x, vec3.z) < 0.05) {
            event.setForward(0.0F);
            event.setStrafe(0.0F);
        } else {
            this.steerTowards(event, vec3.x, vec3.z);
        }

        if (this.options.getValue("Auto jump") && this.isReadyToCritJump()) {
            this.forceJump(event);
        }
    }

    private void remapToAuraYaw(EventMoveInput event) {
        AttackAura attackAura = AttackAura.get();
        if (attackAura.usesGrimSilent()) {
            MoveUtil.remapMovement(event, mc.player.getYaw(), attackAura.centerYaw());
        }
    }

    private void steerTowards(EventMoveInput event, double d, double d2) {
        float f = (float)Math.toDegrees(Math.atan2(d2, d)) - 90.0F;
        MoveUtil.setMovementYaw(event, mc.player.getYaw(), f);
    }

    private void setMatrixVelocity(Vec3d vec, double d, double d2) {
        double d3 = d - vec.x;
        double d4 = d2 - vec.z;
        double d5 = Math.hypot(d3, d4);
        if (!(d5 < 0.01)) {
            float f = (float)Math.toDegrees(Math.atan2(d4, d3)) - 90.0F;
            double floatValue = this.matrixSpeed.getValue().floatValue();
            mc.player
                .setVelocity(-Math.sin(Math.toRadians(f)) * floatValue, mc.player.getVelocity().y, Math.cos(Math.toRadians(f)) * floatValue);
        }
    }

    private void strafeAroundTarget(EventMoveInput event) {
        LivingEntity target = AttackAura.target;
        if (mc.player.horizontalCollision) {
            this.flipDirection();
        } else if (System.currentTimeMillis() - this.lastFlipTime > 2600L && Math.random() < 0.01) {
            this.flipDirection();
        }

        float radius = this.radius.getValue();
        if (!(radius <= 0.0F) && (event.getForward() != 0.0F || event.getStrafe() != 0.0F)) {
            Vec3d vec = mc.player.getEyePos().subtract(target.getEyePos());
            double d = Math.hypot(vec.x, vec.z);
            if (!(d < 0.001)) {
                float degrees = (float)Math.toDegrees(Math.atan2(-vec.x, vec.z));
                double d2 = MathHelper.clamp((d - radius) * 12.0, -35.0, 35.0);
                float f2 = degrees + (this.reversed ? 1.0F : -1.0F) * (90.0F + (float)d2);
                MoveUtil.setMovementYaw(event, mc.player.getYaw(), f2);
                event.setFixed(true);
                if (this.circleJump.getValue() && mc.player.isOnGround()) {
                    this.forceJump(event);
                }
            }
        }
    }

    private void flipDirection() {
        this.reversed = !this.reversed;
        this.lastFlipTime = System.currentTimeMillis();
    }

    @EventHandler
    public void onRender3D(EventRender3D event) {
        boolean flag2 = this.showCircle.getValue() && this.style.is("Circle");
        boolean flag3 = this.style.is("Matrix") && mc.player != null && !Double.isNaN(this.orbitAngle);
        if ((flag2 || flag3) && mc.player != null && AttackAura.target != null) {
            LivingEntity target = AttackAura.target;
            float f = flag2 ? this.radius.getValue() : this.matrixRadius.getValue();
            if (!(f <= 0.0F)) {
                Vec3d cameraPos = mc.gameRenderer.getCamera().getCameraPos();
                Vec3d vec = target.getEntityPos().add(target.getVelocity().multiply(event.getTickDelta()));
                Matrix4f positionMatrix = event.getMatrixStack().peek().getPositionMatrix();
                Immediate immediate = VertexConsumerProvider.immediate(this.bufferAllocator);
                VertexConsumer buffer = immediate.getBuffer(EntityEsp.BOX_LINE_LAYER);
                float f2 = (float)(vec.x - cameraPos.x);
                float f3 = (float)(vec.y - cameraPos.y + 0.05);
                float f4 = (float)(vec.z - cameraPos.z);
                int i = -592157441;

                for (int j = 0; j < 40; j++) {
                    double d = j * Math.PI * 2.0 / 40.0;
                    double d2 = (j + 1) * Math.PI * 2.0 / 40.0;
                    float f5 = f2 + (float)(Math.cos(d) * f);
                    float f6 = f4 + (float)(Math.sin(d) * f);
                    float f7 = f2 + (float)(Math.cos(d2) * f);
                    float f8 = f4 + (float)(Math.sin(d2) * f);
                    EntityEsp.drawDashedLineSegment(buffer, positionMatrix, f5, f3, f6, f7, f3, f8, i, i, 1000000.0, 0.0);
                }

                immediate.draw();
            }
        }
    }

    private boolean isReadyToCritJump() {
        return mc.player.isOnGround() && AttackAura.get().ticksUntilCharged() <= AttackAura.jumpCritTicks();
    }

    private void forceJump(EventMoveInput event) {
        PlayerInput input = event.getInput();
        if (!input.jump()) {
            event.setInput(new PlayerInput(input.forward(), input.backward(), input.left(), input.right(), true, input.sneak(), input.sprint()));
        }

        event.setJumpManaged(true);
    }
}
