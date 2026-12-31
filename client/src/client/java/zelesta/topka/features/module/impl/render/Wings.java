package zelesta.topka.features.module.impl.render;

import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.vertex.VertexFormat.DrawMode;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.RenderSetup;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.VertexConsumerProvider.Immediate;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.client.util.BufferAllocator;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RotationAxis;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;
import zelesta.topka.features.module.api.Category;
import zelesta.topka.features.module.api.Module;
import zelesta.topka.features.module.api.ModuleInfo;
import zelesta.topka.features.module.api.settings.impl.BooleanSetting;
import zelesta.topka.features.module.api.settings.impl.ColorSetting;
import zelesta.topka.features.module.api.settings.impl.ModeSetting;
import zelesta.topka.features.module.api.settings.impl.SliderSetting;
import zelesta.topka.features.module.impl.movement.Speed;
import zelesta.topka.other.manager.event_impl.EventRender3D;
import zelesta.topka.other.manager.events.orbit.EventHandler;
import zelesta.topka.other.theme.ThemeProvider;
import zelesta.topka.other.utils.colors.ColorUtil;
import zelesta.topka.other.utils.other.Instance;

@ModuleInfo(
    name = "Wings",
    desc = "Animated back wings",
    category = Category.RENDER
)
@Environment(EnvType.CLIENT)
public class Wings extends Module {
    public final ModeSetting type = new ModeSetting(
        this, "Wings", "Wings 1", "Dragon", "Butterfly", "Phoenix", "Crystal", "Mechanical", "Fairy", "Demon"
    );
    public final BooleanSetting self = new BooleanSetting(this, "On self", true);
    public final BooleanSetting players = new BooleanSetting(this, "On players", false);
    public final ModeSetting colorMode = new ModeSetting(this, "Color", "Theme", "Rainbow", "Custom");
    public final ColorSetting wingColor = new ColorSetting(this, "Wing color", -10040065).setVisible(() -> this.colorMode.is("Custom"));
    public final SliderSetting rainbowSpeed = new SliderSetting(this, "Rainbow speed", 1.0F, 0.1F, 4.0F, 0.1F)
        .setVisible(() -> this.colorMode.is("Rainbow"));
    public final SliderSetting opacity = new SliderSetting(this, "Opacity", 0.9F, 0.2F, 1.0F, 0.05F);
    public final SliderSetting size = new SliderSetting(this, "Size", 1.0F, 0.3F, 2.5F, 0.05F);
    public final BooleanSetting flapping = new BooleanSetting(this, "Flapping", true);
    public final SliderSetting flapStrength = new SliderSetting(this, "Flap strength", 30.0F, 5.0F, 60.0F, 1.0F)
        .setVisible(() -> this.flapping.getValue());
    public final SliderSetting flapSpeed = new SliderSetting(this, "Flap speed", 3.0F, 0.5F, 8.0F, 0.5F)
        .setVisible(() -> this.flapping.getValue());
    public final SliderSetting heightOffset = new SliderSetting(this, "Height", 0.0F, -0.5F, 0.5F, 0.01F);
    public final SliderSetting depthOffset = new SliderSetting(this, "Depth", 0.0F, -0.3F, 0.5F, 0.01F);
    public final BooleanSetting throughWalls = new BooleanSetting(this, "Through walls", false);
    private static final float BASE_SPREAD_DEGREES = 8.0F;
    private static final int RIB_ALPHA = 220;
    private static final OutlinePoint[] OUTLINE_POINTS = new OutlinePoint[]{
        new OutlinePoint(0.08F, 0.1F, 0.88F),
        new OutlinePoint(0.28F, 0.34F, 0.78F),
        new OutlinePoint(0.56F, 0.82F, 0.62F),
        new OutlinePoint(0.86F, 0.3F, 0.52F),
        new OutlinePoint(1.14F, 0.46F, 0.4F),
        new OutlinePoint(1.24F, 0.04F, 0.3F),
        new OutlinePoint(1.02F, -0.18F, 0.28F),
        new OutlinePoint(1.18F, -0.64F, 0.22F),
        new OutlinePoint(0.86F, -0.46F, 0.2F),
        new OutlinePoint(0.8F, -0.98F, 0.14F),
        new OutlinePoint(0.54F, -0.74F, 0.16F),
        new OutlinePoint(0.3F, -1.16F, 0.12F),
        new OutlinePoint(0.1F, -0.54F, 0.18F)
    };
    private static final OutlinePoint[] C_IJS2 = new OutlinePoint[]{
        new OutlinePoint(0.1F, 0.12F, 0.9F),
        new OutlinePoint(0.22F, 0.4F, 0.8F),
        new OutlinePoint(0.48F, 0.72F, 0.65F),
        new OutlinePoint(0.8F, 0.6F, 0.55F),
        new OutlinePoint(1.1F, 0.7F, 0.42F),
        new OutlinePoint(1.3F, 0.3F, 0.35F),
        new OutlinePoint(1.2F, -0.1F, 0.3F),
        new OutlinePoint(1.05F, -0.5F, 0.25F),
        new OutlinePoint(0.7F, -0.35F, 0.22F),
        new OutlinePoint(0.5F, -0.7F, 0.18F),
        new OutlinePoint(0.2F, -0.5F, 0.15F),
        new OutlinePoint(0.05F, -0.3F, 0.2F)
    };
    private static final OutlinePoint[] C_IJS3 = new OutlinePoint[]{
        new OutlinePoint(0.12F, 0.15F, 0.92F),
        new OutlinePoint(0.3F, 0.5F, 0.85F),
        new OutlinePoint(0.5F, 0.9F, 0.7F),
        new OutlinePoint(0.7F, 0.8F, 0.6F),
        new OutlinePoint(0.85F, 0.55F, 0.5F),
        new OutlinePoint(0.75F, 0.2F, 0.45F),
        new OutlinePoint(0.55F, -0.15F, 0.4F),
        new OutlinePoint(0.4F, -0.6F, 0.3F),
        new OutlinePoint(0.25F, -0.85F, 0.2F),
        new OutlinePoint(0.12F, -0.65F, 0.25F),
        new OutlinePoint(0.06F, -0.35F, 0.3F)
    };
    private static final OutlinePoint[] C_IJS4 = new OutlinePoint[]{
        new OutlinePoint(0.1F, 0.14F, 0.9F),
        new OutlinePoint(0.25F, 0.45F, 0.82F),
        new OutlinePoint(0.52F, 0.78F, 0.68F),
        new OutlinePoint(0.82F, 0.5F, 0.55F),
        new OutlinePoint(1.15F, 0.55F, 0.42F),
        new OutlinePoint(1.28F, 0.15F, 0.32F),
        new OutlinePoint(1.2F, -0.25F, 0.28F),
        new OutlinePoint(1.1F, -0.55F, 0.24F),
        new OutlinePoint(1.25F, -0.85F, 0.18F),
        new OutlinePoint(0.9F, -0.65F, 0.16F),
        new OutlinePoint(0.6F, -0.9F, 0.14F),
        new OutlinePoint(0.3F, -0.7F, 0.12F),
        new OutlinePoint(0.08F, -0.4F, 0.16F)
    };
    private static final OutlinePoint[] C_IJS5 = new OutlinePoint[]{
        new OutlinePoint(0.15F, 0.1F, 0.85F),
        new OutlinePoint(0.4F, 0.35F, 0.75F),
        new OutlinePoint(0.7F, 0.6F, 0.6F),
        new OutlinePoint(1.0F, 0.4F, 0.5F),
        new OutlinePoint(0.85F, 0.1F, 0.45F),
        new OutlinePoint(1.1F, -0.15F, 0.35F),
        new OutlinePoint(0.9F, -0.45F, 0.3F),
        new OutlinePoint(0.65F, -0.3F, 0.25F),
        new OutlinePoint(0.45F, -0.6F, 0.2F),
        new OutlinePoint(0.2F, -0.4F, 0.22F),
        new OutlinePoint(0.08F, -0.15F, 0.3F)
    };
    private static final OutlinePoint[] C_IJS6 = new OutlinePoint[]{
        new OutlinePoint(0.08F, 0.08F, 0.9F),
        new OutlinePoint(0.2F, 0.25F, 0.82F),
        new OutlinePoint(0.45F, 0.4F, 0.7F),
        new OutlinePoint(0.7F, 0.35F, 0.58F),
        new OutlinePoint(0.95F, 0.25F, 0.48F),
        new OutlinePoint(0.9F, 0.0F, 0.4F),
        new OutlinePoint(1.1F, -0.15F, 0.32F),
        new OutlinePoint(0.8F, -0.3F, 0.28F),
        new OutlinePoint(0.55F, -0.2F, 0.25F),
        new OutlinePoint(0.4F, -0.45F, 0.2F),
        new OutlinePoint(0.15F, -0.3F, 0.22F),
        new OutlinePoint(0.05F, -0.1F, 0.28F)
    };
    private static final OutlinePoint[] C_IJS7 = new OutlinePoint[]{
        new OutlinePoint(0.1F, 0.12F, 0.9F),
        new OutlinePoint(0.25F, 0.38F, 0.82F),
        new OutlinePoint(0.42F, 0.65F, 0.68F),
        new OutlinePoint(0.55F, 0.7F, 0.58F),
        new OutlinePoint(0.6F, 0.45F, 0.5F),
        new OutlinePoint(0.5F, 0.15F, 0.42F),
        new OutlinePoint(0.38F, -0.1F, 0.35F),
        new OutlinePoint(0.3F, -0.35F, 0.28F),
        new OutlinePoint(0.18F, -0.45F, 0.22F),
        new OutlinePoint(0.08F, -0.25F, 0.26F)
    };
    private static final OutlinePoint[] C_IJS8 = new OutlinePoint[]{
        new OutlinePoint(0.1F, 0.12F, 0.88F),
        new OutlinePoint(0.25F, 0.38F, 0.8F),
        new OutlinePoint(0.55F, 0.65F, 0.65F),
        new OutlinePoint(0.85F, 0.5F, 0.52F),
        new OutlinePoint(1.15F, 0.55F, 0.4F),
        new OutlinePoint(1.25F, 0.2F, 0.32F),
        new OutlinePoint(1.1F, -0.1F, 0.28F),
        new OutlinePoint(1.3F, -0.45F, 0.22F),
        new OutlinePoint(1.15F, -0.7F, 0.18F),
        new OutlinePoint(0.85F, -0.55F, 0.16F),
        new OutlinePoint(0.55F, -0.85F, 0.14F),
        new OutlinePoint(0.25F, -0.65F, 0.12F),
        new OutlinePoint(0.08F, -0.35F, 0.18F)
    };
    private static final int[] LONG_OUTLINE_RIBS = new int[]{2, 4, 7, 9, 11};
    private static final int[] SHORT_OUTLINE_RIBS = new int[]{2, 4, 6, 8};
    private static final RenderPipeline TRIANGLE_PIPELINE = RenderPipelines.register(
        RenderPipeline.builder(RenderPipelines.POSITION_COLOR_SNIPPET)
            .withLocation(Identifier.of("client", "wings_tri"))
            .withVertexFormat(VertexFormats.POSITION_COLOR, DrawMode.TRIANGLES)
            .withCull(false)
            .withDepthTestFunction(DepthTestFunction.LEQUAL_DEPTH_TEST)
            .withDepthWrite(false)
            .withBlend(BlendFunction.TRANSLUCENT)
            .build()
    );
    private static final RenderPipeline LINE_PIPELINE = RenderPipelines.register(
        RenderPipeline.builder(RenderPipelines.POSITION_COLOR_SNIPPET)
            .withLocation(Identifier.of("client", "wings_line"))
            .withVertexFormat(VertexFormats.POSITION_COLOR, DrawMode.DEBUG_LINES)
            .withCull(false)
            .withDepthTestFunction(DepthTestFunction.LEQUAL_DEPTH_TEST)
            .withDepthWrite(false)
            .withBlend(BlendFunction.TRANSLUCENT)
            .build()
    );
    private static final RenderPipeline STRIP_PIPELINE = RenderPipelines.register(
        RenderPipeline.builder(RenderPipelines.POSITION_COLOR_SNIPPET)
            .withLocation(Identifier.of("client", "wings_strip"))
            .withVertexFormat(VertexFormats.POSITION_COLOR, DrawMode.DEBUG_LINE_STRIP)
            .withCull(false)
            .withDepthTestFunction(DepthTestFunction.LEQUAL_DEPTH_TEST)
            .withDepthWrite(false)
            .withBlend(BlendFunction.TRANSLUCENT)
            .build()
    );
    private static final RenderPipeline TRIANGLE_NO_DEPTH_PIPELINE = RenderPipelines.register(
        RenderPipeline.builder(RenderPipelines.POSITION_COLOR_SNIPPET)
            .withLocation(Identifier.of("client", "wings_tri_no_depth"))
            .withVertexFormat(VertexFormats.POSITION_COLOR, DrawMode.TRIANGLES)
            .withCull(false)
            .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
            .withDepthWrite(false)
            .withBlend(BlendFunction.TRANSLUCENT)
            .build()
    );
    private static final RenderPipeline LINE_NO_DEPTH_PIPELINE = RenderPipelines.register(
        RenderPipeline.builder(RenderPipelines.POSITION_COLOR_SNIPPET)
            .withLocation(Identifier.of("client", "wings_line_no_depth"))
            .withVertexFormat(VertexFormats.POSITION_COLOR, DrawMode.DEBUG_LINES)
            .withCull(false)
            .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
            .withDepthWrite(false)
            .withBlend(BlendFunction.TRANSLUCENT)
            .build()
    );
    private static final RenderPipeline STRIP_NO_DEPTH_PIPELINE = RenderPipelines.register(
        RenderPipeline.builder(RenderPipelines.POSITION_COLOR_SNIPPET)
            .withLocation(Identifier.of("client", "wings_strip_no_depth"))
            .withVertexFormat(VertexFormats.POSITION_COLOR, DrawMode.DEBUG_LINE_STRIP)
            .withCull(false)
            .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
            .withDepthWrite(false)
            .withBlend(BlendFunction.TRANSLUCENT)
            .build()
    );
    private static final RenderLayer TRIANGLE_LAYER = RenderLayer.of(
        "wings_tri", RenderSetup.builder(TRIANGLE_PIPELINE).expectedBufferSize(32768).build()
    );
    private static final RenderLayer LINE_LAYER = RenderLayer.of(
        "wings_line", RenderSetup.builder(LINE_PIPELINE).expectedBufferSize(4096).build()
    );
    private static final RenderLayer STRIP_LAYER = RenderLayer.of(
        "wings_strip", RenderSetup.builder(STRIP_PIPELINE).expectedBufferSize(4096).build()
    );
    private static final RenderLayer TRIANGLE_NO_DEPTH_LAYER = RenderLayer.of(
        "wings_tri_no_depth", RenderSetup.builder(TRIANGLE_NO_DEPTH_PIPELINE).expectedBufferSize(32768).build()
    );
    private static final RenderLayer LINE_NO_DEPTH_LAYER = RenderLayer.of(
        "wings_line_no_depth", RenderSetup.builder(LINE_NO_DEPTH_PIPELINE).expectedBufferSize(4096).build()
    );
    private static final RenderLayer STRIP_NO_DEPTH_LAYER = RenderLayer.of(
        "wings_strip_no_depth", RenderSetup.builder(STRIP_NO_DEPTH_PIPELINE).expectedBufferSize(4096).build()
    );
    private static final float FLOAT_NEG_0_125 = -0.125F;
    private static final float MODEL_OFFSET_Y = 1.501F;
    private static final float FLOAT_NEG_0_2 = -0.2F;
    private static final float WING_TILT_RADIANS = 0.5F;
    private static final float FLOAT_NEG_0_12 = -0.12F;
    private static final WingPose GLIDING_POSE = new WingPose(0.14F, 0.82F, 0.95F, 0.1F, 0.58F, 0.05F, 0.06F, -5.0F, -2.0F, 0.13F);
    private static final WingPose SWIMMING_POSE = new WingPose(0.14F, 0.78F, 0.95F, 0.1F, 0.5F, 0.05F, 0.06F, -5.0F, -2.0F, 0.18F);
    private static final WingPose STANDING_POSE = new WingPose(0.1F, 1.0F, 1.0F, 0.18F, 4.5F, 0.06F, 0.02F, -11.0F, -4.0F, 0.12F);
    private final BufferAllocator bufferAllocator = new BufferAllocator(65536);

    public static Wings get() {
        return Instance.get(Wings.class);
    }

    private OutlinePoint[] wingOutline() {
        return switch (this.type.getValue()) {
            case "Crystal" -> C_IJS5;
            case "Demon" -> C_IJS8;
            case "Fairy" -> C_IJS7;
            case "Phoenix" -> C_IJS4;
            case "Mechanical" -> C_IJS6;
            case "Butterfly" -> C_IJS3;
            case "Dragon" -> C_IJS2;
            default -> OUTLINE_POINTS;
        };
    }

    private int[] ribIndices() {
        return this.wingOutline().length <= 10 ? SHORT_OUTLINE_RIBS : LONG_OUTLINE_RIBS;
    }

    @Override
    public void onEnable() {
        super.onEnable();
    }

    @EventHandler
    public void onRender(EventRender3D event) {
        if (mc.player != null && mc.world != null) {
            if (this.self.getValue() || this.players.getValue()) {
                float tickDelta = event.getTickDelta();
                Vec3d cameraPos = mc.gameRenderer.getCamera().getCameraPos();
                Immediate immediate = VertexConsumerProvider.immediate(this.bufferAllocator);
                if (this.self.getValue() && mc.player.isAlive() && !mc.options.getPerspective().isFirstPerson() && !Emotes.isPlaying()) {
                    this.renderWings(immediate, event.getMatrixStack(), mc.player, tickDelta, cameraPos);
                }

                if (this.players.getValue()) {
                    for (PlayerEntity player : mc.world.getPlayers()) {
                        if (player != mc.player && player.isAlive() && !player.isRemoved() && !(mc.player.distanceTo(player) > 32.0F)) {
                            this.renderWings(immediate, event.getMatrixStack(), player, tickDelta, cameraPos);
                        }
                    }
                }

                immediate.draw();
            }
        }
    }

    private int currentColor() {
        return switch (this.colorMode.getValue()) {
            case "Rainbow" -> ColorUtil.getGlobalRainbow(this.rainbowSpeed.getValue());
            case "Custom" -> this.wingColor.getValue();
            default -> ThemeProvider.getVisualColor();
        };
    }

    private void renderWings(Immediate immediate, MatrixStack matrices, PlayerEntity player, float deltaTicks, Vec3d vec) {
        Vec3d lerpedPos = player.getLerpedPos(deltaTicks);
        double x = lerpedPos.x - vec.x;
        double d = Speed.tpAuraRenderY(player, lerpedPos.y) - vec.y;
        double z = lerpedPos.z - vec.z;
        float f = MathHelper.lerpAngleDegrees(deltaTicks, player.lastBodyYaw, player.bodyYaw);
        float f2 = MathHelper.clamp(player.limbAnimator.getSpeed(), 0.0F, 1.0F);
        WingPose helper = player.isGliding() ? GLIDING_POSE : (player.isSwimming() ? SWIMMING_POSE : STANDING_POSE);
        float f3 = 0.0F;
        if (this.flapping.getValue()) {
            float f4 = this.flapStrength.getValue() / 30.0F;
            float f5 = this.flapSpeed.getValue() / 3.0F;
            f3 = (float)Math.sin((player.age + deltaTicks) * helper.flapSpeed * f5) * helper.flapAmplitude * f4;
        }

        float f6 = (8.0F + f3 + f2 * helper.motionSpreadBoost) * helper.openMultiplier;
        float x2 = this.size.getValue() * helper.scaleMultiplier;
        int color = this.currentColor();
        if ((color >> 24 & 0xFF) == 0) {
            color |= -16777216;
        }

        int i2 = mixColors(color, -1, 0.28F);
        int i3 = mixColors(color, -1, 0.55F);
        boolean flag = !this.throughWalls.getValue();
        boolean inSneakingPose = player.isInSneakingPose();
        MatrixStack matrices2 = new MatrixStack();
        matrices2.multiplyPositionMatrix(matrices.peek().getPositionMatrix());
        matrices2.translate(x, d + (inSneakingPose ? -0.125F : 0.0F), z);
        applyBodyRotation(matrices2, player, f, deltaTicks);
        matrices2.translate(0.0F, MODEL_OFFSET_Y, 0.0F);
        if (inSneakingPose) {
            matrices2.translate(0.0F, -0.2F, 0.0F);
            matrices2.multiply(RotationAxis.POSITIVE_X.rotation(-0.5F));
        }

        matrices2.translate(0.0F, -0.12F + this.heightOffset.getValue(), helper.anchorZ + this.depthOffset.getValue());
        matrices2.scale(x2, x2, x2);
        this.renderWing(immediate, matrices2, -1.0F, f6, color, i2, i3, helper, flag);
        this.renderWing(immediate, matrices2, 1.0F, f6, color, i2, i3, helper, flag);
    }

    private void renderWing(
        Immediate immediate, MatrixStack matrices, float f, float f2, int i, int i2, int i3, WingPose helper, boolean flag
    ) {
        OutlinePoint[] helper2s = this.wingOutline();
        int[] ribIndices = this.ribIndices();
        matrices.push();
        matrices.translate(f * helper.sideOffset, helper.sideYOffset, helper.sideZOffset);
        matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(f * f2));
        matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(f * helper.sideRoll));
        matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(helper.sidePitch));
        Matrix4f positionMatrix = matrices.peek().getPositionMatrix();
        float opacity = this.opacity.getValue();
        RenderLayer renderLayer = flag ? TRIANGLE_LAYER : TRIANGLE_NO_DEPTH_LAYER;
        VertexConsumer buffer = immediate.getBuffer(renderLayer);
        this.addWingFan(
            buffer, positionMatrix, f, helper2s, 1.0F, withAlpha(i, (int)(235.0F * opacity)), withAlpha(i, (int)(140.0F * opacity))
        );
        this.addWingFan(
            immediate.getBuffer(renderLayer),
            positionMatrix,
            f,
            helper2s,
            1.15F,
            withAlpha(i2, (int)(130.0F * opacity)),
            withAlpha(i2, (int)(45.0F * opacity))
        );
        this.addWingFan(
            immediate.getBuffer(renderLayer),
            positionMatrix,
            f,
            helper2s,
            0.78F,
            withAlpha(i3, (int)(180.0F * opacity)),
            withAlpha(i3, (int)(60.0F * opacity))
        );
        RenderLayer renderLayer2 = flag ? STRIP_LAYER : STRIP_NO_DEPTH_LAYER;
        VertexConsumer buffer2 = immediate.getBuffer(renderLayer2);

        for (OutlinePoint helper2 : helper2s) {
            buffer2.vertex(positionMatrix, f * helper2.x, helper2.y, 0.0F).color(withAlpha(i, (int)(255.0F * opacity)));
        }

        buffer2.vertex(positionMatrix, f * helper2s[0].x, helper2s[0].y, 0.0F).color(withAlpha(i, (int)(255.0F * opacity)));
        RenderLayer renderLayer3 = flag ? LINE_LAYER : LINE_NO_DEPTH_LAYER;
        VertexConsumer buffer3 = immediate.getBuffer(renderLayer3);

        for (int ribIndice : ribIndices) {
            if (ribIndice < helper2s.length) {
                OutlinePoint helper22 = helper2s[ribIndice];
                int argb = withAlpha(i2, (int)(220.0F * opacity));
                buffer3.vertex(positionMatrix, 0.0F, 0.0F, 0.0F).color(argb);
                buffer3.vertex(positionMatrix, f * helper22.x * 0.96F, helper22.y * 0.96F, 0.0F).color(this.scaleAlpha(argb, helper22.alphaMul));
            }
        }

        matrices.pop();
    }

    private void addWingFan(VertexConsumer vertexConsumer, Matrix4f matrix, float f, OutlinePoint[] helper2s, float f2, int argb, int i) {
        for (int j = 0; j < helper2s.length; j++) {
            OutlinePoint helper = helper2s[j];
            OutlinePoint helper22 = helper2s[(j + 1) % helper2s.length];
            vertexConsumer.vertex(matrix, 0.0F, 0.0F, 0.0F).color(argb);
            vertexConsumer.vertex(matrix, f * helper.x * f2, helper.y * f2, 0.0F).color(this.scaleAlpha(i, helper.alphaMul));
            vertexConsumer.vertex(matrix, f * helper22.x * f2, helper22.y * f2, 0.0F).color(this.scaleAlpha(i, helper22.alphaMul));
        }
    }

    private int scaleAlpha(int i, float f) {
        float f2 = Math.max(0.4F, f);
        return withAlpha(i, Math.max(0, Math.min(255, (int)(alphaOf(i) * f2))));
    }

    private static int withAlpha(int i, int value) {
        return MathHelper.clamp(value, 0, 255) << 24 | i & 16777215;
    }

    private static int alphaOf(int i) {
        return i >> 24 & 0xFF;
    }

    private static int mixColors(int i, int i2, float f) {
        int i3 = (int)((i >> 16 & 0xFF) + ((i2 >> 16 & 0xFF) - (i >> 16 & 0xFF)) * f);
        int i4 = (int)((i >> 8 & 0xFF) + ((i2 >> 8 & 0xFF) - (i >> 8 & 0xFF)) * f);
        int i5 = (int)((i & 0xFF) + ((i2 & 0xFF) - (i & 0xFF)) * f);
        int value = (int)(alphaOf(i) + (alphaOf(i2) - alphaOf(i)) * f);
        return MathHelper.clamp(value, 0, 255) << 24 | i3 << 16 | i4 << 8 | i5;
    }

    public static void applyBodyRotation(MatrixStack matrices, PlayerEntity player, float f, float tickProgress) {
        matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(180.0F - f));
        float lerpedPitch = player.getLerpedPitch(tickProgress);
        if (player.isGliding()) {
            float f2 = player.getGlidingTicks() + tickProgress;
            float f3 = MathHelper.clamp(f2 * f2 / 100.0F, 0.0F, 1.0F);
            if (!player.isUsingRiptide()) {
                matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(f3 * (-90.0F - lerpedPitch)));
            }

            Vec3d rotationVec = player.getRotationVec(tickProgress);
            Vec3d velocity = player.getVelocity();
            if (velocity.horizontalLengthSquared() > 1.0E-5 && rotationVec.horizontalLengthSquared() > 1.0E-5) {
                double dotProduct = velocity.getHorizontal().normalize().dotProduct(rotationVec.getHorizontal().normalize());
                double d2 = velocity.x * rotationVec.z - velocity.z * rotationVec.x;
                matrices.multiply(RotationAxis.POSITIVE_Y.rotation((float)(Math.signum(d2) * Math.acos(Math.min(1.0, Math.abs(dotProduct))))));
            }
        } else {
            float leaningPitch = player.getLeaningPitch(tickProgress);
            if (leaningPitch > 0.0F) {
                float end = player.isTouchingWater() ? -90.0F - lerpedPitch : -90.0F;
                matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(MathHelper.lerp(leaningPitch, 0.0F, end)));
                if (player.isSwimming()) {
                    matrices.translate(0.0F, -1.0F, 0.3F);
                }
            }
        }
    }

    @Environment(EnvType.CLIENT)
    private static final class WingPose {
        final float anchorZ;
        final float openMultiplier;
        final float scaleMultiplier;
        final float motionSpreadBoost;
        final float flapAmplitude;
        final float sideOffset;
        final float sideYOffset;
        final float sideZOffset;
        final float sideRoll;
        final float sidePitch;
        final float flapSpeed;

        WingPose(float anchorZ, float openMultiplier, float scaleMultiplier, float motionSpreadBoost, float flapAmplitude, float sideOffset, float sideZOffset, float sideRoll, float sidePitch, float flapSpeed) {
            this.anchorZ = anchorZ;
            this.openMultiplier = openMultiplier;
            this.scaleMultiplier = scaleMultiplier;
            this.motionSpreadBoost = motionSpreadBoost;
            this.flapAmplitude = flapAmplitude;
            this.sideOffset = sideOffset;
            this.sideYOffset = 0.0F;
            this.sideZOffset = sideZOffset;
            this.sideRoll = sideRoll;
            this.sidePitch = sidePitch;
            this.flapSpeed = flapSpeed;
        }
    }

    @Environment(EnvType.CLIENT)
    private static final class OutlinePoint {
        final float x;
        final float y;
        final float alphaMul;

        OutlinePoint(float x2, float y2, float alphaMul) {
            this.x = x2;
            this.y = y2;
            this.alphaMul = alphaMul;
        }
    }
}
