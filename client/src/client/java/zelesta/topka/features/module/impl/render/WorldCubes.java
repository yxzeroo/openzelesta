package zelesta.topka.features.module.impl.render;

import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.vertex.VertexFormat.DrawMode;
import java.util.function.Function;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.RenderSetup;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.VertexConsumerProvider.Immediate;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.client.util.BufferAllocator;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Identifier;
import net.minecraft.util.Util;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import zelesta.topka.features.module.api.Category;
import zelesta.topka.features.module.api.Module;
import zelesta.topka.features.module.api.ModuleInfo;
import zelesta.topka.features.module.api.settings.impl.BooleanSetting;
import zelesta.topka.features.module.api.settings.impl.ColorSetting;
import zelesta.topka.features.module.api.settings.impl.ModeSetting;
import zelesta.topka.features.module.api.settings.impl.SliderSetting;
import zelesta.topka.other.manager.event_impl.EventRender3D;
import zelesta.topka.other.manager.events.orbit.EventHandler;
import zelesta.topka.other.utils.colors.ColorUtil;
import zelesta.topka.other.utils.render.GlowSceneRenderer;

@ModuleInfo(
    name = "World Cubes",
    desc = "Glowing world grid",
    category = Category.RENDER
)
@Environment(EnvType.CLIENT)
public class WorldCubes extends Module {
    private static final Identifier GLOW_TEXTURE = Identifier.of("client", "textures/particles/glow.png");
    private static final Identifier CIRCLE_TEXTURE = Identifier.of("client", "textures/particles/circle.png");
    public ModeSetting typeColor = new ModeSetting(this, "Color Mode", "Theme", "Rainbow", "Custom");
    public SliderSetting rainbowSpeed = new SliderSetting(this, "Rainbow speed", 1.0F, 0.1F, 4.0F, 0.1F)
        .setVisible(() -> this.typeColor.is("Rainbow"));
    public ColorSetting tintColor = new ColorSetting(this, "Color", -16711681).setVisible(() -> this.typeColor.is("Custom"));
    public SliderSetting range = new SliderSetting(this, "Radius (cells)", 4.0F, 1.0F, 30.0F, 1.0F);
    public SliderSetting vRange = new SliderSetting(this, "Height (cells)", 2.0F, 1.0F, 20.0F, 1.0F);
    public SliderSetting lineAlphaS = new SliderSetting(this, "Line opacity", 0.22F, 0.04F, 1.0F, 0.02F);
    public BooleanSetting showGlow = new BooleanSetting(this, "Corner glow", true);
    public SliderSetting glowSize = new SliderSetting(this, "Glow size", 0.08F, 0.02F, 1.0F, 0.02F)
        .setVisible(() -> this.showGlow.getValue());
    public SliderSetting glowBright = new SliderSetting(this, "Glow brightness", 1.8F, 0.5F, 4.0F, 0.1F)
        .setVisible(() -> this.showGlow.getValue());
    public BooleanSetting shaderGlow = new BooleanSetting(this, "Shader glow", false);
    public SliderSetting shaderGlowRadius = new SliderSetting(this, "Shader glow radius", 0.5F, 0.05F, 1.0F, 0.05F)
        .setVisible(() -> this.shaderGlow.getValue());
    public SliderSetting shaderGlowStrength = new SliderSetting(this, "Shader glow strength", 1.6F, 0.0F, 4.0F, 0.05F)
        .setVisible(() -> this.shaderGlow.getValue());
    private static final int GRID_SPACING = 12;
    private final BufferAllocator bufferAllocator = new BufferAllocator(262144);
    private final Vector3f rotatedCorner = new Vector3f();
    private final Vector3f cornerOffset1 = new Vector3f();
    private final Vector3f cornerOffset2 = new Vector3f();
    private final Vector3f cornerOffset3 = new Vector3f();
    public static final RenderPipeline ROMB_ESP_PIPELINE = RenderPipelines.register(
        RenderPipeline.builder(RenderPipelines.TRANSFORMS_AND_PROJECTION_SNIPPET)
            .withLocation("pipeline/wtex")
            .withVertexShader("core/position_tex_color")
            .withFragmentShader("core/position_tex_color")
            .withSampler("Sampler0")
            .withBlend(BlendFunction.LIGHTNING)
            .withDepthTestFunction(DepthTestFunction.LEQUAL_DEPTH_TEST)
            .withCull(false)
            .withVertexFormat(VertexFormats.POSITION_TEXTURE_COLOR, DrawMode.QUADS)
            .build()
    );
    public static final Function<Identifier, RenderLayer> ROMB_ESP = Util.memoize(id -> {
        RenderSetup renderSetup = RenderSetup.builder(ROMB_ESP_PIPELINE).texture("Sampler0", id).translucent().expectedBufferSize(1536).build();
        return RenderLayer.of("wtex", renderSetup);
    });
    private static final RenderPipeline LINE_PIPELINE = RenderPipelines.register(
        RenderPipeline.builder(RenderPipelines.POSITION_COLOR_SNIPPET)
            .withLocation(Identifier.of("client", "world_cubes_grid"))
            .withVertexFormat(VertexFormats.POSITION_COLOR, DrawMode.DEBUG_LINES)
            .withCull(false)
            .withDepthTestFunction(DepthTestFunction.LEQUAL_DEPTH_TEST)
            .withDepthWrite(false)
            .withBlend(BlendFunction.LIGHTNING)
            .build()
    );
    private static final RenderLayer LINE_LAYER = RenderLayer.of(
        "world_cubes_lines", RenderSetup.builder(LINE_PIPELINE).expectedBufferSize(16384).build()
    );

    public int getColor() {
        return switch (this.typeColor.getValue()) {
            case "Rainbow" -> ColorUtil.getGlobalRainbow(this.rainbowSpeed.getValue());
            case "Custom" -> this.tintColor.getValue();
            default -> ColorUtil.getClientColor1(1);
        };
    }

    @Override
    protected void onDisable() {
        super.onDisable();
        GlowSceneRenderer.getInstance().invalidate();
    }

    @EventHandler
    public void onRender3D(EventRender3D event) {
        if (mc.player != null && mc.world != null) {
            boolean shaderGlow = this.shaderGlow.getValue();
            GlowSceneRenderer glowSceneRenderer = shaderGlow ? GlowSceneRenderer.getInstance() : null;
            if (glowSceneRenderer != null) {
                glowSceneRenderer.captureBefore();
            }

            Vec3d cameraPos = mc.gameRenderer.getCamera().getCameraPos();
            int snapToGrid2 = snapToGrid(cameraPos.x);
            int snapToGrid3 = snapToGrid(cameraPos.y);
            int snapToGrid4 = snapToGrid(cameraPos.z);
            int color = this.getColor();
            int red = color >> 16 & 0xFF;
            int green = color >> 8 & 0xFF;
            int blue = color & 0xFF;
            float f = this.lineAlphaS.getValue() * 255.0F;
            int intValue = this.range.getValue().intValue();
            int vRange = this.vRange.getValue().intValue();
            MatrixStack matrixStack = event.getMatrixStack();
            Matrix4f positionMatrix = matrixStack.peek().getPositionMatrix();
            Immediate immediate = VertexConsumerProvider.immediate(this.bufferAllocator);
            VertexConsumer buffer = immediate.getBuffer(LINE_LAYER);
            this.addGridLines(buffer, positionMatrix, cameraPos, snapToGrid2, snapToGrid3, snapToGrid4, red, green, blue, f, intValue, vRange);
            if (this.showGlow.getValue()) {
                float glowSize = this.glowSize.getValue();
                float glowBright = this.glowBright.getValue();
                float f4 = Math.min(255.0F, 15.0F * glowBright);
                this.addGridGlows(
                    immediate, ROMB_ESP.apply(GLOW_TEXTURE), positionMatrix, cameraPos, snapToGrid2, snapToGrid3, snapToGrid4, red, green, blue, f4, glowSize * 2.0F, intValue, vRange
                );
                float f5 = Math.min(255.0F, 255.0F * glowBright);
                this.addGridGlows(
                    immediate, ROMB_ESP.apply(CIRCLE_TEXTURE), positionMatrix, cameraPos, snapToGrid2, snapToGrid3, snapToGrid4, red, green, blue, f5, glowSize, intValue, vRange
                );
            }

            immediate.draw();
            if (glowSceneRenderer != null) {
                glowSceneRenderer.finishSolid(color, this.shaderGlowRadius.getValue(), this.shaderGlowStrength.getValue(), 1.2F, 1.0F);
            }
        }
    }

    private static float smoothstep(float f) {
        return f * f * (3.0F - 2.0F * f);
    }

    private static float edgeFade(float f, float f2, float f3, float f4, float f5, float f6, float f7) {
        float f8 = MathHelper.sqrt(f * f + f3 * f3);
        float f9 = 1.0F - smoothstep(MathHelper.clamp((f8 - f4) / f5, 0.0F, 1.0F));
        if (f9 <= 0.0F) {
            return 0.0F;
        } else {
            float f10 = Math.abs(f2);
            float f11 = 1.0F - smoothstep(MathHelper.clamp((f10 - f6) / f7, 0.0F, 1.0F));
            return f9 * f11;
        }
    }

    private void addGridLines(
        VertexConsumer vertexConsumer,
        Matrix4f matrix,
        Vec3d vec,
        int i,
        int i2,
        int i3,
        int red,
        int green,
        int blue,
        float f,
        int i4,
        int i5
    ) {
        if (!(f <= 0.5F)) {
            int i6 = i4 + 1;
            int i7 = i5 + 1;
            int i8 = i - i6 * 12;
            int i9 = i + i6 * 12;
            int i10 = i3 - i6 * 12;
            int i11 = i3 + i6 * 12;
            int i12 = i2 - i7 * 12;
            int i13 = i2 + i7 * 12;
            float f2 = i4 * 12;
            float f3 = f2 * 0.45F;
            float f4 = Math.max(6.0F, f2 - f3);
            float f5 = i5 * 12;
            float f6 = f5 * 0.45F;
            float f7 = Math.max(6.0F, f5 - f6);

            for (int j = i8; j <= i9; j += 12) {
                float x = (float)(j - vec.x);

                for (int k = i10; k <= i11; k += 12) {
                    float z = (float)(k - vec.z);
                    float f8 = edgeFade(x, (float)(i12 - vec.y), z, f3, f4, f6, f7);
                    int alpha = (int)(f * f8);

                    for (int l = i12; l < i13; l += 12) {
                        float y = (float)(l - vec.y);
                        float y2 = y + 12.0F;
                        float f9 = edgeFade(x, y2, z, f3, f4, f6, f7);
                        int alpha2 = (int)(f * f9);
                        if (alpha > 0 || alpha2 > 0) {
                            vertexConsumer.vertex(matrix, x, y, z).color(red, green, blue, alpha);
                            vertexConsumer.vertex(matrix, x, y2, z).color(red, green, blue, alpha2);
                        }

                        alpha = alpha2;
                    }
                }
            }

            for (int m = i12; m <= i13; m += 12) {
                float y3 = (float)(m - vec.y);

                for (int n = i10; n <= i11; n += 12) {
                    float z2 = (float)(n - vec.z);
                    float f10 = edgeFade((float)(i8 - vec.x), y3, z2, f3, f4, f6, f7);
                    int alpha3 = (int)(f * f10);

                    for (int k2 = i8; k2 < i9; k2 += 12) {
                        float x2 = (float)(k2 - vec.x);
                        float x3 = x2 + 12.0F;
                        float f11 = edgeFade(x3, y3, z2, f3, f4, f6, f7);
                        int alpha4 = (int)(f * f11);
                        if (alpha3 > 0 || alpha4 > 0) {
                            vertexConsumer.vertex(matrix, x2, y3, z2).color(red, green, blue, alpha3);
                            vertexConsumer.vertex(matrix, x3, y3, z2).color(red, green, blue, alpha4);
                        }

                        alpha3 = alpha4;
                    }
                }
            }

            for (int i14 = i12; i14 <= i13; i14 += 12) {
                float y4 = (float)(i14 - vec.y);

                for (int j2 = i8; j2 <= i9; j2 += 12) {
                    float x4 = (float)(j2 - vec.x);
                    float f12 = edgeFade(x4, y4, (float)(i10 - vec.z), f3, f4, f6, f7);
                    int alpha5 = (int)(f * f12);

                    for (int k3 = i10; k3 < i11; k3 += 12) {
                        float z3 = (float)(k3 - vec.z);
                        float z4 = z3 + 12.0F;
                        float f13 = edgeFade(x4, y4, z4, f3, f4, f6, f7);
                        int alpha6 = (int)(f * f13);
                        if (alpha5 > 0 || alpha6 > 0) {
                            vertexConsumer.vertex(matrix, x4, y4, z3).color(red, green, blue, alpha5);
                            vertexConsumer.vertex(matrix, x4, y4, z4).color(red, green, blue, alpha6);
                        }

                        alpha5 = alpha6;
                    }
                }
            }
        }
    }

    private void addGridGlows(
        Immediate immediate,
        RenderLayer renderLayer,
        Matrix4f matrix,
        Vec3d vec,
        int i,
        int i2,
        int i3,
        int red,
        int green,
        int blue,
        float f,
        float f2,
        int i4,
        int i5
    ) {
        if (!(f <= 0.5F)) {
            int i6 = i4 + 1;
            int i7 = i5 + 1;
            int i8 = i - i6 * 12;
            int i9 = i + i6 * 12;
            int i10 = i3 - i6 * 12;
            int i11 = i3 + i6 * 12;
            int i12 = i2 - i7 * 12;
            int i13 = i2 + i7 * 12;
            float f3 = i4 * 12;
            float f4 = f3 * 0.45F;
            float f5 = Math.max(6.0F, f3 - f4);
            float f6 = i5 * 12;
            float f7 = f6 * 0.45F;
            float f8 = Math.max(6.0F, f6 - f7);
            Camera camera = mc.gameRenderer.getCamera();
            Quaternionf rotation = camera.getRotation();
            this.rotatedCorner.set(-f2, -f2, 0.0F).rotate(rotation);
            this.cornerOffset1.set(f2, -f2, 0.0F).rotate(rotation);
            this.cornerOffset2.set(f2, f2, 0.0F).rotate(rotation);
            this.cornerOffset3.set(-f2, f2, 0.0F).rotate(rotation);
            float radians = (float)Math.toRadians(camera.getYaw());
            float radians2 = (float)Math.toRadians(camera.getPitch());
            float f9 = (float)Math.cos(radians2);
            float f10 = (float)(-Math.sin(radians) * f9);
            float f11 = (float)(-Math.sin(radians2));
            float f12 = (float)(Math.cos(radians) * f9);
            VertexConsumer buffer = immediate.getBuffer(renderLayer);

            for (int j = i8; j <= i9; j += 12) {
                float f13 = (float)(j - vec.x);

                for (int k = i12; k <= i13; k += 12) {
                    float f14 = (float)(k - vec.y);

                    for (int l = i10; l <= i11; l += 12) {
                        float f15 = (float)(l - vec.z);
                        if (!(f13 * f10 + f14 * f11 + f15 * f12 < -f2 * 2.0F)) {
                            float f16 = edgeFade(f13, f14, f15, f4, f5, f7, f8);
                            int alpha = (int)(f * f16);
                            if (alpha > 0) {
                                buffer.vertex(matrix, f13 + this.rotatedCorner.x, f14 + this.rotatedCorner.y, f15 + this.rotatedCorner.z)
                                    .color(red, green, blue, alpha)
                                    .texture(0.0F, 1.0F)
                                    .overlay(OverlayTexture.DEFAULT_UV)
                                    .light(15728880)
                                    .normal(0.0F, 0.0F, 1.0F);
                                buffer.vertex(matrix, f13 + this.cornerOffset1.x, f14 + this.cornerOffset1.y, f15 + this.cornerOffset1.z)
                                    .color(red, green, blue, alpha)
                                    .texture(1.0F, 1.0F)
                                    .overlay(OverlayTexture.DEFAULT_UV)
                                    .light(15728880)
                                    .normal(0.0F, 0.0F, 1.0F);
                                buffer.vertex(matrix, f13 + this.cornerOffset2.x, f14 + this.cornerOffset2.y, f15 + this.cornerOffset2.z)
                                    .color(red, green, blue, alpha)
                                    .texture(1.0F, 0.0F)
                                    .overlay(OverlayTexture.DEFAULT_UV)
                                    .light(15728880)
                                    .normal(0.0F, 0.0F, 1.0F);
                                buffer.vertex(matrix, f13 + this.cornerOffset3.x, f14 + this.cornerOffset3.y, f15 + this.cornerOffset3.z)
                                    .color(red, green, blue, alpha)
                                    .texture(0.0F, 0.0F)
                                    .overlay(OverlayTexture.DEFAULT_UV)
                                    .light(15728880)
                                    .normal(0.0F, 0.0F, 1.0F);
                            }
                        }
                    }
                }
            }
        }
    }

    private static int snapToGrid(double d) {
        return (int)Math.round(d / 12.0) * 12;
    }
}
