package zelesta.topka.features.module.impl.render;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.VertexConsumerProvider.Immediate;
import net.minecraft.client.render.entity.PlayerEntityRenderer;
import net.minecraft.client.render.entity.model.PlayerEntityModel;
import net.minecraft.client.render.entity.state.PlayerEntityRenderState;
import net.minecraft.client.util.BufferAllocator;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.RotationAxis;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import zelesta.topka.features.module.api.Category;
import zelesta.topka.features.module.api.Module;
import zelesta.topka.features.module.api.ModuleInfo;
import zelesta.topka.features.module.api.settings.impl.BooleanSetting;
import zelesta.topka.features.module.api.settings.impl.ColorSetting;
import zelesta.topka.features.module.api.settings.impl.ModeSetting;
import zelesta.topka.features.module.api.settings.impl.SliderSetting;
import zelesta.topka.other.manager.event_impl.EventRender3D;
import zelesta.topka.other.manager.event_impl.EventUpdate;
import zelesta.topka.other.manager.event_impl.WorldLoadEvent;
import zelesta.topka.other.manager.events.orbit.EventHandler;
import zelesta.topka.other.theme.ThemeProvider;
import zelesta.topka.other.utils.colors.ColorUtil;
import zelesta.topka.other.utils.other.Instance;
import zelesta.topka.other.utils.render.GlowSceneRenderer;

@ModuleInfo(
    name = "Ghosted",
    desc = "Player ghost trails",
    category = Category.RENDER
)
@Environment(EnvType.CLIENT)
public class Ghosted extends Module {
    public final ModeSetting trigger = new ModeSetting(this, "Trigger", "Always", "Only jumps");
    public final ModeSetting show = new ModeSetting(this, "Show", "Only me", "Everyone");
    public final BooleanSetting firstPerson = new BooleanSetting(this, "In first person", false);
    public final BooleanSetting fill = new BooleanSetting(this, "Fill", true);
    public final BooleanSetting outline = new BooleanSetting(this, "Outline", true);
    public final ModeSetting colorMode = new ModeSetting(this, "Color", "Theme", "Rainbow", "Custom");
    public final SliderSetting rainbowSpeed = new SliderSetting(this, "Rainbow speed", 1.0F, 0.1F, 4.0F, 0.1F)
        .setVisible(() -> this.colorMode.is("Rainbow"));
    public final ColorSetting customColor = new ColorSetting(this, "Custom color", -39836).setVisible(() -> this.colorMode.is("Custom"));
    public final BooleanSetting glow = new BooleanSetting(this, "Glow", true);
    public final SliderSetting glowRadius = new SliderSetting(this, "Glow radius", 0.45F, 0.05F, 1.0F, 0.05F)
        .setVisible(this.glow::getValue);
    public final SliderSetting glowStrength = new SliderSetting(this, "Glow strength", 1.8F, 0.0F, 4.0F, 0.05F)
        .setVisible(this.glow::getValue);
    public final SliderSetting lifetime = new SliderSetting(this, "Lifetime", 1500.0F, 500.0F, 3000.0F, 50.0F);
    private static final long RECORD_DURATION = 500L;
    private static final double MIN_FRAME_DISTANCE = 0.09;
    private static final int MAX_GHOSTS = 10;
    private static final int PART_COUNT = 6;
    private static final int POSE_COMPONENTS = 6;
    public static final int POSE_FLOATS = 37;
    private static final float PLAYER_SCALE = 0.9375F;
    private static final float MODEL_Y_OFFSET = 1.501F;
    private static final float PIXEL_SCALE = 0.0625F;
    private static final float[][] PART_BOXES = new float[][]{
        {-4.0F, -8.0F, -4.0F, 4.0F, 0.0F, 4.0F},
        {-4.0F, 0.0F, -2.0F, 4.0F, 12.0F, 2.0F},
        {-3.0F, -2.0F, -2.0F, 1.0F, 10.0F, 2.0F},
        {-1.0F, -2.0F, -2.0F, 3.0F, 10.0F, 2.0F},
        {-2.0F, 0.0F, -2.0F, 2.0F, 12.0F, 2.0F},
        {-2.0F, 0.0F, -2.0F, 2.0F, 12.0F, 2.0F}
    };
    private static final float[][] PART_PIVOTS = new float[][]{
        {0.0F, 0.0F, 0.0F}, {0.0F, 0.0F, 0.0F}, {-5.0F, 2.0F, 0.0F}, {5.0F, 2.0F, 0.0F}, {-1.9F, 12.0F, 0.0F}, {1.9F, 12.0F, 0.0F}
    };
    private static final Map<Integer, float[]> CAPTURED_POSES = new ConcurrentHashMap<>();
    private final Map<UUID, ArrayDeque<Particle>> trails = new ConcurrentHashMap<>();
    private final Map<UUID, Vec3d> lastPositions = new ConcurrentHashMap<>();
    private final BufferAllocator bufferAllocator = new BufferAllocator(32768);
    private static final float FILL_ALPHA_SCALE = 0.4F;

    public static Ghosted get() {
        return Instance.get(Ghosted.class);
    }

    @Override
    public void onDisable() {
        super.onDisable();
        this.clearRecords();
    }

    @EventHandler
    public void onWorldLoad(WorldLoadEvent event) {
        this.clearRecords();
    }

    private void clearRecords() {
        this.trails.clear();
        this.lastPositions.clear();
        CAPTURED_POSES.clear();
    }

    public void spawnGhost(PlayerEntity player) {
        if (mc.world != null) {
            ArrayDeque<Particle> ifAbsent = this.trails.computeIfAbsent(UUID.randomUUID(), uuid -> new ArrayDeque<>());
            ifAbsent.addLast(new Particle(player.getEntityPos(), poseOrNeutral(player), System.currentTimeMillis()));

            while (ifAbsent.size() > 10) {
                ifAbsent.removeFirst();
            }
        }
    }

    public void clearGhosts() {
        this.trails.clear();
    }

    public void clearGhosts(UUID uuid) {
        this.trails.remove(uuid);
    }

    public static void onModelPosed(PlayerEntityRenderState playerEntityRenderState, PlayerEntityModel playerEntityModel) {
        if (CAPTURED_POSES.size() > 512) {
            CAPTURED_POSES.clear();
        }

        float[] floats = new float[37];
        floats[0] = playerEntityRenderState.bodyYaw;
        storePartPose(floats, 0, playerEntityModel.head);
        storePartPose(floats, 1, playerEntityModel.body);
        storePartPose(floats, 2, playerEntityModel.rightArm);
        storePartPose(floats, 3, playerEntityModel.leftArm);
        storePartPose(floats, 4, playerEntityModel.rightLeg);
        storePartPose(floats, 5, playerEntityModel.leftLeg);
        CAPTURED_POSES.put(playerEntityRenderState.id, floats);
    }

    private static void storePartPose(float[] floats, int i, ModelPart modelPart) {
        int i2 = 1 + i * 6;
        floats[i2] = modelPart.originX;
        floats[i2 + 1] = modelPart.originY;
        floats[i2 + 2] = modelPart.originZ;
        floats[i2 + 3] = modelPart.pitch;
        floats[i2 + 4] = modelPart.yaw;
        floats[i2 + 5] = modelPart.roll;
    }

    private static float[] createPose(float f) {
        float[] floats = new float[37];
        floats[0] = f;

        for (int i = 0; i < 6; i++) {
            System.arraycopy(PART_PIVOTS[i], 0, floats, 1 + i * 6, 3);
        }

        return floats;
    }

    public static float[] poseOf(PlayerEntity player) {
        if (player == mc.player && mc.options.getPerspective().isFirstPerson()) {
            setupModelAngles((AbstractClientPlayerEntity)player);
        }

        return CAPTURED_POSES.get(player.getId());
    }

    public static float[] poseOrNeutral(PlayerEntity player) {
        float[] poseOf2 = poseOf(player);
        return poseOf2 != null ? poseOf2.clone() : createPose(player.getBodyYaw());
    }

    private static void setupModelAngles(AbstractClientPlayerEntity entity) {
        if (mc.getEntityRenderDispatcher().getRenderer(entity) instanceof PlayerEntityRenderer playerEntityRenderer) {
            PlayerEntityRenderState andUpdateRenderState = (PlayerEntityRenderState)playerEntityRenderer.getAndUpdateRenderState(entity, mc.getRenderTickCounter().getTickProgress(false));
            PlayerEntityModel model = (PlayerEntityModel)playerEntityRenderer.getModel();
            model.setAngles(andUpdateRenderState);
        }
    }

    @EventHandler
    public void onUpdate(EventUpdate event) {
        if (mc.player != null && mc.world != null) {
            long currentTimeMillis = System.currentTimeMillis();
            long longValue = this.lifetime.getValue().longValue();
            Iterator<Entry<UUID, ArrayDeque<Particle>>> iterator = this.trails.entrySet().iterator();

            while (iterator.hasNext()) {
                ArrayDeque<Particle> arrayDeque = iterator.next().getValue();
                arrayDeque.removeIf(particle -> currentTimeMillis - particle.born() > longValue);
                if (arrayDeque.isEmpty()) {
                    iterator.remove();
                }
            }

            for (AbstractClientPlayerEntity player : mc.world.getPlayers()) {
                UUID uuid = player.getUuid();
                if (player.isDead()) {
                    this.lastPositions.remove(uuid);
                } else if (player != mc.player && !this.show.is("Everyone")) {
                    this.lastPositions.remove(uuid);
                } else {
                    Vec3d entityPos = player.getEntityPos();
                    Vec3d vec = this.lastPositions.put(uuid, entityPos);
                    boolean flag;
                    if (this.trigger.is("Only jumps")) {
                        flag = !player.isOnGround() && player.getVelocity().y > 0.0;
                    } else {
                        flag = vec != null && vec.squaredDistanceTo(entityPos) > MIN_FRAME_DISTANCE;
                    }

                    if (flag) {
                        ArrayDeque<Particle> ifAbsent = this.trails.computeIfAbsent(uuid, uuid2 -> new ArrayDeque<>());
                        Particle particle2 = ifAbsent.peekLast();
                        if (particle2 == null || currentTimeMillis - particle2.born() >= RECORD_DURATION) {
                            ifAbsent.addLast(new Particle(vec != null ? vec : entityPos, poseOrNeutral(player), currentTimeMillis));

                            while (ifAbsent.size() > 10) {
                                ifAbsent.removeFirst();
                            }
                        }
                    }
                }
            }

            this.lastPositions.keySet().removeIf(uuid3 -> mc.world.getPlayerByUuid(uuid3) == null);
        } else {
            this.clearRecords();
        }
    }

    @EventHandler
    public void onRender(EventRender3D event) {
        if (mc.player != null && mc.world != null && !this.trails.isEmpty()) {
            if (this.fill.getValue() || this.outline.getValue()) {
                long now = System.currentTimeMillis();
                long lifetime = this.lifetime.getValue().longValue();
                boolean isFirstPerson = mc.options.getPerspective().isFirstPerson();
                Vec3d cameraPos = mc.gameRenderer.getCamera().getCameraPos();
                int i2 = switch (this.colorMode.getValue()) {
                    case "Rainbow" -> ColorUtil.getGlobalRainbow(this.rainbowSpeed.getValue());
                    case "Custom" -> this.customColor.getValue();
                    default -> ThemeProvider.getVisualColor();
                };
                MatrixStack matrixStack = event.getMatrixStack();
                Immediate immediate = VertexConsumerProvider.immediate(this.bufferAllocator);
                GlowSceneRenderer glowSceneRenderer = null;
                if (this.glow.getValue()) {
                    glowSceneRenderer = GlowSceneRenderer.getInstance();
                    glowSceneRenderer.captureBefore();
                }

                List<Particle> particles = new ArrayList<>();

                for (Entry<UUID, ArrayDeque<Particle>> entry : this.trails.entrySet()) {
                    boolean flag2 = mc.player.getUuid().equals(entry.getKey());
                    if (!flag2 || !isFirstPerson || this.firstPerson.getValue()) {
                        for (Particle particle : entry.getValue()) {
                            float f = (float)(now - particle.born()) / (float)lifetime;
                            int i3 = (int)(200.0F * (1.0F - f));
                            if (i3 >= 10) {
                                particles.add(particle);
                                this.drawGhost(matrixStack, immediate, cameraPos, particle, BabyMod.scaleFor(flag2), i2, i3);
                            }
                        }
                    }
                }

                immediate.draw();
                if (glowSceneRenderer != null && !particles.isEmpty()) {
                    glowSceneRenderer.finishSolid(i2, this.glowRadius.getValue(), this.glowStrength.getValue(), 1.2F, 1.0F);
                }
            }
        }
    }

    private void drawGhost(MatrixStack matrices, Immediate immediate, Vec3d vec, Particle particle, float f, int i, int i2) {
        drawPose(matrices, immediate, vec, particle.position(), particle.pose(), f, i, i2, this.fill.getValue(), this.outline.getValue());
    }

    public static void drawPose(
        MatrixStack matrices, Immediate immediate, Vec3d vec, Vec3d vec2, float[] floats, float x, int i, int i2, boolean flag, boolean flag2
    ) {
        int[] ints = new int[]{i, i, i, i};
        matrices.push();
        matrices.translate(vec2.x - vec.x, vec2.y - vec.y, vec2.z - vec.z);
        matrices.scale(x, x, x);
        matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(180.0F - floats[0]));
        matrices.scale(-0.9375F, -0.9375F, PLAYER_SCALE);
        matrices.translate(0.0F, -1.501F, 0.0F);
        if (flag) {
            drawModelParts(matrices, immediate.getBuffer(EntityEsp.BOX_FILL_LAYER), floats, ints, Math.round(i2 * FILL_ALPHA_SCALE), true);
        }

        if (flag2) {
            drawModelParts(matrices, immediate.getBuffer(EntityEsp.BOX_LINE_LAYER), floats, ints, i2, false);
        }

        matrices.pop();
    }

    private static void drawModelParts(MatrixStack matrices, VertexConsumer vertexConsumer, float[] floats, int[] ints, int i, boolean flag) {
        for (int j = 0; j < 6; j++) {
            int i2 = 1 + j * 6;
            matrices.push();
            matrices.translate(floats[i2] * 0.0625F, floats[i2 + 1] * 0.0625F, floats[i2 + 2] * 0.0625F);
            matrices.multiply(new Quaternionf().rotationZYX(floats[i2 + 5], floats[i2 + 4], floats[i2 + 3]));
            float[] floats2 = PART_BOXES[j];
            drawBox(
                vertexConsumer,
                matrices.peek().getPositionMatrix(),
                floats2[0] * 0.0625F,
                floats2[1] * 0.0625F,
                floats2[2] * 0.0625F,
                floats2[3] * 0.0625F,
                floats2[4] * 0.0625F,
                floats2[5] * 0.0625F,
                ints,
                i,
                flag
            );
            matrices.pop();
        }
    }

    private static void drawBox(
        VertexConsumer vertexConsumer,
        Matrix4f matrix4f,
        float f,
        float f2,
        float f3,
        float f4,
        float f5,
        float f6,
        int[] ints,
        int i,
        boolean flag
    ) {
        if (flag) {
            EntityEsp.drawBoxFill(vertexConsumer, matrix4f, f, f2, f3, f4, f5, f6, ints, i);
        } else {
            EntityEsp.drawBoxOutline(vertexConsumer, matrix4f, f, f2, f3, f4, f5, f6, ints, i, 10.0, 0.01);
        }
    }

    @Environment(EnvType.CLIENT)
    private record Particle(Vec3d position, float[] pose, long born) {
    }
}
