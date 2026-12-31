package zelesta.topka.features.module.impl.combat;

import java.util.ArrayList;
import java.util.List;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.VertexConsumerProvider.Immediate;
import net.minecraft.client.util.BufferAllocator;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.mob.Monster;
import net.minecraft.entity.mob.SlimeEntity;
import net.minecraft.entity.passive.AnimalEntity;
import net.minecraft.entity.passive.AxolotlEntity;
import net.minecraft.entity.passive.DolphinEntity;
import net.minecraft.entity.passive.FishEntity;
import net.minecraft.entity.passive.GlowSquidEntity;
import net.minecraft.entity.passive.SquidEntity;
import net.minecraft.entity.passive.TurtleEntity;
import net.minecraft.entity.passive.VillagerEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;
import zelesta.engine.Client;
import zelesta.topka.features.module.api.Category;
import zelesta.topka.features.module.api.Module;
import zelesta.topka.features.module.api.ModuleInfo;
import zelesta.topka.features.module.api.settings.impl.BooleanSetting;
import zelesta.topka.features.module.api.settings.impl.ColorSetting;
import zelesta.topka.features.module.api.settings.impl.ModeSetting;
import zelesta.topka.features.module.api.settings.impl.MultiBooleanSetting;
import zelesta.topka.features.module.api.settings.impl.SliderSetting;
import zelesta.topka.features.module.impl.render.EntityEsp;
import zelesta.topka.other.manager.event_impl.AttackEvent;
import zelesta.topka.other.manager.event_impl.EventRender3D;
import zelesta.topka.other.manager.event_impl.EventUpdate;
import zelesta.topka.other.manager.event_impl.WorldLoadEvent;
import zelesta.topka.other.manager.events.orbit.EventHandler;
import zelesta.topka.other.manager.rotation.Rotation;
import zelesta.topka.other.manager.rotation.RotationComponent;
import zelesta.topka.other.utils.aura.CombatUtil;
import zelesta.topka.other.utils.aura.GcdUtil;
import zelesta.topka.other.utils.aura.RayTraceUtil;
import zelesta.topka.other.utils.aura.TriggerUtil;
import zelesta.topka.other.utils.colors.ColorUtil;
import zelesta.topka.other.utils.math.MathUtil;
import zelesta.topka.other.utils.other.Instance;

@ModuleInfo(
    name = "Hitboxes",
    desc = "Draws & snaps hitboxes",
    category = Category.RENDER
)
@Environment(EnvType.CLIENT)
public class Hitboxes extends Module {
    private static final float MAX_RENDER_DISTANCE = 64.0F;
    private static final float ATTACK_REACH = 3.0F;
    private static final EquipmentSlot[] EQUIPMENT_SLOTS = new EquipmentSlot[]{
        EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET
    };
    public final ModeSetting mode = new ModeSetting(this, "Mode", "Classic", "Fake", "Snap5msCrazy");
    public final SliderSetting size = new SliderSetting(this, "Size", 0.3F, 0.0F, 1.0F, 0.1F).setVisible(() -> !this.mode.is("Classic"));
    public final BooleanSetting self = new BooleanSetting("Self", true);
    public final BooleanSetting players = new BooleanSetting("Players", true);
    public final BooleanSetting animals = new BooleanSetting("Animals", true);
    public final BooleanSetting mobs = new BooleanSetting("Mobs", true);
    public final BooleanSetting invisibles = new BooleanSetting("Invisibles", true);
    public final BooleanSetting nakedPlayers = new BooleanSetting("Naked players", true);
    public final BooleanSetting friends = new BooleanSetting("Friends", false);
    public final MultiBooleanSetting targets = new MultiBooleanSetting(
        this, "Targets", this.self, this.players, this.animals, this.mobs, this.invisibles, this.nakedPlayers, this.friends
    );
    public final ModeSetting drawMode = new ModeSetting(this, "Draw", "Outline", "Fill", "Both");
    public final BooleanSetting eyesLine = new BooleanSetting(this, "Eyes line", false);
    public final ModeSetting colorMode = new ModeSetting(this, "Color", "Theme", "Rainbow", "Custom");
    public final ColorSetting customColor = new ColorSetting(this, "Custom color", -16711681).setVisible(() -> this.colorMode.is("Custom"));
    public final SliderSetting rainbowSpeed = new SliderSetting(this, "Rainbow speed", 1.0F, 0.1F, 4.0F, 0.1F)
        .setVisible(() -> this.colorMode.is("Rainbow"));
    public final SliderSetting opacity = new SliderSetting(this, "Opacity", 100.0F, 0.0F, 100.0F, 1.0F);
    public final SliderSetting snapYawSpeed = new SliderSetting(this, "Snap yaw speed", 90.0F, 5.0F, 180.0F, 5.0F)
        .setVisible(() -> this.mode.is("Snap5msCrazy"));
    public final SliderSetting snapPitchSpeed = new SliderSetting(this, "Snap pitch speed", 60.0F, 5.0F, 180.0F, 5.0F)
        .setVisible(() -> this.mode.is("Snap5msCrazy"));
    private final BufferAllocator bufferAllocator = new BufferAllocator(32768);
    private final BufferAllocator lineBufferAllocator = new BufferAllocator(32768);
    private LivingEntity aimTarget;

    public static Hitboxes get() {
        return Instance.get(Hitboxes.class);
    }

    public boolean matches(LivingEntity entity) {
        if (entity == null || entity.isDead()) {
            return false;
        } else if (entity == mc.player) {
            return this.self.getValue();
        } else if (entity instanceof PlayerEntity player) {
            if (Client.get().friendManager().isFriend(player.getName().getString())) {
                return this.friends.getValue();
            } else if (entity.isInvisible()) {
                return this.invisibles.getValue();
            } else {
                return !this.isUnarmored(player)
                    ? this.players.getValue()
                    : this.nakedPlayers.getValue() || this.players.getValue();
            }
        } else if (entity.isInvisible()) {
            return this.invisibles.getValue();
        } else if (entity instanceof Monster || entity instanceof SlimeEntity || entity instanceof VillagerEntity) {
            return this.mobs.getValue();
        } else {
            return this.isPassiveAnimal(entity) ? this.animals.getValue() : false;
        }
    }

    public boolean isHitboxExpanded() {
        return !this.mode.is("Classic");
    }

    private boolean isPassiveAnimal(Entity entity) {
        return entity instanceof AnimalEntity
            || entity instanceof FishEntity
            || entity instanceof SquidEntity
            || entity instanceof GlowSquidEntity
            || entity instanceof DolphinEntity
            || entity instanceof TurtleEntity
            || entity instanceof AxolotlEntity;
    }

    private boolean isUnarmored(PlayerEntity player) {
        for (EquipmentSlot slot : EQUIPMENT_SLOTS) {
            if (!player.getEquippedStack(slot).isEmpty()) {
                return false;
            }
        }

        return true;
    }

    private int getColor() {
        return switch (this.colorMode.getValue()) {
            case "Rainbow" -> ColorUtil.getGlobalRainbow(this.rainbowSpeed.getValue());
            case "Custom" -> this.customColor.getValue();
            default -> ColorUtil.getClientColor1(1);
        };
    }

    @Override
    public void onDisable() {
        super.onDisable();
        this.aimTarget = null;
    }

    @EventHandler
    public void onWorldLoad(WorldLoadEvent event) {
        this.aimTarget = null;
    }

    @EventHandler
    public void onAttack(AttackEvent event) {
        if (this.mode.is("Snap5msCrazy")) {
            if (mc.player != null && mc.world != null) {
                if (event.getTarget() instanceof LivingEntity entity) {
                    if (entity != mc.player) {
                        if (this.isUnderCrosshair(entity) && this.matches(entity)) {
                            if (!this.isAimedAt(entity)) {
                                event.cancel();
                                if (!this.isAuraAttacking()) {
                                    if (CombatUtil.getStrictDistance(entity) <= 3.0) {
                                        this.aimTarget = entity;
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    @EventHandler
    public void onUpdate(EventUpdate event) {
        if (mc.player != null && mc.world != null) {
            LivingEntity livingEntity = this.aimTarget;
            if (livingEntity != null) {
                if (this.mode.is("Snap5msCrazy") && this.isSnapCandidate(livingEntity)) {
                    Vec3d eyePos = mc.player.getEyePos();
                    Vec3d aimPoint = CombatUtil.aimOffset(livingEntity, 3.0, false);
                    Vec3d vec = aimPoint == Vec3d.ZERO ? eyePos.add(CombatUtil.getVector3(livingEntity)) : eyePos.add(aimPoint);
                    Vec3d vec2 = vec.subtract(eyePos);
                    float degrees = (float)Math.toDegrees(Math.atan2(-vec2.x, vec2.z));
                    float f = (float)MathHelper.clamp(-Math.toDegrees(Math.atan2(vec2.y, Math.hypot(vec2.x, vec2.z))), -90.0, 90.0);
                    this.snapRotation(degrees, f);
                    this.tryAssistAttack(livingEntity);
                } else {
                    this.aimTarget = null;
                }
            }
        }
    }

    private boolean isUnderCrosshair(LivingEntity entity) {
        return mc.crosshairTarget instanceof EntityHitResult entityHitResult && entityHitResult.getEntity() == entity;
    }

    private boolean isAimedAt(LivingEntity entity) {
        Vec3d eyePos = mc.player.getEyePos();
        Vec3d to = eyePos.add(RayTraceUtil.getVectorForRotation(mc.player.getPitch(), mc.player.getYaw()).multiply(3.0));
        return entity.getBoundingBox().raycast(eyePos, to).isPresent();
    }

    private boolean isSnapCandidate(LivingEntity entity) {
        return entity != mc.player && entity.isAlive() && !entity.isRemoved() && this.matches(entity) && CombatUtil.getStrictDistance(entity) <= 3.0;
    }

    private boolean isAuraAttacking() {
        AttackAura attackAura = AttackAura.get();
        return attackAura != null && attackAura.isEnabled() && AttackAura.target != null;
    }

    private void snapRotation(float f, float f2) {
        float max = this.snapYawSpeed.getValue();
        float snapPitchSpeed = this.snapPitchSpeed.getValue();
        float value = MathHelper.wrapDegrees(f - mc.player.getYaw());
        float value2 = f2 - mc.player.getPitch();
        float max3 = MathHelper.clamp(Math.abs(value), 0.4F, max);
        float max4 = MathHelper.clamp(Math.abs(value2), 0.4F, snapPitchSpeed);
        float yaw = mc.player.getYaw() + MathHelper.clamp(value, -max3, max3);
        float pitch = MathHelper.clamp(mc.player.getPitch() + MathHelper.clamp(value2, -max4, max4), -90.0F, 90.0F);
        float gcdValue = GcdUtil.getGCDValue();
        yaw -= (yaw - mc.player.getYaw()) % gcdValue;
        pitch -= (pitch - mc.player.getPitch()) % gcdValue;
        RotationComponent.update(
            new Rotation(yaw, pitch), max, Math.max(snapPitchSpeed, max4), MathUtil.randomInt(90, 180), MathUtil.randomInt(90, 180), 2, 15, false
        );
    }

    private void tryAssistAttack(LivingEntity entity) {
        float[] floats = new float[]{3.0F, 0.0F, 3.0F};
        if (TriggerUtil.shouldAttack(entity, true, true, true, 0L, floats)) {
            Runnable[] actions = TriggerUtil.hitShieldBreakTaskForUse(entity, true);
            Runnable[] actions2 = TriggerUtil.skipSilentSprintingTaskForUse(true);
            Runnable action = () -> {
                actions2[0].run();
                actions[0].run();
            };
            Runnable action2 = () -> {
                actions[1].run();
                actions2[1].run();
            };
            TriggerUtil.useEntity(entity, action, action2, Hand.MAIN_HAND, false);
            this.aimTarget = null;
        }
    }

    @EventHandler
    public void onRender(EventRender3D event) {
        if (mc.player != null && mc.world != null) {
            float value = this.isHitboxExpanded() ? this.size.getValue() : 0.0F;
            float tickDelta = event.getTickDelta();
            Vec3d cameraPos = mc.gameRenderer.getCamera().getCameraPos();
            MatrixStack matrixStack = event.getMatrixStack();
            Matrix4f positionMatrix = matrixStack.peek().getPositionMatrix();
            Immediate immediate = VertexConsumerProvider.immediate(this.bufferAllocator);
            Immediate immediate2 = VertexConsumerProvider.immediate(this.lineBufferAllocator);
            int color = this.getColor();
            int i2 = (int)(this.opacity.getValue() * 2.55F);
            boolean flag = false;
            List<Entity> entities = new ArrayList<>();

            for (Entity entity : mc.world.getEntities()) {
                entities.add(entity);
            }

            if (this.self.getValue() && mc.player != null && !entities.contains(mc.player)) {
                entities.add(mc.player);
            }

            for (Entity entity2 : entities) {
                if (entity2 instanceof LivingEntity entity3 && this.matches(entity3)) {
                    float distanceTo = mc.player.distanceTo(entity2);
                    if (!(distanceTo > MAX_RENDER_DISTANCE)) {
                        Vec3d vec = new Vec3d(
                            MathHelper.lerp((double)tickDelta, entity2.lastRenderX, entity2.getX()) - entity2.getX(),
                            MathHelper.lerp((double)tickDelta, entity2.lastRenderY, entity2.getY()) - entity2.getY(),
                            MathHelper.lerp((double)tickDelta, entity2.lastRenderZ, entity2.getZ()) - entity2.getZ()
                        );
                        Box expand = entity2.getBoundingBox().offset(vec).expand(value);
                        boolean flag2 = this.drawMode.is("Fill") || this.drawMode.is("Both");
                        boolean flag3 = this.drawMode.is("Outline") || this.drawMode.is("Both");
                        if (flag2) {
                            EntityEsp.drawBoxFill(
                                immediate.getBuffer(EntityEsp.BOX_FILL_LAYER),
                                positionMatrix,
                                expand.minX - cameraPos.x,
                                expand.minY - cameraPos.y,
                                expand.minZ - cameraPos.z,
                                expand.maxX - cameraPos.x,
                                expand.maxY - cameraPos.y,
                                expand.maxZ - cameraPos.z,
                                new int[]{color, color, color, color},
                                i2 / 3
                            );
                        }

                        if (flag3) {
                            EntityEsp.drawBoxOutline(
                                immediate2.getBuffer(EntityEsp.BOX_LINE_LAYER),
                                positionMatrix,
                                expand.minX - cameraPos.x,
                                expand.minY - cameraPos.y,
                                expand.minZ - cameraPos.z,
                                expand.maxX - cameraPos.x,
                                expand.maxY - cameraPos.y,
                                expand.maxZ - cameraPos.z,
                                new int[]{color, color, color, color},
                                i2,
                                1000000.0,
                                0.0
                            );
                        }

                        if (this.eyesLine.getValue()) {
                            float f2 = (float)(expand.minY - cameraPos.y + entity3.getStandingEyeHeight() * (entity3.isBaby() ? 0.5F : 1.0F));
                            VertexConsumer buffer = immediate2.getBuffer(EntityEsp.BOX_LINE_LAYER);
                            int i3 = ColorUtil.replAlpha(color, i2);
                            EntityEsp.drawDashedLineSegment(
                                buffer,
                                positionMatrix,
                                expand.minX - cameraPos.x,
                                f2,
                                expand.minZ - cameraPos.z,
                                expand.maxX - cameraPos.x,
                                f2,
                                expand.minZ - cameraPos.z,
                                i3,
                                i3,
                                1000000.0,
                                0.0
                            );
                            EntityEsp.drawDashedLineSegment(
                                buffer,
                                positionMatrix,
                                expand.minX - cameraPos.x,
                                f2,
                                expand.maxZ - cameraPos.z,
                                expand.maxX - cameraPos.x,
                                f2,
                                expand.maxZ - cameraPos.z,
                                i3,
                                i3,
                                1000000.0,
                                0.0
                            );
                        }

                        flag = true;
                    }
                }
            }

            if (flag) {
                immediate.draw();
                immediate2.draw();
            }
        }
    }
}
