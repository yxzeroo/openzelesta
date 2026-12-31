package zelesta.topka.features.module.impl.render;

import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.vertex.VertexFormat.DrawMode;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.option.Perspective;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.RenderSetup;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.VertexConsumerProvider.Immediate;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.client.render.WorldRenderer;
import net.minecraft.client.util.BufferAllocator;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvent;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.Identifier;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult.Type;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Direction.Axis;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RotationAxis;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;
import net.minecraft.world.RaycastContext.FluidHandling;
import net.minecraft.world.RaycastContext.ShapeType;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import zelesta.topka.other.manager.event_impl.CameraPositionEvent;
import zelesta.topka.other.manager.event_impl.EventRender3D;
import zelesta.topka.other.manager.event_impl.EventRotation;
import zelesta.topka.other.utils.annotation.IMinecraft;

@Environment(EnvType.CLIENT)
final class AssassinCinematic implements IMinecraft {
    private static final float SWING_START = 0.55F;
    private static final float FIRST_CUT_TIME = 0.64F;
    private static final float CUT_INTERVAL = 0.032F;
    private static final int CUT_COUNT = 5;
    private static final float CUTS_END = 0.8F;
    private static final float SPLIT_TIME = 0.65599996F;
    private static final float RECOVERY_START = 0.92F;
    private static final float SHEATHE_POSE_TIME = 1.07F;
    private static final float ATTACKER_END_TIME = 2.4F;
    private static final float SLOWMO_START = 0.62F;
    private static final float SLOWMO_END_STORY_TIME = 0.84F;
    private static final float SLOWMO_SPEED = 0.3F;
    private static final float VICTIM_LIFT_TIME = 0.22F;
    private static final float SLASH_HEIGHT = 1.15F;
    private static final float PASS_DISTANCE = 0.7F;
    private static final float FLASH_DURATION = 0.05F;
    private static final float SLOWMO_DURATION = 0.73333323F;
    private static final float DURATION = 2.9133332F;
    private static final float CAMERA_BLEND_IN = 0.3F;
    private static final float CAMERA_BLEND_OUT = 0.45F;
    private static final float DASH_DISTANCE = 3.2F;
    private static final float RECOVERY_DRIFT = 0.5F;
    private static final float VICTIM_LIFT_HEIGHT = 1.4F;
    private static final float TRAIL_DURATION = 0.06F;
    private static final float TRAIL_SAMPLE_STEP = 0.006F;
    private static final float AFTERIMAGE_SPACING = 0.035F;
    private static final int AFTERIMAGE_COUNT = 4;
    private static final long PIECES_LIFETIME_MS = 6500L;
    private static final long PIECES_FADE_MS = 1200L;
    private static final double GRAVITY = 0.07;
    private static final float BLADE_LENGTH = 20.0F;
    private static final Vector3f BLADE_TIP = new Vector3f(0.0F, -22.7F, 0.2F);
    private static final Vector3f BLADE_BASE = new Vector3f(0.0F, -2.7F, 0.4F);
    private static final BufferAllocator FIGURE_ALLOCATOR = new BufferAllocator(131072);
    private static final BufferAllocator SOLID_ALLOCATOR = new BufferAllocator(65536);
    private static final BufferAllocator EFFECT_ALLOCATOR = new BufferAllocator(32768);
    private static final RenderPipeline SOLID_PIPELINE = RenderPipelines.register(
        RenderPipeline.builder(RenderPipelines.POSITION_COLOR_SNIPPET)
            .withLocation(Identifier.of("client", "pipeline/kill_effect_assassin_solid"))
            .withVertexFormat(VertexFormats.POSITION_COLOR, DrawMode.QUADS)
            .withCull(false)
            .withDepthTestFunction(DepthTestFunction.LEQUAL_DEPTH_TEST)
            .withDepthWrite(true)
            .withBlend(BlendFunction.TRANSLUCENT)
            .build()
    );
    private static final RenderLayer SOLID_LAYER = RenderLayer.of(
        "kill_effect_assassin_solid", RenderSetup.builder(SOLID_PIPELINE).expectedBufferSize(65536).build()
    );
    private static final float[] IDLE_POSE = new float[]{
        0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, -4.0F, 0.0F, 0.0F, 4.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F
    };
    private static final float[] DRAW_POSE = new float[]{
        -2.5F, 22.0F, -20.0F, -18.0F, 15.0F, 45.0F, 0.0F, -25.0F, -80.0F, 25.0F, 10.0F, 38.0F, 0.0F, -6.0F, -42.0F, 0.0F, 6.0F
    };
    private static final float[] WINDUP_POSE = new float[]{
        -3.5F, 30.0F, -35.0F, -22.0F, 25.0F, 70.0F, -10.0F, -35.0F, -90.0F, 35.0F, 15.0F, 45.0F, 0.0F, -8.0F, -55.0F, 0.0F, 8.0F
    };
    private static final float[] DASH_POSE = new float[]{
        0.0F, 42.0F, 25.0F, -30.0F, -15.0F, -100.0F, 15.0F, -15.0F, 55.0F, 0.0F, 15.0F, 55.0F, 0.0F, -5.0F, -70.0F, 0.0F, 5.0F
    };
    private static final float[] FOLLOW_THROUGH_POSE = new float[]{
        0.0F, 30.0F, 40.0F, -20.0F, -25.0F, -165.0F, 30.0F, -25.0F, 65.0F, 0.0F, 20.0F, 10.0F, 0.0F, -10.0F, -55.0F, 0.0F, 10.0F
    };
    private static final float[] SHEATHE_POSE = new float[]{
        -3.0F, 28.0F, 30.0F, -10.0F, -35.0F, -25.0F, 0.0F, -80.0F, -35.0F, 0.0F, 20.0F, 25.0F, 0.0F, -14.0F, -40.0F, 0.0F, 14.0F
    };
    private static final float[] REST_POSE = new float[]{
        -0.5F, 6.0F, 10.0F, 0.0F, -50.0F, 10.0F, 0.0F, -25.0F, -5.0F, 0.0F, 8.0F, 4.0F, 0.0F, -3.0F, -6.0F, 0.0F, 3.0F
    };
    private static final float[] VICTIM_LIFTED_POSE = new float[]{
        0.0F, -18.0F, 0.0F, -25.0F, 0.0F, -40.0F, 0.0F, -70.0F, -30.0F, 0.0F, 75.0F, 10.0F, 0.0F, -10.0F, -15.0F, 0.0F, 12.0F
    };
    private final KillEffect killEffect;
    private final Vec3d entityPos;
    private final Vec3d attackDirection;
    private final Vec3d cameraSide;
    private final double cameraSideDistance;
    private final float attackerYaw;
    private final int victimId;
    private final SkinnedFigure.Appearance appearance;
    private final SkinnedFigure.Appearance attackerFigure;
    private final boolean cinematicCamera;
    private final long startTime;
    private final List<BodyPiece> pieces = new ArrayList<>();
    private final List<TrailSample> trail = new ArrayList<>();
    private final List<CutFlash> flashes = new ArrayList<>();
    private final boolean bloody;
    private final double startGroundOffset;
    private final double endGroundOffset;
    private Vec3d piecesCenter = new Vec3d(0.0, 2.499999976158142, 0.0);
    private float lastTrailTime = 0.55F;
    private int cutsDone;
    private float yaw;
    private float pitch;
    private long splitAtMillis;
    private boolean swingSoundPlayed;
    private boolean smashSoundPlayed;
    private boolean holdsCamera;
    private Perspective perspective;
    private boolean hudWasHidden;
    private double cameraDistance;

    AssassinCinematic(KillEffect killEffect, LivingEntity entity, boolean cinematicCamera, boolean bloody) {
        this.killEffect = killEffect;
        this.bloody = bloody;
        this.entityPos = entity.getEntityPos();
        Vec3d vec = this.entityPos.subtract(mc.player.getEntityPos());
        Vec3d vec2 = new Vec3d(vec.x, 0.0, vec.z);
        this.attackDirection = vec2.lengthSquared() > 1.0E-4 ? vec2.normalize() : Vec3d.fromPolar(0.0F, mc.player.getYaw());
        this.attackerYaw = (float)Math.toDegrees(Math.atan2(this.attackDirection.x, this.attackDirection.z));
        this.victimId = entity.getId();
        this.appearance = SkinnedFigure.Appearance.of(entity, true);
        this.attackerFigure = SkinnedFigure.Appearance.of(mc.player, false);
        this.cinematicCamera = cinematicCamera;
        this.startTime = System.currentTimeMillis();
        Vec3d vec3 = new Vec3d(-this.attackDirection.z, 0.0, this.attackDirection.x);
        double d = this.clearance(vec3);
        double d2 = this.clearance(vec3.negate());
        this.cameraSide = d >= d2 ? vec3 : vec3.negate();
        this.cameraSideDistance = MathHelper.clamp(Math.max(d, d2) - 0.3, 2.5, 5.0);
        this.startGroundOffset = this.groundOffset(this.attackDirection.multiply(-3.2F));
        this.endGroundOffset = this.groundOffset(this.attackDirection.multiply(3.45F));
        if (cinematicCamera) {
            this.takeCamera();
        }
    }

    boolean hides(Entity entity) {
        return entity.getId() == this.victimId;
    }

    boolean holdsCamera() {
        return this.holdsCamera;
    }

    boolean isFinished() {
        float elapsedSeconds = this.elapsedSeconds();
        return elapsedSeconds >= DURATION && (this.splitAtMillis == 0L || System.currentTimeMillis() - this.splitAtMillis >= PIECES_LIFETIME_MS);
    }

    void close() {
        this.releaseCamera();
    }

    void tick() {
        float elapsedSeconds = this.elapsedSeconds();
        float storyTime2 = storyTime(elapsedSeconds);
        float f3 = elapsedSeconds >= 0.62F && elapsedSeconds < 1.3533332F ? 0.3F : 1.0F;
        if (!this.swingSoundPlayed && storyTime2 >= 0.55F) {
            this.swingSoundPlayed = true;
            this.playSound(SoundEvents.ENTITY_PLAYER_ATTACK_SWEEP, 1.0F, 0.75F);
            this.playSound(SoundEvents.ENTITY_BREEZE_WHIRL, 0.7F, 1.6F);
        }

        if (this.splitAtMillis == 0L && storyTime2 >= 0.65599996F) {
            this.sliceVictim();
        }

        while (this.cutsDone < 5 && storyTime2 >= cutTime(this.cutsDone)) {
            this.performCut(this.cutsDone++);
        }

        if (!this.smashSoundPlayed && storyTime2 >= 1.02F) {
            this.smashSoundPlayed = true;
            this.playSound(SoundEvents.ITEM_MACE_SMASH_GROUND, 0.35F, 1.5F);
        }

        int bloodTint = this.killEffect.bloodTint();
        Vec3d zero = Vec3d.ZERO;

        for (BodyPiece helper : this.pieces) {
            this.updatePiece(helper, f3, bloodTint);
            zero = zero.add(helper.pos);
        }

        if (!this.pieces.isEmpty()) {
            this.piecesCenter = zero.multiply(1.0 / this.pieces.size()).add(0.0, 0.3, 0.0);
        }

        if (elapsedSeconds >= DURATION) {
            this.releaseCamera();
        }
    }

    void applyCamera(CameraPositionEvent event) {
        float elapsedSeconds = this.elapsedSeconds();
        float delta = this.cameraBlend(elapsedSeconds);
        if (!(delta <= 0.0F)) {
            event.setPos(this.vanillaCameraPos(event.getPos()).lerp(this.cinematicCameraPos(storyTime(elapsedSeconds)), delta));
        }
    }

    void applyRotation(EventRotation event) {
        this.yaw = event.getYaw();
        this.pitch = event.getPitch();
        float elapsedSeconds = this.elapsedSeconds();
        float delta = this.cameraBlend(elapsedSeconds);
        if (!(delta <= 0.0F)) {
            float storyTime2 = storyTime(elapsedSeconds);
            Vec3d vec = this.cameraTarget(storyTime2).subtract(this.cinematicCameraPos(storyTime2));
            float degrees = (float)Math.toDegrees(Math.atan2(-vec.x, vec.z));
            float end = (float)(-Math.toDegrees(Math.atan2(vec.y, Math.sqrt(vec.x * vec.x + vec.z * vec.z))));
            boolean flag6 = this.perspective == Perspective.THIRD_PERSON_FRONT;
            float start = flag6 ? this.yaw + 180.0F : this.yaw;
            float start2 = flag6 ? -this.pitch : this.pitch;
            event.setYaw(MathHelper.lerpAngleDegrees(delta, start, degrees));
            event.setPitch(MathHelper.lerp(delta, start2, end));
        }
    }

    private Vec3d vanillaCameraPos(Vec3d start) {
        if (this.perspective != null && !this.perspective.isFirstPerson()) {
            Vec3d vec = Vec3d.fromPolar(this.pitch, this.yaw);
            Vec3d vec2 = this.perspective == Perspective.THIRD_PERSON_FRONT ? vec : vec.negate();
            Vec3d end = start.add(vec2.multiply(this.cameraDistance));
            BlockHitResult blockHitResult = mc.world.raycast(new RaycastContext(start, end, ShapeType.VISUAL, FluidHandling.NONE, mc.player));
            return blockHitResult.getType() == Type.BLOCK ? blockHitResult.getPos().subtract(vec2.multiply(0.1)) : end;
        } else {
            return start;
        }
    }

    void render(EventRender3D event, int i) {
        float storyTime2 = storyTime(this.elapsedSeconds());
        float tickDelta = event.getTickDelta();
        Vec3d cameraPos = mc.gameRenderer.getCamera().getCameraPos();
        int lightmapCoordinates = WorldRenderer.getLightmapCoordinates(mc.world, BlockPos.ofFloored(this.entityPos.add(0.0, 1.0, 0.0)));
        MatrixStack matrixStack = event.getMatrixStack();
        matrixStack.push();
        matrixStack.translate(this.entityPos.x - cameraPos.x, this.entityPos.y - cameraPos.y, this.entityPos.z - cameraPos.z);
        Immediate immediate = VertexConsumerProvider.immediate(FIGURE_ALLOCATOR);
        Immediate immediate2 = VertexConsumerProvider.immediate(SOLID_ALLOCATOR);
        Immediate immediate3 = VertexConsumerProvider.immediate(EFFECT_ALLOCATOR);
        VertexConsumer buffer = immediate2.getBuffer(SOLID_LAYER);
        VertexConsumer vertexConsumer = immediate3.getBuffer(KillEffect.FX_LAYER);
        if (this.pieces.isEmpty()) {
            this.renderFigure(
                matrixStack,
                immediate,
                buffer,
                this.appearance,
                this.victimOffset(storyTime2),
                this.victimYaw(storyTime2),
                this.victimPose(storyTime2),
                -1,
                lightmapCoordinates,
                false,
                0.0F
            );
        } else {
            this.renderPieces(matrixStack, immediate, buffer, tickDelta, lightmapCoordinates);
        }

        if (storyTime2 < 2.4F) {
            this.renderAttacker(matrixStack, immediate, buffer, vertexConsumer, storyTime2, i, lightmapCoordinates);
        }

        this.sampleTrail(storyTime2);
        this.renderTrail(vertexConsumer, matrixStack.peek().getPositionMatrix(), storyTime2, i);
        this.renderFlashes(vertexConsumer, matrixStack.peek().getPositionMatrix(), storyTime2, i);
        immediate.draw();
        immediate2.draw();
        immediate3.draw();
        matrixStack.pop();
    }

    private void renderAttacker(MatrixStack matrices, Immediate immediate, VertexConsumer vertexConsumer, VertexConsumer vertexConsumer2, float f, int i, int i2) {
        float f2 = smoothStep(f / 0.12F) * (1.0F - smoothStep((f - 2.0F) / 0.4000001F));
        float f3 = this.bloody ? Math.min(1.0F, this.cutsDone / 2.0F) : 0.0F;
        float f4 = 1.0F - smoothStep((f - 0.92F) / 0.25F);
        if (f > 0.55F && f4 > 0.0F) {
            for (int j = 4; j >= 1; j--) {
                float f5 = f - j * 0.035F;
                if (!(f5 < 0.55F)) {
                    int i3 = (int)(70.0F * (1.0F - j / 5.0F) * f4 * f2);
                    int i4 = SkinnedFigure.withAlpha(i, i3);
                    this.renderFigure(matrices, immediate, vertexConsumer, this.attackerFigure, this.attackerOffset(f5), this.attackerYaw, attackerPose(f5), i4, i2, true, f3);
                }
            }
        }

        this.renderFigure(
            matrices,
            immediate,
            vertexConsumer,
            this.attackerFigure,
            this.attackerOffset(f),
            this.attackerYaw,
            attackerPose(f),
            SkinnedFigure.withAlpha(-1, (int)(255.0F * f2)),
            i2,
            true,
            f3
        );
        float f6 = smoothStep((f - 0.55F + 0.1F) / 0.1F) * (1.0F - smoothStep((f - 0.92F) / 0.35F)) * f2;
        if (f6 > 0.01F) {
            Matrix4f matrix4f = new Matrix4f(matrices.peek().getPositionMatrix()).mul(this.bladeTransform(f));
            drawBladeGlow(vertexConsumer2, matrix4f, i, (int)(220.0F * f6));
        }
    }

    private void renderFigure(
        MatrixStack matrices,
        Immediate immediate,
        VertexConsumer vertexConsumer,
        SkinnedFigure.Appearance data,
        Vec3d vec,
        float deg,
        float[] floats,
        int argb,
        int i2,
        boolean flag6,
        float f2
    ) {
        for (SkinnedFigure.Limb limb : SkinnedFigure.Limb.values()) {
            matrices.push();
            this.applyModelTransform(matrices, vec, deg);
            SkinnedFigure.applyLimbTransform(matrices, floats, limb, data.slim());
            SkinnedFigure.drawFragment(matrices, immediate, data, limb, 0.0F, 1.0F, i2, argb);
            if (limb == SkinnedFigure.Limb.RIGHT_ARM) {
                if (flag6) {
                    applyGripTransform(matrices);
                    drawKatana(vertexConsumer, matrices.peek().getPositionMatrix(), argb >>> 24, f2);
                } else {
                    SkinnedFigure.drawHeldItem(matrices, immediate, data.mainHand(), -limb.height * 0.5F, i2, argb);
                }
            } else if (limb == SkinnedFigure.Limb.LEFT_ARM) {
                SkinnedFigure.drawHeldItem(matrices, immediate, data.offHand(), -limb.height * 0.5F, i2, argb);
            }

            matrices.pop();
        }
    }

    private void renderPieces(MatrixStack matrices, Immediate immediate, VertexConsumer vertexConsumer, float f, int i) {
        long l = System.currentTimeMillis() - this.splitAtMillis;
        int i2 = (int)(255.0F * (1.0F - smoothStep((float)(l - 5300L) / 1200.0F)));
        if (i2 > 2) {
            int argb = SkinnedFigure.withAlpha(-1, i2);
            Quaternionf quaternionf = new Quaternionf();

            for (BodyPiece helper : this.pieces) {
                matrices.push();
                matrices.translate(
                    MathHelper.lerp((double)f, helper.prevPos.x, helper.pos.x),
                    MathHelper.lerp((double)f, helper.prevPos.y, helper.pos.y),
                    MathHelper.lerp((double)f, helper.prevPos.z, helper.pos.z)
                );
                matrices.multiply(helper.prevRot.slerp(helper.rot, f, quaternionf));
                matrices.scale(0.0625F, 0.0625F, 0.0625F);
                SkinnedFigure.drawFragment(matrices, immediate, this.appearance, helper.limb, helper.from, helper.to, i, argb);
                SkinnedFigure.drawCutCaps(vertexConsumer, matrices.peek().getPositionMatrix(), helper.limb, this.appearance.slim(), helper.from, helper.to, i2);
                float f2 = -(helper.to - helper.from) * helper.limb.height * 0.5F;
                if (helper.from == 0.0F && helper.limb == SkinnedFigure.Limb.RIGHT_ARM) {
                    SkinnedFigure.drawHeldItem(matrices, immediate, this.appearance.mainHand(), f2, i, argb);
                } else if (helper.from == 0.0F && helper.limb == SkinnedFigure.Limb.LEFT_ARM) {
                    SkinnedFigure.drawHeldItem(matrices, immediate, this.appearance.offHand(), f2, i, argb);
                }

                matrices.pop();
            }
        }
    }

    private void sliceVictim() {
        this.splitAtMillis = System.currentTimeMillis();
        float[] victimPose = this.victimPose(0.65599996F);
        Vec3d victimOffset = this.victimOffset(0.65599996F);
        float victimYaw = this.victimYaw(0.65599996F);

        for (SkinnedFigure.Limb limb : SkinnedFigure.Limb.values()) {
            float[] floats2 = limb == SkinnedFigure.Limb.HEAD ? new float[]{0.0F, 1.0F} : new float[]{0.0F, 0.5F, 1.0F};

            for (int i = 0; i + 1 < floats2.length; i++) {
                MatrixStack matrices = new MatrixStack();
                this.applyModelTransform(matrices, victimOffset, victimYaw);
                SkinnedFigure.applyLimbTransform(matrices, victimPose, limb, this.appearance.slim());
                matrices.translate(0.0F, ((floats2[i] + floats2[i + 1]) * 0.5F - 0.5F) * limb.height, 0.0F);
                Matrix4f positionMatrix = matrices.peek().getPositionMatrix();
                Vector3f translation = positionMatrix.getTranslation(new Vector3f());
                this.pieces
                    .add(
                        new BodyPiece(
                            limb,
                            floats2[i],
                            floats2[i + 1],
                            new Vec3d(translation.x, translation.y, translation.z),
                            positionMatrix.getUnnormalizedRotation(new Quaternionf()),
                            releaseCutFor(limb, floats2[i])
                        )
                    );
            }
        }
    }

    private static int releaseCutFor(SkinnedFigure.Limb limb, float f) {
        return switch (limb) {
            case RIGHT_ARM -> 0;
            case HEAD -> 1;
            case LEFT_ARM -> 2;
            case BODY -> f > 0.0F ? 3 : 4;
            default -> 4;
        };
    }

    private void performCut(int i) {
        ThreadLocalRandom current = ThreadLocalRandom.current();
        Vec3d vec = this.victimOffset(0.65599996F).add(0.0, 1.1, 0.0);
        boolean flag6 = i % 2 == 0;
        Vec3d zero = Vec3d.ZERO;
        int i2 = 0;

        for (BodyPiece helper : this.pieces) {
            if (helper.releaseCut == i) {
                Vec3d vec2 = helper.pos.subtract(vec);
                vec2 = vec2.lengthSquared() > 1.0E-4 ? vec2.normalize() : Vec3d.ZERO;
                helper.velocity = this.attackDirection
                    .multiply(0.05 + current.nextDouble() * 0.05)
                    .add(vec2.multiply(GRAVITY))
                    .add(
                        (current.nextDouble() - 0.5) * 0.05, (flag6 ? 0.09 : 0.01) + current.nextDouble() * 0.05, (current.nextDouble() - 0.5) * 0.05
                    );
                helper.axis.set(current.nextFloat() - 0.5F, current.nextFloat() - 0.5F, current.nextFloat() - 0.5F);
                if (helper.axis.lengthSquared() < 1.0E-4F) {
                    helper.axis.set(1.0F, 0.0F, 0.0F);
                }

                helper.axis.normalize();
                helper.spin = 0.15F + current.nextFloat() * 0.3F;
                helper.pinned = false;
                zero = zero.add(helper.pos);
                i2++;
            }
        }

        Vec3d center = i2 > 0 ? zero.multiply(1.0 / i2) : vec;
        this.flashes.add(new CutFlash(cutTime(i), center, (flag6 ? 1.0F : -1.0F) * (0.5F + current.nextFloat() * 0.5F)));
        if (this.bloody) {
            int bloodTint = this.killEffect.bloodTint();
            Vec3d vec3 = this.entityPos.add(center);
            this.killEffect.burstBlood(vec3, 0.35F, 0.4F, 35, 0.9F, 1.1F, bloodTint);
            Vec3d vec4 = new Vec3d(-this.attackDirection.z, 0.0, this.attackDirection.x);

            for (int j = 0; j < 22; j++) {
                Vec3d vec5 = this.attackDirection
                    .multiply(0.18 + current.nextDouble() * 0.25)
                    .add(vec4.multiply((current.nextDouble() - 0.5) * 0.25))
                    .add(0.0, (flag6 ? 0.08 : -0.02) + current.nextDouble() * 0.12, 0.0);
                this.killEffect
                    .addBloodDrop(
                        vec3.add((current.nextDouble() - 0.5) * 0.25, (current.nextDouble() - 0.5) * 0.25, (current.nextDouble() - 0.5) * 0.25),
                        vec5,
                        (float)(0.03 + Math.pow(current.nextDouble(), 2.0) * 0.06),
                        bloodTint
                    );
            }
        }

        this.playSound(
            flag6 ? SoundEvents.ENTITY_PLAYER_ATTACK_SWEEP : SoundEvents.ENTITY_PLAYER_ATTACK_STRONG, 0.9F, 1.1F + i * 0.08F
        );
        if (this.bloody) {
            this.playSound(SoundEvents.BLOCK_HONEY_BLOCK_BREAK, 0.8F, 0.6F + i * 0.05F);
        }
    }

    private static float cutTime(int i) {
        return 0.64F + 0.032F * (i + 0.5F);
    }

    private void renderFlashes(VertexConsumer vertexConsumer, Matrix4f matrix4f, float f, int i) {
        this.flashes.removeIf(data -> f - data.story > 0.05F);
        int red = i >> 16 & 0xFF;
        int green = i >> 8 & 0xFF;
        int blue = i & 0xFF;

        for (CutFlash flash : this.flashes) {
            float f2 = 1.0F - (f - flash.story) / 0.05F;
            Vec3d vec = new Vec3d(0.0, Math.cos(flash.angle), 0.0).add(this.attackDirection.multiply(Math.sin(flash.angle)));
            Vec3d vec2 = new Vec3d(0.0, -Math.sin(flash.angle), 0.0).add(this.attackDirection.multiply(Math.cos(flash.angle)));
            float value5 = 0.9F * (0.6F + 0.4F * (1.0F - f2));
            drawFlashQuad(vertexConsumer, matrix4f, flash.center, vec.multiply(value5), vec2.multiply(0.12 * f2), red, green, blue, (int)(170.0F * f2));
            drawFlashQuad(
                vertexConsumer, matrix4f, flash.center, vec.multiply(value5 * 0.85), vec2.multiply(0.035 * f2), 255, 255, 255, (int)(230.0F * f2)
            );
        }
    }

    private static void drawFlashQuad(
        VertexConsumer vertexConsumer, Matrix4f matrix, Vec3d vec, Vec3d vec2, Vec3d vec3, int red, int green, int blue, int alpha
    ) {
        Vec3d vec4 = vec.subtract(vec2);
        Vec3d vec5 = vec.add(vec2);
        vertexConsumer.vertex(matrix, (float)(vec4.x - vec3.x), (float)(vec4.y - vec3.y), (float)(vec4.z - vec3.z)).color(red, green, blue, 0);
        vertexConsumer.vertex(matrix, (float)(vec.x - vec3.x), (float)(vec.y - vec3.y), (float)(vec.z - vec3.z)).color(red, green, blue, alpha);
        vertexConsumer.vertex(matrix, (float)(vec.x + vec3.x), (float)(vec.y + vec3.y), (float)(vec.z + vec3.z)).color(red, green, blue, alpha);
        vertexConsumer.vertex(matrix, (float)(vec4.x + vec3.x), (float)(vec4.y + vec3.y), (float)(vec4.z + vec3.z)).color(red, green, blue, 0);
        vertexConsumer.vertex(matrix, (float)(vec.x - vec3.x), (float)(vec.y - vec3.y), (float)(vec.z - vec3.z)).color(red, green, blue, alpha);
        vertexConsumer.vertex(matrix, (float)(vec5.x - vec3.x), (float)(vec5.y - vec3.y), (float)(vec5.z - vec3.z)).color(red, green, blue, 0);
        vertexConsumer.vertex(matrix, (float)(vec5.x + vec3.x), (float)(vec5.y + vec3.y), (float)(vec5.z + vec3.z)).color(red, green, blue, 0);
        vertexConsumer.vertex(matrix, (float)(vec.x + vec3.x), (float)(vec.y + vec3.y), (float)(vec.z + vec3.z)).color(red, green, blue, alpha);
    }

    private void updatePiece(BodyPiece helper, float value5, int i) {
        helper.prevPos = helper.pos;
        helper.prevRot.set(helper.rot);
        if (!helper.pinned) {
            helper.age++;
            Matrix4f matrix4f = new Matrix4f().rotation(helper.rot);
            float y = SkinnedFigure.verticalHalfExtent(helper.limb, this.appearance.slim(), helper.from, helper.to, matrix4f);
            if (helper.settled) {
                Vector3f vector3f = new Vector3f(0.0F, 1.0F, 0.0F);
                Vector3f vector3f2 = new Vector3f();
                float f = -1.0F;

                for (Vector3f vector3f3 : new Vector3f[]{
                    new Vector3f(1.0F, 0.0F, 0.0F), new Vector3f(0.0F, 1.0F, 0.0F), new Vector3f(0.0F, 0.0F, 1.0F)
                }) {
                    Vector3f vector3f4 = helper.rot.transform(vector3f3);
                    if (Math.abs(vector3f4.dot(vector3f)) > f) {
                        f = Math.abs(vector3f4.dot(vector3f));
                        vector3f2.set(vector3f4);
                    }
                }

                Quaternionf quaternionf = new Quaternionf().rotationTo(vector3f2, new Vector3f(0.0F, Math.signum(vector3f2.y), 0.0F)).mul(helper.rot);
                helper.rot.slerp(quaternionf, 0.25F);
                helper.pos = new Vec3d(helper.pos.x, helper.groundY + y, helper.pos.z);
            } else {
                helper.velocity = helper.velocity.add(0.0, -0.07 * value5, 0.0).multiply(Math.pow(0.99, value5));
                helper.rot.premul(new Quaternionf().rotationAxis(helper.spin * value5, helper.axis));
                Vec3d pos = helper.pos.add(helper.velocity.multiply(value5));
                Vec3d start = this.entityPos.add(helper.pos);
                BlockHitResult blockHitResult = mc.world
                    .raycast(
                        new RaycastContext(
                            start, this.entityPos.add(pos).subtract(0.0, y, 0.0), ShapeType.COLLIDER, FluidHandling.NONE, mc.player
                        )
                    );
                if (blockHitResult.getType() != Type.BLOCK) {
                    helper.pos = pos;
                    if (this.bloody && helper.age % 2 == 0 && helper.age < 30) {
                        ThreadLocalRandom current = ThreadLocalRandom.current();
                        this.killEffect
                            .addBloodDrop(
                                this.entityPos.add(helper.pos),
                                helper.velocity
                                    .multiply(0.3)
                                    .add((current.nextDouble() - 0.5) * 0.06, current.nextDouble() * 0.04, (current.nextDouble() - 0.5) * 0.06),
                                0.035F,
                                i
                            );
                    }
                } else if (blockHitResult.getSide() != Direction.UP) {
                    Direction side = blockHitResult.getSide();
                    helper.velocity = new Vec3d(
                        side.getAxis() == Axis.X ? -helper.velocity.x * 0.3 : helper.velocity.x,
                        helper.velocity.y,
                        side.getAxis() == Axis.Z ? -helper.velocity.z * 0.3 : helper.velocity.z
                    );
                } else {
                    double d = -helper.velocity.y;
                    helper.groundY = blockHitResult.getPos().y - this.entityPos.y;
                    helper.pos = new Vec3d(pos.x, helper.groundY + y, pos.z);
                    helper.velocity = new Vec3d(helper.velocity.x * 0.55, d * 0.22, helper.velocity.z * 0.55);
                    helper.spin *= 0.5F;
                    if (!helper.landed && d > 0.15) {
                        helper.landed = true;
                        if (this.bloody) {
                            this.killEffect.burstBlood(blockHitResult.getPos().add(0.0, 0.05, 0.0), 0.15F, 0.1F, 6, 0.4F, 0.8F, i);
                        }

                        mc.world
                            .playSoundClient(
                                blockHitResult.getPos().x,
                                blockHitResult.getPos().y,
                                blockHitResult.getPos().z,
                                SoundEvents.ENTITY_SLIME_SQUISH_SMALL,
                                SoundCategory.PLAYERS,
                                0.4F,
                                0.8F + ThreadLocalRandom.current().nextFloat() * 0.4F,
                                false
                            );
                    }

                    if (helper.velocity.length() < 0.06) {
                        helper.settled = true;
                    }
                }
            }
        }
    }

    private void sampleTrail(float f) {
        float f2 = Math.min(f, 0.97F);

        for (float story = this.lastTrailTime + 0.006F; story <= f2; story += 0.006F) {
            Matrix4f matrix4f = this.bladeTransform(story);
            this.trail
                .add(
                    new TrailSample(
                        story, matrix4f.transformPosition(new Vector3f(BLADE_BASE)), matrix4f.transformPosition(new Vector3f(BLADE_TIP))
                    )
                );
            this.lastTrailTime = story;
        }

        this.trail.removeIf(data -> f - data.story > 0.06F);
    }

    private void renderTrail(VertexConsumer vertexConsumer, Matrix4f matrix, float f, int i) {
        int red = i >> 16 & 0xFF;
        int green = i >> 8 & 0xFF;
        int blue = i & 0xFF;

        for (int j = 1; j < this.trail.size(); j++) {
            TrailSample data = this.trail.get(j - 1);
            TrailSample data23 = this.trail.get(j);
            int i2 = (int)(150.0F * (1.0F - (f - data.story) / 0.06F));
            int i3 = (int)(150.0F * (1.0F - (f - data23.story) / 0.06F));
            Vector3f vector3f = new Vector3f(data.base).lerp(data.tip, 0.55F);
            Vector3f vector3f2 = new Vector3f(data23.base).lerp(data23.tip, 0.55F);
            vertexConsumer.vertex(matrix, vector3f.x, vector3f.y, vector3f.z).color(red, green, blue, 0);
            vertexConsumer.vertex(matrix, data.tip.x, data.tip.y, data.tip.z).color(red, green, blue, Math.max(0, i2));
            vertexConsumer.vertex(matrix, data23.tip.x, data23.tip.y, data23.tip.z).color(red, green, blue, Math.max(0, i3));
            vertexConsumer.vertex(matrix, vector3f2.x, vector3f2.y, vector3f2.z).color(red, green, blue, 0);
            Vector3f vector3f3 = new Vector3f(data.base).lerp(data.tip, 0.88F);
            Vector3f vector3f4 = new Vector3f(data23.base).lerp(data23.tip, 0.88F);
            vertexConsumer.vertex(matrix, vector3f3.x, vector3f3.y, vector3f3.z).color(255, 255, 255, 0);
            vertexConsumer.vertex(matrix, data.tip.x, data.tip.y, data.tip.z).color(255, 255, 255, Math.max(0, i2 * 3 / 4));
            vertexConsumer.vertex(matrix, data23.tip.x, data23.tip.y, data23.tip.z).color(255, 255, 255, Math.max(0, i3 * 3 / 4));
            vertexConsumer.vertex(matrix, vector3f4.x, vector3f4.y, vector3f4.z).color(255, 255, 255, 0);
        }
    }

    private Matrix4f bladeTransform(float f) {
        MatrixStack matrices = new MatrixStack();
        this.applyModelTransform(matrices, this.attackerOffset(f), this.attackerYaw);
        SkinnedFigure.applyLimbTransform(matrices, attackerPose(f), SkinnedFigure.Limb.RIGHT_ARM, this.attackerFigure.slim());
        applyGripTransform(matrices);
        return new Matrix4f(matrices.peek().getPositionMatrix());
    }

    private void applyModelTransform(MatrixStack matrices, Vec3d vec, float deg) {
        matrices.translate(vec.x, vec.y, vec.z);
        matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(deg));
        matrices.scale(0.0625F, 0.0625F, 0.0625F);
    }

    private static void applyGripTransform(MatrixStack matrices) {
        matrices.translate(0.0F, -5.5F, 0.0F);
        matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(-20.0F));
    }

    private static void drawKatana(VertexConsumer vertexConsumer, Matrix4f matrix4f, int i, float f) {
        if (i > 2) {
            drawBox(vertexConsumer, matrix4f, -0.8F, 2.0F, -0.8F, 0.8F, 3.4F, 0.8F, SkinnedFigure.withAlpha(-12959930, i));
            drawBox(vertexConsumer, matrix4f, -0.65F, -2.0F, -0.65F, 0.65F, 2.0F, 0.65F, SkinnedFigure.withAlpha(-14018028, i));

            for (float f2 = -1.4F; f2 < 1.8F; f2++) {
                drawBox(vertexConsumer, matrix4f, -0.72F, f2, -0.72F, 0.72F, f2 + 0.3F, 0.72F, SkinnedFigure.withAlpha(-11914202, i));
            }

            drawBox(vertexConsumer, matrix4f, -0.6F, -2.7F, -2.4F, 0.6F, -2.0F, 2.6F, SkinnedFigure.withAlpha(-10854293, i));
            int b = 12;

            for (int j = 0; j < b; j++) {
                float f3 = (float)j / b;
                float f4 = (float)(j + 1) / b;
                drawBladeSide(vertexConsumer, matrix4f, f3, f4, i, f, -1.0F);
                drawBladeSide(vertexConsumer, matrix4f, f3, f4, i, f, 1.0F);
            }
        }
    }

    private static void drawBladeSide(VertexConsumer vertexConsumer, Matrix4f matrix, float f, float f2, int i, float f3, float f4) {
        float y = bladeY(f);
        float y2 = bladeY(f2);
        float z = bladeCurve(f);
        float z2 = bladeCurve(f2);
        float z3 = bladeWidth(f);
        float z4 = bladeWidth(f2);
        float x = f4 * bladeThickness(f);
        float x2 = f4 * bladeThickness(f2);
        float f5 = f4 < 0.0F ? 1.0F : 0.8F;
        int argb = bladeColor(-7431770, f, f5, i, f3);
        int argb2 = bladeColor(-7431770, f2, f5, i, f3);
        int argb3 = bladeColor(-1117190, f, f5, i, f3);
        int argb4 = bladeColor(-1117190, f2, f5, i, f3);
        vertexConsumer.vertex(matrix, x, y, z).color(argb);
        vertexConsumer.vertex(matrix, 0.0F, y, z3).color(argb3);
        vertexConsumer.vertex(matrix, 0.0F, y2, z4).color(argb4);
        vertexConsumer.vertex(matrix, x2, y2, z2).color(argb2);
        int argb5 = bladeColor(-9471868, f, 1.0F, i, f3);
        int argb6 = bladeColor(-9471868, f2, 1.0F, i, f3);
        vertexConsumer.vertex(matrix, 0.0F, y, z).color(argb5);
        vertexConsumer.vertex(matrix, x, y, z).color(argb5);
        vertexConsumer.vertex(matrix, x2, y2, z2).color(argb6);
        vertexConsumer.vertex(matrix, 0.0F, y2, z2).color(argb6);
        if (f2 <= 0.65F) {
            float delta = 0.35F;
            float delta2 = 0.6F;
            int argb7 = bladeColor(-11248538, f, f5, i, f3);
            float z5 = MathHelper.lerp(delta, z, z3);
            float z6 = MathHelper.lerp(delta2, z, z3);
            float z7 = MathHelper.lerp(delta2, z2, z4);
            float z8 = MathHelper.lerp(delta, z2, z4);
            float f6 = f4 * 0.03F;
            vertexConsumer.vertex(matrix, x * (1.0F - delta) + f6, y, z5).color(argb7);
            vertexConsumer.vertex(matrix, x * (1.0F - delta2) + f6, y, z6).color(argb7);
            vertexConsumer.vertex(matrix, x2 * (1.0F - delta2) + f6, y2, z7).color(argb7);
            vertexConsumer.vertex(matrix, x2 * (1.0F - delta) + f6, y2, z8).color(argb7);
        }
    }

    private static void drawBladeGlow(VertexConsumer vertexConsumer, Matrix4f matrix, int i, int alpha) {
        int red = i >> 16 & 0xFF;
        int green = i >> 8 & 0xFF;
        int blue = i & 0xFF;
        int b = 12;

        for (int j = 0; j < b; j++) {
            float f = (float)j / b;
            float f2 = (float)(j + 1) / b;
            float bladeWidth2 = bladeWidth(f);
            float bladeWidth3 = bladeWidth(f2);
            vertexConsumer.vertex(matrix, 0.0F, bladeY(f), bladeWidth2 - 0.2F).color(red, green, blue, alpha);
            vertexConsumer.vertex(matrix, 0.0F, bladeY(f), bladeWidth2 + 0.9F).color(red, green, blue, 0);
            vertexConsumer.vertex(matrix, 0.0F, bladeY(f2), bladeWidth3 + 0.9F).color(red, green, blue, 0);
            vertexConsumer.vertex(matrix, 0.0F, bladeY(f2), bladeWidth3 - 0.2F).color(red, green, blue, alpha);
        }
    }

    private static float bladeY(float f) {
        return BLADE_BASE.y - 20.0F * f;
    }

    private static float bladeCurve(float f) {
        return -0.9F + 1.1F * f * f * f * f;
    }

    private static float bladeWidth(float f) {
        return 0.2F + 1.3F * (1.0F - f * f);
    }

    private static float bladeThickness(float f) {
        return 0.32F * (1.0F - f * f * f * f) + 0.01F;
    }

    private static int bladeColor(int i, float f, float f2, int i2, float f3) {
        int i3 = shade(i, f2);
        float delta = f3 * MathHelper.clamp((f - 0.2F) / 0.3F, 0.0F, 1.0F) * (0.75F + 0.25F * MathHelper.sin(f * 37.0F));
        return SkinnedFigure.withAlpha(mixColor(i3, -9565429, delta), i2);
    }

    private static void drawBox(
        VertexConsumer vertexConsumer, Matrix4f matrix4f, float f, float f2, float f3, float f4, float f5, float f6, int argb
    ) {
        int argb2 = shade(argb, 0.82F);
        int argb3 = shade(argb, 0.68F);
        int argb4 = shade(argb, 0.5F);
        drawQuad(vertexConsumer, matrix4f, f, f5, f3, f4, f5, f3, f4, f5, f6, f, f5, f6, argb);
        drawQuad(vertexConsumer, matrix4f, f, f2, f3, f, f2, f6, f4, f2, f6, f4, f2, f3, argb4);
        drawQuad(vertexConsumer, matrix4f, f, f2, f6, f, f5, f6, f4, f5, f6, f4, f2, f6, argb3);
        drawQuad(vertexConsumer, matrix4f, f, f2, f3, f4, f2, f3, f4, f5, f3, f, f5, f3, argb3);
        drawQuad(vertexConsumer, matrix4f, f, f2, f3, f, f5, f3, f, f5, f6, f, f2, f6, argb2);
        drawQuad(vertexConsumer, matrix4f, f4, f2, f3, f4, f2, f6, f4, f5, f6, f4, f5, f3, argb2);
    }

    private static void drawQuad(
        VertexConsumer vertexConsumer,
        Matrix4f matrix,
        float x,
        float y,
        float z,
        float x2,
        float y2,
        float z2,
        float x3,
        float y3,
        float z3,
        float x4,
        float y4,
        float z4,
        int argb
    ) {
        vertexConsumer.vertex(matrix, x, y, z).color(argb);
        vertexConsumer.vertex(matrix, x2, y2, z2).color(argb);
        vertexConsumer.vertex(matrix, x3, y3, z3).color(argb);
        vertexConsumer.vertex(matrix, x4, y4, z4).color(argb);
    }

    private static int shade(int i, float f) {
        int i2 = Math.min(255, (int)((i >> 16 & 0xFF) * f));
        int i3 = Math.min(255, (int)((i >> 8 & 0xFF) * f));
        int i4 = Math.min(255, (int)((i & 0xFF) * f));
        return i & 0xFF000000 | i2 << 16 | i3 << 8 | i4;
    }

    private static int mixColor(int i, int i2, float delta) {
        int i3 = MathHelper.lerp(delta, i >> 16 & 0xFF, i2 >> 16 & 0xFF);
        int i4 = MathHelper.lerp(delta, i >> 8 & 0xFF, i2 >> 8 & 0xFF);
        int i5 = MathHelper.lerp(delta, i & 0xFF, i2 & 0xFF);
        return 0xFF000000 | i3 << 16 | i4 << 8 | i5;
    }

    private static float[] attackerPose(float f) {
        if (f < 0.3F) {
            return SkinnedFigure.lerpPose(IDLE_POSE, DRAW_POSE, easeOutCubic(f / 0.3F));
        } else if (f < 0.55F) {
            return SkinnedFigure.lerpPose(DRAW_POSE, WINDUP_POSE, smoothStep((f - 0.3F) / 0.25F));
        } else if (f < 0.64F) {
            return SkinnedFigure.lerpPose(WINDUP_POSE, DASH_POSE, easeOutCubic((f - 0.55F) / 0.089999974F));
        } else if (f < 0.8F) {
            return slashingPose(f);
        } else if (f < 0.92F) {
            return SkinnedFigure.lerpPose(slashingPose(0.8F), FOLLOW_THROUGH_POSE, smoothStep((f - 0.8F) / 0.120000005F));
        } else if (f < SHEATHE_POSE_TIME) {
            return SkinnedFigure.lerpPose(FOLLOW_THROUGH_POSE, SHEATHE_POSE, easeOutCubic((f - 0.92F) / 0.15000004F));
        } else if (f < 1.75F) {
            float[] floats = SHEATHE_POSE.clone();
            floats[1] += 1.5F * MathHelper.sin((f - SHEATHE_POSE_TIME) * 6.0F);
            return floats;
        } else {
            float[] floats2 = SHEATHE_POSE.clone();
            floats2[1] += 1.5F * MathHelper.sin(4.08F);
            return SkinnedFigure.lerpPose(floats2, REST_POSE, smoothStep((f - 1.75F) / 0.6500001F));
        }
    }

    private static float[] slashingPose(float f) {
        float f2 = MathHelper.clamp((f - 0.64F) / 0.032F, 0.0F, 5.0F);
        int i = Math.min(4, (int)f2);
        float delta = smoothStep(f2 - i);
        boolean flag6 = i % 2 == 0;
        float[] floats = DASH_POSE.clone();
        floats[1] = 34.0F;
        floats[2] = MathHelper.lerp(delta, flag6 ? -30.0F : 30.0F, flag6 ? 30.0F : -30.0F);
        int b = 5;
        floats[b] = MathHelper.lerp(delta, flag6 ? -35.0F : -175.0F, flag6 ? -175.0F : -35.0F);
        floats[b + 1] = flag6 ? 30.0F : -30.0F;
        floats[b + 2] = MathHelper.lerp(delta, -10.0F, -40.0F);
        return floats;
    }

    private Vec3d attackerOffset(float f) {
        double value5;
        double y;
        if (f < 0.55F) {
            value5 = -3.2F;
            y = this.startGroundOffset;
        } else if (f < 0.64F) {
            float delta = easeOutCubic((f - 0.55F) / 0.089999974F);
            value5 = MathHelper.lerp(delta, -3.2F, -0.7F);
            y = MathHelper.lerp((double)delta, this.startGroundOffset, SLASH_HEIGHT);
        } else if (f < 0.8F) {
            float delta2 = (f - 0.64F) / 0.16000003F;
            value5 = MathHelper.lerp(delta2, -0.7F, 0.7F);
            y = SLASH_HEIGHT + 0.05 * Math.sin(delta2 * Math.PI);
        } else if (f < 0.92F) {
            float f2 = (f - 0.8F) / 0.120000005F;
            value5 = MathHelper.lerp(easeOutCubic(f2), 0.7F, 3.2F);
            y = MathHelper.lerp((double)(f2 * f2), SLASH_HEIGHT, this.endGroundOffset);
        } else {
            value5 = 3.2F + 0.5F * easeOutCubic((f - 0.92F) / 0.25F);
            y = this.endGroundOffset;
        }

        return this.attackDirection.multiply(value5).add(0.0, y, 0.0);
    }

    private float[] victimPose(float f) {
        return SkinnedFigure.lerpPose(IDLE_POSE, VICTIM_LIFTED_POSE, easeOutCubic(f / 0.22F));
    }

    private Vec3d victimOffset(float f) {
        double d = f > 0.22F ? 0.05 * Math.sin((f - 0.22F) * 7.0) : 0.0;
        return new Vec3d(0.0, VICTIM_LIFT_HEIGHT * easeOutCubic(f / 0.22F) + d, 0.0);
    }

    private float victimYaw(float f) {
        return this.attackerYaw + 180.0F + 25.0F * f;
    }

    private Vec3d cinematicCameraPos(float f) {
        float f2 = MathHelper.clamp(f / 2.4F, 0.0F, 1.0F);
        double value5 = MathHelper.lerp((double)smoothStep(f2), -1.8, 1.6);
        double d = 1.0 - 0.22 * sineBump(f, 0.52F, 1.04F);
        Vec3d start = this.cameraTarget(f);
        Vec3d end = this.entityPos
            .add(this.cameraSide.multiply(this.cameraSideDistance * d))
            .add(this.attackDirection.multiply(value5))
            .add(0.0, 1.55 + 0.35 * f2, 0.0);
        BlockHitResult blockHitResult = mc.world.raycast(new RaycastContext(start, end, ShapeType.VISUAL, FluidHandling.NONE, mc.player));
        return blockHitResult.getType() != Type.BLOCK ? end : blockHitResult.getPos().add(start.subtract(end).normalize().multiply(0.25));
    }

    private Vec3d cameraTarget(float f) {
        Vec3d vec = this.victimOffset(Math.min(f, 0.65599996F))
            .add(0.0, 1.1, 0.0)
            .lerp(this.piecesCenter, smoothStep((f - 0.65599996F) / 0.6F));
        Vec3d to = this.attackerOffset(f).add(0.0, 1.2, 0.0);
        double delta = 0.35 + 0.25 * smoothStep((f - 0.55F) / 0.65000004F);
        return this.entityPos.add(vec.lerp(to, delta));
    }

    private float cameraBlend(float f) {
        return this.holdsCamera && !(f >= DURATION)
            ? smoothStep(f / 0.3F) * (1.0F - smoothStep((f - 2.4633331F) / CAMERA_BLEND_OUT))
            : 0.0F;
    }

    private double groundOffset(Vec3d vec) {
        Vec3d start = this.entityPos.add(vec).add(0.0, 2.0, 0.0);
        BlockHitResult blockHitResult = mc.world
            .raycast(new RaycastContext(start, start.add(0.0, -6.0, 0.0), ShapeType.COLLIDER, FluidHandling.NONE, mc.player));
        return blockHitResult.getType() == Type.BLOCK ? blockHitResult.getPos().y - this.entityPos.y : 0.0;
    }

    private double clearance(Vec3d vec) {
        Vec3d start = this.entityPos.add(0.0, 1.6, 0.0);
        Vec3d end = start.add(vec.multiply(5.3));
        BlockHitResult blockHitResult = mc.world.raycast(new RaycastContext(start, end, ShapeType.VISUAL, FluidHandling.NONE, mc.player));
        return blockHitResult.getType() == Type.BLOCK ? blockHitResult.getPos().distanceTo(start) : 5.3;
    }

    private void takeCamera() {
        this.holdsCamera = true;
        this.perspective = mc.options.getPerspective();
        this.hudWasHidden = mc.options.hudHidden;
        this.cameraDistance = mc.gameRenderer.getCamera().getCameraPos().distanceTo(mc.player.getEyePos());
        mc.options.setPerspective(Perspective.FIRST_PERSON);
        mc.options.hudHidden = true;
    }

    private void releaseCamera() {
        if (this.holdsCamera) {
            this.holdsCamera = false;
            mc.options.setPerspective(this.perspective);
            mc.options.hudHidden = this.hudWasHidden;
        }
    }

    private void playSound(SoundEvent soundEvent, float f, float f2) {
        mc.world
            .playSoundClient(this.entityPos.x, this.entityPos.y + 1.0, this.entityPos.z, soundEvent, SoundCategory.PLAYERS, f, f2, false);
    }

    private float elapsedSeconds() {
        return (float)(System.currentTimeMillis() - this.startTime) / 1000.0F;
    }

    private static float storyTime(float f) {
        if (f < 0.62F) {
            return f;
        } else {
            return f < 1.3533332F ? 0.62F + (f - 0.62F) * 0.3F : SLOWMO_END_STORY_TIME + f - 0.62F - SLOWMO_DURATION;
        }
    }

    private static float smoothStep(float value5) {
        value5 = MathHelper.clamp(value5, 0.0F, 1.0F);
        return value5 * value5 * (3.0F - 2.0F * value5);
    }

    private static float easeOutCubic(float value5) {
        value5 = MathHelper.clamp(value5, 0.0F, 1.0F);
        float f = 1.0F - value5;
        return 1.0F - f * f * f;
    }

    private static float sineBump(float f, float f2, float f3) {
        float f4 = (f - f2) / (f3 - f2);
        return !(f4 <= 0.0F) && !(f4 >= 1.0F) ? MathHelper.sin(f4 * (float) Math.PI) : 0.0F;
    }

    @Environment(EnvType.CLIENT)
    private record CutFlash(float story, Vec3d center, float angle) {
    }

    @Environment(EnvType.CLIENT)
    private record TrailSample(float story, Vector3f base, Vector3f tip) {
    }

    @Environment(EnvType.CLIENT)
    private static final class BodyPiece {
        final SkinnedFigure.Limb limb;
        final float from;
        final float to;
        final int releaseCut;
        final Quaternionf rot;
        final Quaternionf prevRot;
        final Vector3f axis = new Vector3f(1.0F, 0.0F, 0.0F);
        Vec3d pos;
        Vec3d prevPos;
        Vec3d velocity = Vec3d.ZERO;
        float spin;
        double groundY;
        int age;
        boolean pinned = true;
        boolean landed;
        boolean settled;

        BodyPiece(SkinnedFigure.Limb limb, float from, float to, Vec3d pos, Quaternionf rot, int releaseCut) {
            this.limb = limb;
            this.from = from;
            this.to = to;
            this.pos = pos;
            this.prevPos = pos;
            this.rot = rot;
            this.prevRot = new Quaternionf(rot);
            this.releaseCut = releaseCut;
        }
    }
}
