package zelesta.topka.features.module.impl.render;

import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.vertex.VertexFormat.DrawMode;
import java.awt.Color;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;
import java.util.WeakHashMap;
import java.util.function.Function;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.block.BlockState;
import net.minecraft.block.CarpetBlock;
import net.minecraft.block.PlantBlock;
import net.minecraft.client.gl.Framebuffer;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.RenderSetup;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.VertexConsumerProvider.Immediate;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.client.util.BufferAllocator;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.client.util.math.MatrixStack.Entry;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.Identifier;
import net.minecraft.util.Util;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction.Axis;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RotationAxis;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.shape.VoxelShape;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector4f;
import zelesta.topka.features.module.api.Category;
import zelesta.topka.features.module.api.Module;
import zelesta.topka.features.module.api.ModuleInfo;
import zelesta.topka.features.module.api.settings.impl.BooleanSetting;
import zelesta.topka.features.module.api.settings.impl.ColorSetting;
import zelesta.topka.features.module.api.settings.impl.ModeSetting;
import zelesta.topka.features.module.api.settings.impl.SliderSetting;
import zelesta.topka.other.manager.event_impl.EventJump;
import zelesta.topka.other.manager.event_impl.EventRender3D;
import zelesta.topka.other.manager.event_impl.EventTick;
import zelesta.topka.other.manager.events.orbit.EventHandler;
import zelesta.topka.other.utils.animation.Animation;
import zelesta.topka.other.utils.animation.Easing;
import zelesta.topka.other.utils.animation.Easings;
import zelesta.topka.other.utils.colors.ColorUtil;
import zelesta.topka.other.utils.render.GlassRipplePipeline;
import zelesta.topka.other.utils.render.JumpDecalRenderer;

@ModuleInfo(
    name = "Jump Circle",
    desc = "Jump ring effect",
    category = Category.RENDER
)
@Environment(EnvType.CLIENT)
public class JumpCircle extends Module {
    private final List<Circle> circles = new ArrayList<>();
    public SliderSetting size_c = new SliderSetting(this, "Size", 1.0F, 0.2F, 3.0F, 0.1F);
    public BooleanSetting glow = new BooleanSetting(this, "Glow", true).setVisible(() -> this.usesTexturedQuad() || this.isSmoothGlow());
    public BooleanSetting allPlayers = new BooleanSetting(this, "All players", false);
    public ModeSetting style = new ModeSetting(
        this,
        "Style",
        "Romb",
        "Smooth Glow",
        "Distortion",
        "Rift",
        "Nova",
        "Fracture",
        "Portal",
        "Sci-Fi",
        "Ripple Wave",
        "Terrain",
        "Vortex",
        "Iridescent",
        "Boxes"
    );
    public SliderSetting waveWidth = new SliderSetting(this, "Wave width", 1.0F, 0.05F, 1.5F, 0.05F)
        .setVisible(() -> this.style.is("Ripple Wave"));
    public SliderSetting waveStrength = new SliderSetting(this, "Wave strength", 2.0F, 0.1F, 2.0F, 0.1F)
        .setVisible(() -> this.style.is("Ripple Wave"));
    public SliderSetting decalWarp = new SliderSetting(this, "Warp", 1.0F, 0.0F, 3.0F, 0.05F).setVisible(this::usesDistortion);
    public SliderSetting decalWidth = new SliderSetting(this, "Ring width", 1.0F, 0.3F, 3.0F, 0.05F)
        .setVisible(() -> this.usesDistortion() || this.isSmoothGlow());
    public BooleanSetting decalChroma = new BooleanSetting(this, "Chromatic edge", true).setVisible(() -> this.style.is("Distortion"));
    public SliderSetting decalGlow = new SliderSetting(this, "Glow strength", 1.0F, 0.0F, 3.0F, 0.05F)
        .setVisible(() -> this.usesDistortion() || this.isSmoothGlow() && this.glow.getValue());
    public SliderSetting crackDensity = new SliderSetting(this, "Crack lines", 8.0F, 4.0F, 16.0F, 1.0F)
        .setVisible(() -> this.style.is("Fracture"));
    public SliderSetting soulsCount = new SliderSetting(this, "Souls count", 6.0F, 2.0F, 16.0F, 1.0F)
        .setVisible(() -> this.style.is("Fracture"));
    public ModeSetting animation = new ModeSetting(this, "Animation", "Smooth", "Bounce", "Elastic", "Pop");
    public ModeSetting colorMode = new ModeSetting(this, "Color", "Theme", "Rainbow", "Custom");
    public SliderSetting rainbowSpeed = new SliderSetting(this, "Rainbow speed", 1.0F, 0.1F, 4.0F, 0.1F)
        .setVisible(() -> this.colorMode.is("Rainbow"));
    public ColorSetting customColor = new ColorSetting(this, "Custom color", -6862849).setVisible(() -> this.colorMode.is("Custom"));
    public SliderSetting lifetime = new SliderSetting(this, "Lifetime", 800.0F, 200.0F, 2500.0F, 50.0F);
    public SliderSetting spinSpeed = new SliderSetting(this, "Spin speed", 0.0F, 0.0F, 5.0F, 0.1F);
    public SliderSetting circlesPerJump = new SliderSetting(this, "Circles per jump", 1.0F, 1.0F, 5.0F, 1.0F);
    private final WeakHashMap<UUID, Boolean> weakHashMap = new WeakHashMap<>();
    BufferAllocator allocator = new BufferAllocator(262144);
    private final Vector3f normal = new Vector3f();
    private static final int BUFFER_SIZE = 1024;
    private static final RenderPipeline TEXTURED_PIPELINE = RenderPipelines.register(
        RenderPipeline.builder(RenderPipelines.POSITION_TEX_COLOR_SNIPPET)
            .withLocation(Identifier.of("client", "pipeline/world/textured_quads"))
            .withVertexFormat(VertexFormats.POSITION_TEXTURE_COLOR, DrawMode.QUADS)
            .withCull(false)
            .withDepthTestFunction(DepthTestFunction.LEQUAL_DEPTH_TEST)
            .withDepthWrite(false)
            .withBlend(BlendFunction.LIGHTNING)
            .build()
    );
    public static final Function<Identifier, RenderLayer> ROMB_ESP = Util.memoize(id -> {
        RenderSetup renderSetup = RenderSetup.builder(TEXTURED_PIPELINE).texture("Sampler0", id).translucent().expectedBufferSize(1536).build();
        return RenderLayer.of("wtex", renderSetup);
    });
    private static final RenderPipeline RING_PIPELINE = RenderPipelines.register(
        RenderPipeline.builder(RenderPipelines.POSITION_COLOR_SNIPPET)
            .withLocation(Identifier.of("client", "jumpcircle_ring"))
            .withVertexFormat(VertexFormats.POSITION_COLOR, DrawMode.QUADS)
            .withCull(false)
            .withDepthTestFunction(DepthTestFunction.LEQUAL_DEPTH_TEST)
            .withDepthWrite(false)
            .withBlend(BlendFunction.LIGHTNING)
            .build()
    );
    private static final RenderLayer RING_LAYER = RenderLayer.of(
        "jumpcircle_ring", RenderSetup.builder(RING_PIPELINE).expectedBufferSize(4096).build()
    );
    private static final Identifier ROMB_TEXTURE = Identifier.of("client", "textures/visuals/jump_new.png");
    private static final Identifier PORTAL_TEXTURE = Identifier.of("client", "textures/visuals/jumpcircle/bk_portal.png");
    private static final Identifier SCIFI_TEXTURE = Identifier.of("client", "textures/visuals/jumpcircle/bk_scifi.png");
    private static final float RIPPLE_RADIUS = 1.5F;
    private static final float RIPPLE_EXPAND_FRACTION = 0.35F;
    private static final float RIPPLE_DRIFT = 0.18F;
    private static final float DECAL_RADIUS = 1.6F;
    private static final float SMOOTH_GLOW_RADIUS = 1.0F;
    private final JumpDecalRenderer jumpDecalRenderer = new JumpDecalRenderer();
    private final float[] uniformValues = new float[408];
    private final Matrix4f viewProjection = new Matrix4f();
    private final Matrix4f inverseViewProjection = new Matrix4f();
    private static final int SEGMENTS = 48;
    private static final float[] COS_TABLE = new float[49];
    private static final float[] SIN_TABLE = new float[49];

    @EventHandler
    public void onJump(EventJump event) {
        int i = Math.max(1, this.circlesPerJump.getValue().intValue());

        for (int j = 0; j < i; j++) {
            this.circles.add(new Circle(this, mc.player.getEntityPos().add(0.0, 0.05, 0.0)));
        }
    }

    @EventHandler
    public void onTick(EventTick event) {
        if (this.allPlayers.getValue() && mc.player != null && mc.world != null) {
            for (PlayerEntity player : mc.world.getPlayers()) {
                if (player != mc.player && Boolean.TRUE.equals(this.weakHashMap.put(player.getUuid(), player.isOnGround())) && !player.isOnGround()
                    )
                 {
                    this.circles.add(new Circle(this, player.getEntityPos().add(0.0, 0.05, 0.0)));
                }
            }
        }
    }

    private long lifetimeMs() {
        return Math.max(200L, this.lifetime.getValue().longValue());
    }

    private int colorAt(int i) {
        return switch (this.colorMode.getValue()) {
            case "Rainbow" -> ColorUtil.getGlobalRainbow(this.rainbowSpeed.getValue());
            case "Custom" -> this.customColor.getValue();
            default -> ColorUtil.fade(i);
        };
    }

    private Identifier overlayTexture() {
        return switch (this.style.getValue()) {
            case "Portal" -> PORTAL_TEXTURE;
            case "Sci-Fi" -> SCIFI_TEXTURE;
            default -> ROMB_TEXTURE;
        };
    }

    @EventHandler
    public void onRender(EventRender3D event) {
        if (!this.circles.isEmpty()) {
            long currentTimeMillis = System.currentTimeMillis();
            long l = 800L + this.lifetimeMs();
            this.circles.removeIf(helper -> currentTimeMillis - helper.spawnTime > l);
            if (!this.circles.isEmpty()) {
                if (!this.usesDistortion() && !this.isSmoothGlow()) {
                    if (this.style.is("Ripple Wave")) {
                        this.renderRippleWaves(event, currentTimeMillis);
                    } else {
                        Immediate immediate = VertexConsumerProvider.immediate(this.allocator);
                        MatrixStack matrixStack = event.getMatrixStack();
                        int colorAt = this.colorAt(1);
                        int s = 255;

                        for (Circle circle : this.circles) {
                            if (currentTimeMillis - circle.spawnTime > this.lifetimeMs() && !circle.fadingOut) {
                                circle.fadeAnimation.animate(0.0, 0.5, Easings.SINE_OUT);
                                circle.scaleAnimation.animate(2.0, 0.5, Easings.SINE_OUT);
                                circle.fadingOut = true;
                            }

                            circle.fadeAnimation.update();
                            circle.scaleAnimation.update();
                            float scaleAnimation = (float)circle.scaleAnimation.getValue();
                            double x = circle.position.x - mc.gameRenderer.getCamera().getCameraPos().x;
                            double y = circle.position.y - mc.gameRenderer.getCamera().getCameraPos().y;
                            double z = circle.position.z - mc.gameRenderer.getCamera().getCameraPos().z;
                            float f2 = this.size_c.getValue() * scaleAnimation;
                            float deg = this.spinSpeed.getValue() * (float)(currentTimeMillis - circle.spawnTime) / 1000.0F * 360.0F;
                            float f3 = 1.0F;
                            if (!(f2 <= 0.0F)) {
                                int alpha = (int)(s * f3 * circle.fadeAnimation.get());
                                matrixStack.push();
                                matrixStack.translate(x, y, z);
                                boolean flag = this.usesTexturedQuad();
                                if (flag) {
                                    matrixStack.multiply(RotationAxis.POSITIVE_X.rotationDegrees(90.0F));
                                }

                                if (deg != 0.0F) {
                                    matrixStack.multiply((flag ? RotationAxis.POSITIVE_Z : RotationAxis.POSITIVE_Y).rotationDegrees(deg));
                                }

                                Entry entry = matrixStack.peek();
                                Matrix4f positionMatrix = entry.getPositionMatrix();
                                Matrix3f normalMatrix = entry.getNormalMatrix();
                                if (this.style.is("Nova")) {
                                    VertexConsumer buffer = immediate.getBuffer(RING_LAYER);
                                    drawNova(buffer, positionMatrix, f2, (float)(currentTimeMillis - circle.spawnTime), this.colorAt(0), this.colorAt(180), alpha);
                                } else if (this.style.is("Fracture")) {
                                    VertexConsumer vertexConsumer = immediate.getBuffer(RING_LAYER);
                                    int intValue = this.crackDensity.getValue().intValue();
                                    drawCracks(vertexConsumer, positionMatrix, f2, intValue, this.colorAt(0), alpha);
                                    int soulsCount = this.soulsCount.getValue().intValue();
                                    drawSouls(vertexConsumer, positionMatrix, f2, soulsCount, (float)(currentTimeMillis - circle.spawnTime), this.colorAt(180), alpha);
                                } else if (this.style.is("Terrain")) {
                                    VertexConsumer buffer3 = immediate.getBuffer(RING_LAYER);
                                    this.drawTerrainRing(
                                        buffer3,
                                        matrixStack,
                                        circle.position,
                                        f2,
                                        (float)(currentTimeMillis - circle.spawnTime),
                                        this.colorAt(0),
                                        this.colorAt(180),
                                        alpha
                                    );
                                } else if (this.style.is("Vortex")) {
                                    VertexConsumer buffer4 = immediate.getBuffer(RING_LAYER);
                                    drawVortex(buffer4, positionMatrix, f2, (float)(currentTimeMillis - circle.spawnTime), this.colorAt(0), this.colorAt(180), alpha);
                                } else if (this.style.is("Iridescent")) {
                                    VertexConsumer buffer5 = immediate.getBuffer(RING_LAYER);
                                    drawIridescent(buffer5, positionMatrix, f2, (float)(currentTimeMillis - circle.spawnTime), alpha);
                                } else if (this.style.is("Boxes")) {
                                    VertexConsumer buffer6 = immediate.getBuffer(RING_LAYER);
                                    drawBoxes(
                                        buffer6,
                                        positionMatrix,
                                        f2,
                                        (float)(currentTimeMillis - circle.spawnTime) / Math.max(200.0F, (float)this.lifetimeMs()),
                                        this.colorAt(0),
                                        this.colorAt(180),
                                        alpha
                                    );
                                } else {
                                    VertexConsumer buffer7 = immediate.getBuffer(ROMB_ESP.apply(this.overlayTexture()));
                                    this.drawTexturedQuad(
                                        buffer7,
                                        positionMatrix,
                                        normalMatrix,
                                        -f2 / 2.0F,
                                        -f2 / 2.0F,
                                        f2,
                                        f2,
                                        new int[]{this.colorAt(0), this.colorAt(90), this.colorAt(180), this.colorAt(360)},
                                        alpha
                                    );
                                }

                                matrixStack.pop();
                                if (flag && this.glow.getValue()) {
                                    matrixStack.push();
                                    matrixStack.translate(x, y, z);
                                    this.drawRombGlow(immediate, matrixStack, f2, f3 * circle.fadeAnimation.get());
                                    matrixStack.pop();
                                }
                            }
                        }

                        immediate.draw();
                    }
                } else {
                    this.renderDecals(event, currentTimeMillis);
                }
            }
        }
    }

    private boolean usesDistortion() {
        return this.style.is("Distortion") || this.style.is("Rift");
    }

    private boolean isSmoothGlow() {
        return this.style.is("Smooth Glow");
    }

    @Override
    public void onDisable() {
        super.onDisable();
        this.jumpDecalRenderer.reset();
    }

    private void renderDecals(EventRender3D event, long l) {
        if (mc.getFramebuffer() != null) {
            Framebuffer framebuffer = mc.getFramebuffer();
            Vec3d cameraPos = mc.gameRenderer.getCamera().getCameraPos();
            boolean flag = this.style.is("Rift");
            boolean isSmoothGlow = this.isSmoothGlow();
            float f = (isSmoothGlow ? 1.0F : DECAL_RADIUS) * this.size_c.getValue() * (flag ? 1.15F : 1.0F);
            float f2 = isSmoothGlow ? 0.07F : (flag ? 0.05F : 0.16F);
            double d = isSmoothGlow ? 1.35 : (flag ? 1.15 : 1.6);
            this.viewProjection.set(event.getProjectionMatrix()).mul(event.getMatrixStack().peek().getPositionMatrix());
            this.viewProjection.invert(this.inverseViewProjection);
            Vector4f vector4f = new Vector4f();
            Arrays.fill(this.uniformValues, 0.0F);
            int i = 0;

            for (int j = this.circles.size() - 1; j >= 0 && i < 24; j--) {
                Circle helper = this.circles.get(j);
                if (l - helper.spawnTime > this.lifetimeMs() && !helper.fadingOut) {
                    helper.fadeAnimation.animate(0.0, 0.5, Easings.SINE_OUT);
                    helper.scaleAnimation.animate(d, 0.5, Easings.SINE_OUT);
                    helper.fadingOut = true;
                }

                helper.fadeAnimation.update();
                helper.scaleAnimation.update();
                float animation = (float)helper.fadeAnimation.getValue();
                float scaleAnimation = (float)helper.scaleAnimation.getValue();
                if (!(animation <= 0.01F) && !(scaleAnimation <= 0.01F)) {
                    float f5 = (float)(helper.position.x - cameraPos.x);
                    float f6 = (float)(helper.position.y - 0.05 - cameraPos.y);
                    float f7 = (float)(helper.position.z - cameraPos.z);
                    vector4f.set(f5, f6, f7, 1.0F);
                    this.viewProjection.transform(vector4f);
                    float f8 = vector4f.w > 0.01F ? vector4f.x / vector4f.w * 0.5F + 0.5F : 0.5F;
                    float f9 = vector4f.w > 0.01F ? vector4f.y / vector4f.w * 0.5F + 0.5F : 0.5F;
                    float f10 = (float)(l - helper.spawnTime) / 1000.0F;
                    int colorAt = this.colorAt(isSmoothGlow ? 0 : (int)(f10 * 120.0F) % 360);
                    int i3 = 24 + i * 16;
                    this.uniformValues[i3] = f5;
                    this.uniformValues[i3 + 1] = f6;
                    this.uniformValues[i3 + 2] = f7;
                    this.uniformValues[i3 + 3] = f * scaleAnimation;
                    this.uniformValues[i3 + 4] = f2 * this.decalWidth.getValue() * (0.6F + 0.4F * this.size_c.getValue());
                    this.uniformValues[i3 + 5] = animation;
                    this.uniformValues[i3 + 6] = isSmoothGlow
                        ? f10 * (0.6F + this.spinSpeed.getValue() * (float) (Math.PI * 2))
                        : (float)(helper.spawnTime % 9973L) * 0.013F;
                    this.uniformValues[i3 + 7] = isSmoothGlow ? 2.0F : (flag ? 1.0F : 0.0F);
                    this.uniformValues[i3 + 8] = (colorAt >> 16 & 0xFF) / 255.0F;
                    this.uniformValues[i3 + 9] = (colorAt >> 8 & 0xFF) / 255.0F;
                    this.uniformValues[i3 + 10] = (colorAt & 0xFF) / 255.0F;
                    this.uniformValues[i3 + 12] = f8;
                    this.uniformValues[i3 + 13] = f9;
                    if (isSmoothGlow) {
                        int colorAt2 = this.colorAt(180);
                        this.uniformValues[i3 + 11] = (colorAt2 >> 16 & 0xFF) / 255.0F;
                        this.uniformValues[i3 + 14] = (colorAt2 >> 8 & 0xFF) / 255.0F;
                        this.uniformValues[i3 + 15] = (colorAt2 & 0xFF) / 255.0F;
                    }

                    i++;
                }
            }

            if (i != 0) {
                this.uniformValues[0] = i;
                this.uniformValues[1] = (float)(l % 100000L) / 1000.0F;
                this.uniformValues[2] = framebuffer.textureWidth;
                this.uniformValues[3] = framebuffer.textureHeight;
                this.uniformValues[4] = 14.0F * this.decalWarp.getValue() * (framebuffer.textureHeight / 1080.0F + 0.25F);
                this.uniformValues[5] = this.decalChroma.getValue() ? 1.4F : 0.0F;
                this.uniformValues[6] = isSmoothGlow && !this.glow.getValue() ? 0.0F : this.decalGlow.getValue();
                this.uniformValues[7] = isSmoothGlow ? 1.0F : 0.0F;
                this.inverseViewProjection.get(this.uniformValues, 8);
                this.jumpDecalRenderer.apply(framebuffer, this.uniformValues);
            }
        }
    }

    private void renderRippleWaves(EventRender3D event, long l) {
        Vec3d cameraPos = mc.gameRenderer.getCamera().getCameraPos();
        float lifetimeMs = (float)this.lifetimeMs();
        float f2 = lifetimeMs * 0.35F;
        float f3 = lifetimeMs - f2;
        float f4 = 1.5F * this.size_c.getValue();
        List<GlassRipplePipeline.JumpRing> spot3s = new ArrayList<>();

        for (Circle helper : this.circles) {
            float f5 = (float)(l - helper.spawnTime);
            if (!(f5 >= lifetimeMs)) {
                float radius;
                float glow;
                if (f5 < f2) {
                    glow = 1.0F - (float)Math.pow(1.0F - f5 / f2, 3.0);
                    radius = f4 * glow;
                } else {
                    float f8 = (f5 - f2) / f3;
                    radius = f4 * (1.0F + f8 * 0.18F);
                    glow = (1.0F - f8) * (1.0F - f8);
                }

                if (!(radius <= 0.001F) && !(glow <= 0.001F)) {
                    float thickness = this.waveWidth.getValue() * (1.0F - 0.5F * f5 / lifetimeMs);
                    spot3s.add(GlassRipplePipeline.jumpWave(helper.position, cameraPos, radius, thickness, this.waveStrength.getValue() * glow, glow));
                }
            }
        }

        GlassRipplePipeline.renderJumpWaves(
            spot3s, this.colorAt(0), event.getMatrixStack().peek().getPositionMatrix(), event.getProjectionMatrix()
        );
    }

    private static void drawNova(VertexConsumer vertexConsumer, Matrix4f matrix, float f, float f2, int i, int i2, int alpha) {
        int red = i >> 16 & 0xFF;
        int green = i >> 8 & 0xFF;
        int blue = i & 0xFF;
        int red2 = i2 >> 16 & 0xFF;
        int green2 = i2 >> 8 & 0xFF;
        int blue2 = i2 & 0xFF;
        float f3 = f * 0.28F;

        for (int j = 0; j < 48; j++) {
            float f4 = COS_TABLE[j];
            float f5 = SIN_TABLE[j];
            float f6 = COS_TABLE[j + 1];
            float f7 = SIN_TABLE[j + 1];
            vertexConsumer.vertex(matrix, 0.0F, 0.0F, 0.0F).color(red, green, blue, alpha);
            vertexConsumer.vertex(matrix, f4 * f3, 0.0F, f5 * f3).color(red2, green2, blue2, (int)(alpha * 0.4F));
            vertexConsumer.vertex(matrix, f6 * f3, 0.0F, f7 * f3).color(red2, green2, blue2, (int)(alpha * 0.4F));
            vertexConsumer.vertex(matrix, 0.0F, 0.0F, 0.0F).color(red, green, blue, alpha);
        }

        int b = 16;
        float f8 = (float)(Math.PI / b);

        for (int k = 0; k < b; k++) {
            float value = (float)(k * 2.0 * Math.PI / b) + f2 * 0.0015F;
            boolean flag = k % 2 == 0;
            float f9 = f * (flag ? 1.0F + 0.18F * MathHelper.sin(f2 * 0.008F + k) : 0.58F);
            float f10 = MathHelper.cos(value);
            float f11 = MathHelper.sin(value);
            float f12 = MathHelper.cos(value - f8 * 0.7F);
            float f13 = MathHelper.sin(value - f8 * 0.7F);
            float f14 = MathHelper.cos(value + f8 * 0.7F);
            float f15 = MathHelper.sin(value + f8 * 0.7F);
            float f16 = f3 * 0.85F;
            vertexConsumer.vertex(matrix, f12 * f16, 0.0F, f13 * f16).color(red, green, blue, alpha);
            vertexConsumer.vertex(matrix, f10 * f9, 0.0F, f11 * f9).color(red2, green2, blue2, 0);
            vertexConsumer.vertex(matrix, f10 * f9, 0.0F, f11 * f9).color(red2, green2, blue2, 0);
            vertexConsumer.vertex(matrix, f14 * f16, 0.0F, f15 * f16).color(red, green, blue, alpha);
        }

        int b2 = 12;

        for (int l = 0; l < b2; l++) {
            float value2 = (float)(l * 2.0 * Math.PI / b2) + f2 * 0.003F;
            float f17 = f * (0.6F + 0.35F * MathHelper.sin(f2 * 0.005F + l * 1.7F));
            float x = MathHelper.cos(value2) * f17;
            float z = MathHelper.sin(value2) * f17;
            float f18 = f * 0.045F;
            int alpha2 = (int)(alpha * (0.4F + 0.6F * MathHelper.sin(f2 * 0.01F + l)));
            vertexConsumer.vertex(matrix, x - f18, 0.0F, z).color(red, green, blue, 0);
            vertexConsumer.vertex(matrix, x, 0.0F, z + f18).color(red2, green2, blue2, alpha2);
            vertexConsumer.vertex(matrix, x + f18, 0.0F, z).color(red, green, blue, 0);
            vertexConsumer.vertex(matrix, x, 0.0F, z - f18).color(red2, green2, blue2, alpha2);
        }
    }

    private static void drawCracks(VertexConsumer vertexConsumer, Matrix4f matrix, float f, int i, int i2, int alpha) {
        int red = i2 >> 16 & 0xFF;
        int green = i2 >> 8 & 0xFF;
        int blue = i2 & 0xFF;
        float f2 = 0.035F;

        for (int j = 0; j < i; j++) {
            float value = (float)(j * Math.PI * 2.0 / i);
            float f3 = MathHelper.cos(value);
            float f4 = MathHelper.sin(value);
            float f5 = f * 0.5F;
            float f6 = (j % 2 == 0 ? 0.15F : -0.15F) * f;
            float f7 = f3 * f5 - f4 * f6;
            float f8 = f4 * f5 + f3 * f6;
            float x = f3 * f;
            float z = f4 * f;
            vertexConsumer.vertex(matrix, -f4 * f2, 0.0F, f3 * f2).color(red, green, blue, alpha);
            vertexConsumer.vertex(matrix, f7 - f4 * f2, 0.0F, f8 + f3 * f2).color(red, green, blue, alpha);
            vertexConsumer.vertex(matrix, f7 + f4 * f2, 0.0F, f8 - f3 * f2).color(red, green, blue, alpha);
            vertexConsumer.vertex(matrix, f4 * f2, 0.0F, -f3 * f2).color(red, green, blue, alpha);
            vertexConsumer.vertex(matrix, f7 - f4 * f2, 0.0F, f8 + f3 * f2).color(red, green, blue, alpha);
            vertexConsumer.vertex(matrix, x, 0.0F, z).color(red, green, blue, 0);
            vertexConsumer.vertex(matrix, x + f4 * (f2 * 0.5F), 0.0F, z - f3 * (f2 * 0.5F)).color(red, green, blue, 0);
            vertexConsumer.vertex(matrix, f7 + f4 * f2, 0.0F, f8 - f3 * f2).color(red, green, blue, alpha);
        }
    }

    private static void drawSouls(VertexConsumer vertexConsumer, Matrix4f matrix, float f, int i, float f2, int i2, int i3) {
        int red = i2 >> 16 & 0xFF;
        int green = i2 >> 8 & 0xFF;
        int blue = i2 & 0xFF;
        float f3 = 0.08F;

        for (int j = 0; j < i; j++) {
            float f4 = j * 137.5F;
            float f5 = (f2 * 0.001F + j * (1.0F / i)) % 1.0F;
            float f6 = f * (0.2F + 0.6F * (j * 37 % 100) / 100.0F);
            float radians = (float)Math.toRadians(f4);
            float x = MathHelper.cos(radians) * f6;
            float z = MathHelper.sin(radians) * f6;
            float y = f5 * 1.2F;
            int alpha = (int)(i3 * (1.0F - f5) * MathHelper.sin(f5 * (float) Math.PI));
            if (alpha > 2) {
                vertexConsumer.vertex(matrix, x - f3, y, z).color(red, green, blue, 0);
                vertexConsumer.vertex(matrix, x, y + f3, z).color(red, green, blue, alpha);
                vertexConsumer.vertex(matrix, x + f3, y, z).color(red, green, blue, 0);
                vertexConsumer.vertex(matrix, x, y - f3, z).color(red, green, blue, alpha);
            }
        }
    }

    private void drawTerrainRing(VertexConsumer vertexConsumer, MatrixStack matrices, Vec3d vec, float f, float f2, int i, int i2, int i3) {
        if (mc.world != null && i3 > 4) {
            Vec3d cameraPos = mc.gameRenderer.getCamera().getCameraPos();
            matrices.push();
            matrices.translate(-(vec.x - cameraPos.x), -(vec.y - cameraPos.y), -(vec.z - cameraPos.z));
            Matrix4f positionMatrix = matrices.peek().getPositionMatrix();
            float f3 = f * 1.15F;
            int b = 48;
            float f4 = 0.14F + 0.06F * MathHelper.sin(f2 * 0.008F);
            float[] floats = new float[b + 1];
            float[] floats2 = new float[b + 1];
            float[] floats3 = new float[b + 1];

            for (int j = 0; j <= b; j++) {
                float value = (float)j / b * (float) (Math.PI * 2);
                double d = vec.x + MathHelper.cos(value) * f3;
                double d2 = vec.z + MathHelper.sin(value) * f3;
                double d3 = this.groundHeight(d, vec.y, d2) + 0.04;
                floats[j] = (float)(d - cameraPos.x);
                floats2[j] = (float)(d3 - cameraPos.y);
                floats3[j] = (float)(d2 - cameraPos.z);
            }

            int i4 = ColorUtil.replAlpha(i, i3);
            int i5 = ColorUtil.replAlpha(i2, i3);

            for (int k = 0; k < b; k++) {
                int argb = (k & 1) == 0 ? i4 : i5;
                int argb2 = argb & 16777215;
                float value2 = (float)k / b * (float) (Math.PI * 2);
                float value3 = (float)(k + 1) / b * (float) (Math.PI * 2);
                float f5 = MathHelper.cos(value2) * f4;
                float f6 = MathHelper.sin(value2) * f4;
                float f7 = MathHelper.cos(value3) * f4;
                float f8 = MathHelper.sin(value3) * f4;
                vertexConsumer.vertex(positionMatrix, floats[k] - f5, floats2[k], floats3[k] - f6).color(argb2);
                vertexConsumer.vertex(positionMatrix, floats[k] + f5, floats2[k], floats3[k] + f6).color(argb);
                vertexConsumer.vertex(positionMatrix, floats[k + 1] + f7, floats2[k + 1], floats3[k + 1] + f8).color(argb);
                vertexConsumer.vertex(positionMatrix, floats[k + 1] - f7, floats2[k + 1], floats3[k + 1] - f8).color(argb2);
                float f9 = 0.28F;
                vertexConsumer.vertex(positionMatrix, floats[k], floats2[k], floats3[k]).color(argb);
                vertexConsumer.vertex(positionMatrix, floats[k], floats2[k] + f9, floats3[k]).color(argb2);
                vertexConsumer.vertex(positionMatrix, floats[k + 1], floats2[k + 1] + f9, floats3[k + 1]).color(argb2);
                vertexConsumer.vertex(positionMatrix, floats[k + 1], floats2[k + 1], floats3[k + 1]).color(argb);
            }

            matrices.pop();
        }
    }

    private double groundHeight(double value, double d, double value2) {
        if (mc.world == null) {
            return d;
        } else {
            int i = MathHelper.floor(value);
            int i2 = MathHelper.floor(value2);
            int i3 = MathHelper.floor(d + 1.5);

            for (int j = 0; j <= 4; j++) {
                BlockPos pos = new BlockPos(i, i3 - j, i2);
                BlockState blockState = mc.world.getBlockState(pos);
                if (!blockState.isAir() && !(blockState.getBlock() instanceof PlantBlock) && !(blockState.getBlock() instanceof CarpetBlock)) {
                    VoxelShape collisionShape = blockState.getCollisionShape(mc.world, pos);
                    if (!collisionShape.isEmpty()) {
                        return pos.getY() + collisionShape.getMax(Axis.Y);
                    }
                }
            }

            return d - 0.05;
        }
    }

    private static void drawVortex(VertexConsumer vertexConsumer, Matrix4f matrix, float f, float f2, int i, int i2, int i3) {
        if (i3 > 4) {
            float f3 = f2 * 0.005F;
            int b = 6;
            int b2 = 16;

            for (int j = 0; j < b; j++) {
                float f4 = f3 + j * (float) (Math.PI * 2) / b;

                for (int k = 0; k < b2; k++) {
                    float f5 = (float)k / b2;
                    float f6 = (float)(k + 1) / b2;
                    float f7 = f * 1.25F * f5;
                    float f8 = f * 1.25F * f6;
                    float value = f4 + f5 * 2.4F;
                    float value2 = f4 + f6 * 2.4F;
                    float f9 = (0.09F - 0.06F * f5) * Math.max(0.5F, f);
                    float f10 = (0.09F - 0.06F * f6) * Math.max(0.5F, f);
                    float f11 = MathHelper.cos(value) * f7;
                    float f12 = MathHelper.sin(value) * f7;
                    float f13 = MathHelper.cos(value2) * f8;
                    float f14 = MathHelper.sin(value2) * f8;
                    float f15 = -MathHelper.sin(value) * f9;
                    float f16 = MathHelper.cos(value) * f9;
                    float f17 = -MathHelper.sin(value2) * f10;
                    float f18 = MathHelper.cos(value2) * f10;
                    int argb = ColorUtil.replAlpha(ColorUtil.interpolateColor(i, i2, f5), (int)(i3 * (1.0F - f5 * 0.75F)));
                    int argb2 = ColorUtil.replAlpha(ColorUtil.interpolateColor(i, i2, f6), (int)(i3 * (1.0F - f6 * 0.85F)));
                    vertexConsumer.vertex(matrix, f11 - f15, 0.02F + f5 * 0.16F, f12 - f16).color(argb & 16777215);
                    vertexConsumer.vertex(matrix, f11 + f15, 0.02F + f5 * 0.16F, f12 + f16).color(argb);
                    vertexConsumer.vertex(matrix, f13 + f17, 0.02F + f6 * 0.16F, f14 + f18).color(argb2);
                    vertexConsumer.vertex(matrix, f13 - f17, 0.02F + f6 * 0.16F, f14 - f18).color(argb2 & 16777215);
                }
            }
        }
    }

    private static void drawIridescent(VertexConsumer vertexConsumer, Matrix4f matrix, float f, float f2, int i) {
        if (i > 4) {
            float f3 = f2 * 0.0024F;
            int b = 48;

            for (int j = 0; j < 2; j++) {
                float f4 = f * (j == 0 ? 1.15F : 0.72F);
                float f5 = (j == 0 ? 0.16F : 0.09F) * Math.max(0.6F, f * 0.65F);
                float y = 0.02F + j * 0.08F;
                float f6 = j == 0 ? 1.0F : -1.4F;

                for (int k = 0; k < b; k++) {
                    float value = (float)k / b * (float) (Math.PI * 2);
                    float value2 = (float)(k + 1) / b * (float) (Math.PI * 2);
                    float f7 = ((float)k / b + f3 * f6) % 1.0F;
                    float f8 = ((float)(k + 1) / b + f3 * f6) % 1.0F;
                    if (f7 < 0.0F) {
                        f7++;
                    }

                    if (f8 < 0.0F) {
                        f8++;
                    }

                    int argb = ColorUtil.replAlpha(Color.HSBtoRGB(f7, 0.75F, 1.0F), i);
                    int argb2 = ColorUtil.replAlpha(Color.HSBtoRGB(f8, 0.75F, 1.0F), i);
                    float f9 = MathHelper.cos(value);
                    float f10 = MathHelper.sin(value);
                    float f11 = MathHelper.cos(value2);
                    float f12 = MathHelper.sin(value2);
                    vertexConsumer.vertex(matrix, f9 * (f4 - f5), y, f10 * (f4 - f5)).color(argb & 16777215);
                    vertexConsumer.vertex(matrix, f9 * f4, y + 0.01F, f10 * f4).color(argb);
                    vertexConsumer.vertex(matrix, f11 * f4, y + 0.01F, f12 * f4).color(argb2);
                    vertexConsumer.vertex(matrix, f11 * (f4 - f5), y, f12 * (f4 - f5)).color(argb2 & 16777215);
                    vertexConsumer.vertex(matrix, f9 * f4, y + 0.01F, f10 * f4).color(argb);
                    vertexConsumer.vertex(matrix, f9 * (f4 + f5), y, f10 * (f4 + f5)).color(argb & 16777215);
                    vertexConsumer.vertex(matrix, f11 * (f4 + f5), y, f12 * (f4 + f5)).color(argb2 & 16777215);
                    vertexConsumer.vertex(matrix, f11 * f4, y + 0.01F, f12 * f4).color(argb2);
                }
            }
        }
    }

    private static void drawBoxes(VertexConsumer vertexConsumer, Matrix4f matrix, float f, float value, int i, int i2, int i3) {
        if (i3 > 4) {
            float f2 = MathHelper.clamp(value, 0.0F, 1.3F);
            int b = 12;
            float f3 = f * (0.45F + 0.75F * Math.min(1.0F, f2));

            for (int j = 0; j < b; j++) {
                float value2 = j * (float) (Math.PI * 2) / b + f2 * 0.6F;
                float f4 = MathHelper.cos(value2) * f3;
                float f5 = MathHelper.sin(value2) * f3;
                float y = MathHelper.sin(Math.min(1.0F, f2) * (float) Math.PI) * (0.35F + 0.18F * (j % 3));
                float f6 = (0.065F + 0.03F * (j % 2)) * Math.max(0.6F, f * 0.7F) * Math.max(0.2F, 1.0F - f2 * 0.55F);
                int argb = ColorUtil.replAlpha(ColorUtil.interpolateColor(i, i2, (float)j / b), i3);
                float x = f4 - f6;
                float x2 = f4 + f6;
                float y2 = y + f6 * 2.0F;
                float z = f5 - f6;
                float z2 = f5 + f6;
                vertexConsumer.vertex(matrix, x, y, z2).color(argb);
                vertexConsumer.vertex(matrix, x2, y, z2).color(argb);
                vertexConsumer.vertex(matrix, x2, y2, z2).color(argb);
                vertexConsumer.vertex(matrix, x, y2, z2).color(argb);
                vertexConsumer.vertex(matrix, x2, y, z).color(argb);
                vertexConsumer.vertex(matrix, x, y, z).color(argb);
                vertexConsumer.vertex(matrix, x, y2, z).color(argb);
                vertexConsumer.vertex(matrix, x2, y2, z).color(argb);
                vertexConsumer.vertex(matrix, x, y, z).color(argb);
                vertexConsumer.vertex(matrix, x, y, z2).color(argb);
                vertexConsumer.vertex(matrix, x, y2, z2).color(argb);
                vertexConsumer.vertex(matrix, x, y2, z).color(argb);
                vertexConsumer.vertex(matrix, x2, y, z2).color(argb);
                vertexConsumer.vertex(matrix, x2, y, z).color(argb);
                vertexConsumer.vertex(matrix, x2, y2, z).color(argb);
                vertexConsumer.vertex(matrix, x2, y2, z2).color(argb);
                vertexConsumer.vertex(matrix, x, y2, z2).color(argb);
                vertexConsumer.vertex(matrix, x2, y2, z2).color(argb);
                vertexConsumer.vertex(matrix, x2, y2, z).color(argb);
                vertexConsumer.vertex(matrix, x, y2, z).color(argb);
                vertexConsumer.vertex(matrix, x, y, z).color(argb);
                vertexConsumer.vertex(matrix, x2, y, z).color(argb);
                vertexConsumer.vertex(matrix, x2, y, z2).color(argb);
                vertexConsumer.vertex(matrix, x, y, z2).color(argb);
            }
        }
    }

    private boolean usesTexturedQuad() {
        return this.style.is("Romb") || this.style.is("Portal") || this.style.is("Sci-Fi");
    }

    private void drawRombGlow(Immediate immediate, MatrixStack matrices, float f, float f2) {
        VertexConsumer buffer = immediate.getBuffer(ROMB_ESP.apply(this.overlayTexture()));
        int b = 20;
        float f3 = f * 0.15F;
        float f4 = f * 0.25F;
        this.normal.set(0.0F, 1.0F, 0.0F);
        matrices.peek().getNormalMatrix().transform(this.normal);
        this.normal.normalize();
        float x = this.normal.x;
        float y = this.normal.y;
        float z = this.normal.z;
        Matrix4f positionMatrix = matrices.peek().getPositionMatrix();
        int colorAt = this.colorAt(0);
        int colorAt2 = this.colorAt(90);
        int colorAt3 = this.colorAt(180);
        int colorAt4 = this.colorAt(270);

        for (int j = 0; j < b; j++) {
            float f5 = (float)j / b;
            float y2 = f3 * f5;
            float f6 = f2 * (1.0F - f5) * 0.15F;
            if (!(f6 <= 0.004F)) {
                float f7 = f + f4 * f5;
                float z2 = f7 / 2.0F;
                int alpha = (int)(f6 * 255.0F);
                buffer.vertex(positionMatrix, -z2, y2, -z2)
                    .color(colorAt >> 16 & 0xFF, colorAt >> 8 & 0xFF, colorAt & 0xFF, alpha)
                    .texture(0.0F, 0.0F)
                    .overlay(OverlayTexture.DEFAULT_UV)
                    .light(15728880)
                    .normal(x, y, z);
                buffer.vertex(positionMatrix, -z2, y2, z2)
                    .color(colorAt2 >> 16 & 0xFF, colorAt2 >> 8 & 0xFF, colorAt2 & 0xFF, alpha)
                    .texture(0.0F, 1.0F)
                    .overlay(OverlayTexture.DEFAULT_UV)
                    .light(15728880)
                    .normal(x, y, z);
                buffer.vertex(positionMatrix, z2, y2, z2)
                    .color(colorAt3 >> 16 & 0xFF, colorAt3 >> 8 & 0xFF, colorAt3 & 0xFF, alpha)
                    .texture(1.0F, 1.0F)
                    .overlay(OverlayTexture.DEFAULT_UV)
                    .light(15728880)
                    .normal(x, y, z);
                buffer.vertex(positionMatrix, z2, y2, -z2)
                    .color(colorAt4 >> 16 & 0xFF, colorAt4 >> 8 & 0xFF, colorAt4 & 0xFF, alpha)
                    .texture(1.0F, 0.0F)
                    .overlay(OverlayTexture.DEFAULT_UV)
                    .light(15728880)
                    .normal(x, y, z);
            }
        }
    }

    private void drawTexturedQuad(
        VertexConsumer vertexConsumer, Matrix4f matrix, Matrix3f matrix3f, float x, float y, float f, float f2, int[] ints, int i
    ) {
        if (i > 0) {
            this.normal.set(0.0F, 0.0F, 1.0F);
            matrix3f.transform(this.normal);
            this.normal.normalize();
            float x2 = this.normal.x;
            float y2 = this.normal.y;
            float z = this.normal.z;
            float x3 = x + f;
            float y3 = y + f2;
            vertexConsumer.vertex(matrix, x, y, 0.0F)
                .color(ColorUtil.replAlpha(ints[0], i))
                .texture(0.0F, 1.0F)
                .overlay(OverlayTexture.DEFAULT_UV)
                .light(15728880)
                .normal(x2, y2, z);
            vertexConsumer.vertex(matrix, x3, y, 0.0F)
                .color(ColorUtil.replAlpha(ints[1], i))
                .texture(1.0F, 1.0F)
                .overlay(OverlayTexture.DEFAULT_UV)
                .light(15728880)
                .normal(x2, y2, z);
            vertexConsumer.vertex(matrix, x3, y3, 0.0F)
                .color(ColorUtil.replAlpha(ints[2], i))
                .texture(1.0F, 0.0F)
                .overlay(OverlayTexture.DEFAULT_UV)
                .light(15728880)
                .normal(x2, y2, z);
            vertexConsumer.vertex(matrix, x, y3, 0.0F)
                .color(ColorUtil.replAlpha(ints[3], i))
                .texture(0.0F, 0.0F)
                .overlay(OverlayTexture.DEFAULT_UV)
                .light(15728880)
                .normal(x2, y2, z);
        }
    }

    static {
        for (int i = 0; i <= 48; i++) {
            double d = i / 48.0 * Math.PI * 2.0;
            COS_TABLE[i] = MathHelper.cos((float)d);
            SIN_TABLE[i] = MathHelper.sin((float)d);
        }
    }

    @Environment(EnvType.CLIENT)
    private class Circle {
        private final Vec3d position;
        private final long spawnTime;
        private final Animation fadeAnimation;
        private final Animation scaleAnimation;
        private boolean fadingOut;

        public Circle(JumpCircle jumpCircle, Vec3d vec3d) {
            this.fadeAnimation = new Animation();
            this.scaleAnimation = new Animation();
            this.position = vec3d;
            this.spawnTime = System.currentTimeMillis();
            Easing easing = switch (jumpCircle.animation.getValue()) {
                case "Elastic" -> Easings.ELASTIC_OUT;
                case "Pop" -> Easings.EXPO_OUT;
                case "Bounce" -> Easings.BACK_OUT;
                default -> Easings.SINE_OUT;
            };
            this.fadeAnimation.animate(1.0, 0.5, easing);
            this.scaleAnimation.animate(1.0, 0.5, easing);
        }
    }
}
