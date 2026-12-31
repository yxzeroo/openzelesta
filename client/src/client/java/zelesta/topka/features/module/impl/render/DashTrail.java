package zelesta.topka.features.module.impl.render;

import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.platform.DestFactor;
import com.mojang.blaze3d.platform.SourceFactor;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.AddressMode;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.vertex.VertexFormat.DrawMode;
import java.awt.Color;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.function.Function;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.RenderSetup;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.VertexConsumerProvider.Immediate;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.client.util.BufferAllocator;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.Identifier;
import net.minecraft.util.Util;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import zelesta.engine.Client;
import zelesta.topka.features.module.api.Category;
import zelesta.topka.features.module.api.Module;
import zelesta.topka.features.module.api.ModuleInfo;
import zelesta.topka.features.module.api.settings.impl.BooleanSetting;
import zelesta.topka.features.module.api.settings.impl.ColorSetting;
import zelesta.topka.features.module.api.settings.impl.ModeSetting;
import zelesta.topka.features.module.api.settings.impl.SliderSetting;
import zelesta.topka.other.manager.event_impl.EventRender3D;
import zelesta.topka.other.manager.event_impl.EventTick;
import zelesta.topka.other.manager.event_impl.WorldLoadEvent;
import zelesta.topka.other.manager.events.orbit.EventHandler;
import zelesta.topka.other.theme.ThemeProvider;
import zelesta.topka.other.utils.colors.ColorUtil;
import zelesta.topka.other.utils.other.Instance;

@ModuleInfo(
    name = "Dash Trail",
    desc = "Dash trail particles",
    category = Category.RENDER
)
@Environment(EnvType.CLIENT)
public class DashTrail extends Module {
    private static DashTrail dashTrail;
    private static final String TEXTURES_DASHTRAIL_ = "textures/dashtrail/";
    private static final Identifier GLOW_TEXTURE_ID = Identifier.of("zelesta", "dash_trail/soft_bloom");
    private static final Identifier ATLAS_TEXTURE_ID = Identifier.of("zelesta", "dash_trail/atlas");
    private static final int ATLAS_SIZE = 1024;
    private static final int ATLAS_PADDING = 2;
    private static final Logger LOGGER = LoggerFactory.getLogger("DashTrail");
    private static final int GLOW_TEXTURE_SIZE = 128;
    private static final float GLOW_FALLOFF = 1.5F;
    private static final float OUTLINE_ALPHA = 0.9F;
    private static final Identifier BLOOM_TEXTURE = texture("dashbloom.png");
    private static final float SPRITE_SCALE = 0.0033F;
    private static final double SPAWN_JITTER = 0.08;
    private static final int MAX_CUBICS = 600;
    private static final double MIN_ROLL_SPEED = 0.004;
    private static final int MAX_SPARKS = 5;
    private static final float MAX_RENDER_DISTANCE = 96.0F;
    private static final float BLOOM_ALPHA = 0.42F;
    private static final float SHADE_CYCLE_LENGTH = 36.0F;
    private static final Sprite[] SPRITES = new Sprite[]{
        singleSprite(1, 48, 48),
        singleSprite(2, 48, 48),
        singleSprite(3, 48, 48),
        singleSprite(4, 96, 48),
        singleSprite(5, 96, 48),
        singleSprite(6, 96, 48),
        singleSprite(7, 96, 48),
        singleSprite(8, 96, 48),
        singleSprite(9, 96, 48),
        singleSprite(10, 96, 48),
        singleSprite(11, 96, 48),
        singleSprite(12, 96, 48),
        singleSprite(13, 96, 96),
        singleSprite(14, 96, 96),
        singleSprite(15, 96, 96),
        singleSprite(16, 96, 96),
        singleSprite(17, 44, 48),
        singleSprite(18, 44, 48),
        singleSprite(19, 44, 48),
        singleSprite(20, 44, 48),
        singleSprite(21, 44, 48)
    };
    private static final Sprite[][] C_NHS2 = new Sprite[][]{
        spriteSequence(1, 11, 144, 48), spriteSequence(2, 23, 48, 48), spriteSequence(3, 32, 96, 48), spriteSequence(4, 16, 48, 48), spriteSequence(5, 32, 48, 48)
    };
    public final BooleanSetting self = new BooleanSetting(this, "Self", true);
    public final BooleanSetting players = new BooleanSetting(this, "Players", false);
    public final BooleanSetting friends = new BooleanSetting(this, "Friends", true);
    public final BooleanSetting firstPerson = new BooleanSetting(this, "First Person", false).setVisible(() -> this.self.getValue());
    public final SliderSetting maxDistance = new SliderSetting(this, "Max Distance", 25.0F, 10.0F, 80.0F, 1.0F)
        .setVisible(() -> this.players.getValue() || this.friends.getValue());
    public final ModeSetting colorMode = new ModeSetting(this, "Color Mode", "Theme", "Rainbow", "Custom", "Random Palette");
    public final SliderSetting rainbowSpeed = new SliderSetting(this, "Rainbow Speed", 1.0F, 0.2F, 4.0F, 0.1F)
        .setVisible(() -> this.colorMode.is("Rainbow"));
    public final ColorSetting customColor = new ColorSetting(this, "Custom Color", -5625601).setVisible(() -> this.colorMode.is("Custom"));
    public final SliderSetting scale = new SliderSetting(this, "Scale", 1.0F, 0.5F, 2.0F, 0.05F);
    public final SliderSetting dashLength = new SliderSetting(this, "Dash Length", 0.85F, 0.2F, 8.0F, 0.05F);
    public final SliderSetting height = new SliderSetting(this, "Height", 0.35F, 0.0F, 1.8F, 0.05F);
    public final BooleanSetting motionSmoothing = new BooleanSetting(this, "Motion Smoothing", true);
    public final BooleanSetting outline = new BooleanSetting(this, "Outline", true);
    public final SliderSetting outlineSize = new SliderSetting(this, "Outline Size", 0.02F, 0.005F, 0.06F, 0.005F)
        .setVisible(() -> this.outline.getValue());
    public final BooleanSetting lighting = new BooleanSetting(this, "Lighting Bloom", true);
    public final SliderSetting bloomStrength = new SliderSetting(this, "Bloom Strength", 1.0F, 0.1F, 4.0F, 0.05F)
        .setVisible(() -> this.lighting.getValue());
    public final SliderSetting bloomSize = new SliderSetting(this, "Bloom Size", 0.4F, 0.0F, 1.0F, 0.05F)
        .setVisible(() -> this.lighting.getValue());
    public final BooleanSetting dashDots = new BooleanSetting(this, "Dash Dots", true);
    public final BooleanSetting dashSegments = new BooleanSetting(this, "Dash Segments", false);
    private final Random random = new Random(1234567891L);
    private final List<Cubic> cubics = new ArrayList<>();
    private final Map<Integer, Vec3d> lastPositions = new HashMap<>();
    private final Set<Integer> seenPlayers = new HashSet<>();
    private final BufferAllocator bufferAllocator = new BufferAllocator(262144);
    private final QuadBatch quadBatch = new QuadBatch();
    private final QuadBatch dotBatch = new QuadBatch();
    private final LineBatch lineBatch = new LineBatch();
    private final QuadBatch cubicBatch = new QuadBatch();
    private final QuadBatch outlineBatch = new QuadBatch();
    private final Map<Identifier, float[]> atlasRegions = new HashMap<>();
    private boolean atlasReady;
    private boolean glowTextureReady;
    private int spawnCounter;
    private static final BlendFunction GLOW_BLEND = new BlendFunction(
        SourceFactor.SRC_ALPHA, DestFactor.ONE, SourceFactor.ONE, DestFactor.ZERO
    );
    private static final BlendFunction OUTLINE_BLEND = new BlendFunction(
        SourceFactor.ZERO, DestFactor.ONE_MINUS_SRC_COLOR, SourceFactor.ZERO, DestFactor.ONE
    );
    private static final RenderPipeline GLOW_PIPELINE = RenderPipelines.register(
        RenderPipeline.builder(RenderPipelines.POSITION_TEX_COLOR_SNIPPET)
            .withLocation(Identifier.of("zelesta", "pipeline/dash_trail_glow"))
            .withVertexFormat(VertexFormats.POSITION_TEXTURE_COLOR, DrawMode.QUADS)
            .withCull(false)
            .withDepthTestFunction(DepthTestFunction.LEQUAL_DEPTH_TEST)
            .withDepthWrite(false)
            .withBlend(GLOW_BLEND)
            .build()
    );
    private static final RenderPipeline OUTLINE_PIPELINE = RenderPipelines.register(
        RenderPipeline.builder(RenderPipelines.POSITION_TEX_COLOR_SNIPPET)
            .withLocation(Identifier.of("zelesta", "pipeline/dash_trail_outline"))
            .withVertexFormat(VertexFormats.POSITION_TEXTURE_COLOR, DrawMode.QUADS)
            .withCull(false)
            .withDepthTestFunction(DepthTestFunction.LEQUAL_DEPTH_TEST)
            .withDepthWrite(false)
            .withBlend(OUTLINE_BLEND)
            .build()
    );
    private static final RenderPipeline LINES_PIPELINE = RenderPipelines.register(
        RenderPipeline.builder(RenderPipelines.POSITION_COLOR_SNIPPET)
            .withLocation(Identifier.of("zelesta", "pipeline/dash_trail_lines"))
            .withVertexFormat(VertexFormats.POSITION_COLOR, DrawMode.DEBUG_LINES)
            .withCull(false)
            .withDepthTestFunction(DepthTestFunction.LEQUAL_DEPTH_TEST)
            .withDepthWrite(false)
            .withBlend(BlendFunction.TRANSLUCENT)
            .build()
    );
    private static final Function<Identifier, RenderLayer> GLOW_LAYER = Util.memoize(
        id -> RenderLayer.of(
            "zelesta:dashtrail_glow", RenderSetup.builder(GLOW_PIPELINE).texture("Sampler0", id).expectedBufferSize(16384).build()
        )
    );
    private static final Function<Identifier, RenderLayer> OUTLINE_LAYER = Util.memoize(
        id -> RenderLayer.of(
            "zelesta:dashtrail_outline", RenderSetup.builder(OUTLINE_PIPELINE).texture("Sampler0", id).expectedBufferSize(16384).build()
        )
    );
    private static final RenderLayer LINES_LAYER = RenderLayer.of(
        "zelesta:dashtrail_lines", RenderSetup.builder(LINES_PIPELINE).expectedBufferSize(8192).build()
    );

    public static DashTrail get() {
        if (dashTrail == null) {
            dashTrail = Instance.get(DashTrail.class);
        }

        return dashTrail;
    }

    public DashTrail() {
        dashTrail = this;
    }

    @Override
    public void onDisable() {
        super.onDisable();
        this.clear();
    }

    @EventHandler
    public void onWorldLoad(WorldLoadEvent event) {
        this.clear();
    }

    private void clear() {
        this.cubics.clear();
        this.lastPositions.clear();
        this.seenPlayers.clear();
    }

    @EventHandler
    public void onTick(EventTick event) {
        if (mc.world != null && mc.player != null) {
            if (!this.self.getValue() && !this.players.getValue() && !this.friends.getValue()) {
                this.lastPositions.clear();
            } else {
                this.seenPlayers.clear();

                for (PlayerEntity player : mc.world.getPlayers()) {
                    if (this.shouldTrail(player)) {
                        this.seenPlayers.add(player.getId());
                        this.spawnFromPlayer(player);
                    }
                }

                this.lastPositions.keySet().removeIf(i -> !this.seenPlayers.contains(i));
            }

            this.tickCubics();
        } else {
            this.cubics.clear();
            this.lastPositions.clear();
        }
    }

    @EventHandler
    public void onRender3D(EventRender3D event) {
        long currentTimeMillis = System.currentTimeMillis();
        if (!this.cubics.isEmpty() && mc.gameRenderer != null && mc.player != null) {
            Camera camera = mc.gameRenderer.getCamera();
            if (camera != null) {
                Vec3d cameraPos = camera.getCameraPos();
                float tickDelta = event.getTickDelta();
                Matrix4f positionMatrix = event.getMatrixStack().peek().getPositionMatrix();
                Quaternionf rotation = camera.getRotation();
                Vector3f vector3f = new Vector3f(1.0F, 0.0F, 0.0F).rotate(rotation);
                Vector3f vector3f2 = new Vector3f(0.0F, 1.0F, 0.0F).rotate(rotation);
                Vector3f vector3f3 = new Vector3f(0.0F, 0.0F, -1.0F).rotate(rotation);
                this.quadBatch.clear();
                this.dotBatch.clear();
                this.lineBatch.clear();
                this.cubicBatch.clear();
                this.outlineBatch.clear();
                this.ensureGlowTexture();
                this.ensureAtlas();
                float scale = this.scale.getValue();
                boolean outline = this.outline.getValue();
                float outlineSize = this.outlineSize.getValue();
                boolean lighting = this.lighting.getValue();
                boolean flag5 = this.dashDots.getValue() || this.dashSegments.getValue();

                for (Cubic cubic : this.cubics) {
                    float lifeProgress = cubic.lifeProgress(currentTimeMillis);
                    float f4 = fadeCurve(lifeProgress);
                    if (!(f4 <= 0.015F)) {
                        Vec3d lerpedPos = cubic.lerpedPos(tickDelta);
                        float f5 = (float)(lerpedPos.x - cameraPos.x);
                        float f6 = (float)(lerpedPos.y - cameraPos.y);
                        float f7 = (float)(lerpedPos.z - cameraPos.z);
                        if (!(f5 * vector3f3.x + f6 * vector3f3.y + f7 * vector3f3.z < -0.6F)
                            && !(f5 * f5 + f6 * f6 + f7 * f7 > 9216.0F)) {
                            Sprite data = cubic.spriteAnimation.frameAt(currentTimeMillis);
                            float[] atlasRegion = this.atlasRegions.get(data.id());
                            if (atlasRegion != null) {
                                float f8 = 0.65F + 0.35F * f4;
                                float f9 = data.width() * 0.0033F * cubic.sizeScale * scale * f8;
                                float f10 = data.height() * 0.0033F * cubic.sizeScale * scale * f8;
                                if (outline) {
                                    int i = (int)(255.0F * f4 * 0.9F);
                                    this.outlineBatch
                                        .addWithUv(
                                            f5,
                                            f6,
                                            f7,
                                            f9 + outlineSize * 2.0F,
                                            f10 + outlineSize * 2.0F,
                                            cubic.roll,
                                            0xFF000000 | i << 16 | i << 8 | i,
                                            atlasRegion
                                        );
                                }

                                this.cubicBatch
                                    .addWithUv(
                                        f5,
                                        f6,
                                        f7,
                                        f9,
                                        f10,
                                        cubic.roll,
                                        ColorUtil.multAlpha(ColorUtil.interpolateColor(cubic.color, -1, 0.2F), f4 * 0.95F),
                                        atlasRegion
                                    );
                                if (lighting) {
                                    float f11 = (float)Math.sqrt(f9 * f9 + f10 * f10);
                                    float f12 = f4 * BLOOM_ALPHA * this.bloomStrength.getValue();
                                    float f13 = 1.2F + this.bloomSize.getValue() * 2.4F;
                                    this.quadBatch
                                        .add(
                                            f5,
                                            f6,
                                            f7,
                                            f11 * f13,
                                            f11 * f13,
                                            0.0F,
                                            ColorUtil.multAlpha(cubic.color, Math.min(1.0F, f12))
                                        );
                                    this.quadBatch
                                        .add(
                                            f5,
                                            f6,
                                            f7,
                                            f11 * f13 * 2.2F,
                                            f11 * f13 * 2.2F,
                                            0.0F,
                                            ColorUtil.multAlpha(cubic.color, Math.min(1.0F, f12 * 0.45F))
                                        );
                                }

                                if (flag5) {
                                    this.addSparks(cubic, f5, f6, f7, tickDelta, f4, currentTimeMillis);
                                }
                            }
                        }
                    }
                }

                Immediate immediate = VertexConsumerProvider.immediate(this.bufferAllocator);
                if (this.quadBatch.size > 0) {
                    drawQuads(immediate.getBuffer(GLOW_LAYER.apply(GLOW_TEXTURE_ID)), this.quadBatch, positionMatrix, vector3f, vector3f2);
                }

                if (this.outlineBatch.size > 0) {
                    drawQuads(immediate.getBuffer(OUTLINE_LAYER.apply(ATLAS_TEXTURE_ID)), this.outlineBatch, positionMatrix, vector3f, vector3f2);
                }

                if (this.cubicBatch.size > 0) {
                    drawQuads(immediate.getBuffer(GLOW_LAYER.apply(ATLAS_TEXTURE_ID)), this.cubicBatch, positionMatrix, vector3f, vector3f2);
                }

                if (this.dotBatch.size > 0) {
                    drawQuads(immediate.getBuffer(GLOW_LAYER.apply(BLOOM_TEXTURE)), this.dotBatch, positionMatrix, vector3f, vector3f2);
                }

                if (this.lineBatch.size > 0) {
                    VertexConsumer buffer = immediate.getBuffer(LINES_LAYER);

                    for (int j = 0; j < this.lineBatch.size; j++) {
                        int i2 = j * 6;
                        buffer.vertex(
                                positionMatrix,
                                this.lineBatch.vertices[i2],
                                this.lineBatch.vertices[i2 + 1],
                                this.lineBatch.vertices[i2 + 2]
                            )
                            .color(this.lineBatch.colors[j]);
                        buffer.vertex(
                                positionMatrix,
                                this.lineBatch.vertices[i2 + 3],
                                this.lineBatch.vertices[i2 + 4],
                                this.lineBatch.vertices[i2 + 5]
                            )
                            .color(this.lineBatch.colors[j] & 16777215);
                    }
                }

                immediate.draw();
            }
        }
    }

    private void ensureGlowTexture() {
        if (!this.glowTextureReady) {
            NativeImage image = new NativeImage(128, 128, false);

            for (int i = 0; i < 128; i++) {
                for (int j = 0; j < 128; j++) {
                    float f = (j + 0.5F) / 128.0F * 2.0F - 1.0F;
                    float f2 = (i + 0.5F) / 128.0F * 2.0F - 1.0F;
                    float f3 = (float)Math.pow(Math.max(0.0F, 1.0F - (float)Math.sqrt(f * f + f2 * f2)), 1.5);
                    int i2 = MathHelper.clamp((int)(f3 * 255.0F), 0, 255);
                    image.setColorArgb(j, i, 0xFF000000 | i2 << 16 | i2 << 8 | i2);
                }
            }

            mc.getTextureManager().registerTexture(GLOW_TEXTURE_ID, new NativeImageBackedTexture(GLOW_TEXTURE_ID::toString, image));
            this.glowTextureReady = true;
        }
    }

    private void ensureAtlas() {
        if (!this.atlasReady) {
            this.atlasReady = true;
            NativeImage image = new NativeImage(1024, 1024, true);
            int destX = 0;
            int destY = 0;
            int i = 0;
            List<Sprite> datas = new ArrayList<>(Arrays.asList(SPRITES));

            for (Sprite[] datas2 : C_NHS2) {
                datas.addAll(Arrays.asList(datas2));
            }

            for (Sprite data : datas) {
                try (
                    InputStream stream = mc.getResourceManager().open(data.id());
                    NativeImage nativeImage = NativeImage.read(stream);
                ) {
                    int width = nativeImage.getWidth();
                    int height = nativeImage.getHeight();
                    if (destX + width > 1024) {
                        destX = 0;
                        destY += i + 2;
                        i = 0;
                    }

                    if (destY + height > 1024) {
                        LOGGER.warn("Dash trail atlas is full, skipping {}", data.id());
                    } else {
                        nativeImage.copyRect(image, 0, 0, destX, destY, width, height, false, false);
                        this.atlasRegions
                            .put(
                                data.id(), new float[]{destX / 1024.0F, destY / 1024.0F, (destX + width) / 1024.0F, (destY + height) / 1024.0F}
                            );
                        destX += width + 2;
                        i = Math.max(i, height);
                    }
                } catch (IOException exception) {
                    LOGGER.warn("Dash trail texture {} failed to load", data.id(), exception);
                }
            }

            mc.getTextureManager().registerTexture(ATLAS_TEXTURE_ID, new CustomNativeImageBackedTexture(image));
        }
    }

    private void addSparks(Cubic helper, float f, float f2, float f3, float f4, float f5, long l) {
        boolean dashDots = this.dashDots.getValue();
        boolean dashSegments = this.dashSegments.getValue();

        for (Spark spark : helper.sparks) {
            float f6 = easeInOutQuad((float)spark.remainingLife(l) * f5);
            if (!(f6 <= 0.01F)) {
                Vec3d lerpedOffset = spark.lerpedOffset(f4);
                float x = (float)lerpedOffset.x;
                float y = (float)lerpedOffset.y;
                float z = (float)lerpedOffset.z;
                int i = ColorUtil.multAlpha(ColorUtil.interpolateColor(helper.color, -1, 0.45F), f6 * 0.75F);
                if (dashDots) {
                    float f7 = 0.052F + 0.065F * f6;
                    this.dotBatch.add(f + x, f2 + y, f3 + z, f7, f7, 0.0F, i);
                    this.dotBatch.add(f - x, f2 - y, f3 - z, f7, f7, 0.0F, i);
                }

                if (dashSegments) {
                    this.lineBatch.add(f + x, f2 + y, f3 + z, f - x, f2 - y, f3 - z, i);
                }
            }
        }
    }

    private static void drawQuads(VertexConsumer vertexConsumer, QuadBatch helper, Matrix4f matrix4f, Vector3f vector3f, Vector3f vector3f2) {
        for (int i = 0; i < helper.size; i++) {
            int i2 = i * 10;
            float f = helper.vertices[i2 + 3];
            float f2 = helper.vertices[i2 + 4];
            int i3 = helper.colors[i];
            if (!(f <= 0.001F) && !(f2 <= 0.001F) && (i3 >>> 24 & 0xFF) > 0) {
                float f3 = helper.vertices[i2];
                float f4 = helper.vertices[i2 + 1];
                float f5 = helper.vertices[i2 + 2];
                float f6 = f * 0.5F;
                float f7 = f2 * 0.5F;
                float radians = (float)Math.toRadians(helper.vertices[i2 + 5]);
                float f8 = MathHelper.cos(radians);
                float f9 = MathHelper.sin(radians);
                int alpha = i3 >>> 24 & 0xFF;
                int red = i3 >> 16 & 0xFF;
                int green = i3 >> 8 & 0xFF;
                int blue = i3 & 0xFF;
                float f10 = helper.vertices[i2 + 6];
                float f11 = helper.vertices[i2 + 7];
                float f12 = helper.vertices[i2 + 8];
                float f13 = helper.vertices[i2 + 9];
                quadVertex(
                    vertexConsumer, matrix4f, vector3f, vector3f2, f3, f4, f5, -f6, -f7, f8, f9, f10, f11, red, green, blue, alpha
                );
                quadVertex(
                    vertexConsumer, matrix4f, vector3f, vector3f2, f3, f4, f5, -f6, f7, f8, f9, f10, f13, red, green, blue, alpha
                );
                quadVertex(
                    vertexConsumer, matrix4f, vector3f, vector3f2, f3, f4, f5, f6, f7, f8, f9, f12, f13, red, green, blue, alpha
                );
                quadVertex(
                    vertexConsumer, matrix4f, vector3f, vector3f2, f3, f4, f5, f6, -f7, f8, f9, f12, f11, red, green, blue, alpha
                );
            }
        }
    }

    private static void quadVertex(
        VertexConsumer vertexConsumer,
        Matrix4f matrix,
        Vector3f vector3f,
        Vector3f vector3f2,
        float f,
        float f2,
        float f3,
        float f4,
        float f5,
        float f6,
        float f7,
        float u,
        float v,
        int red,
        int green,
        int blue,
        int alpha
    ) {
        float f8 = f4 * f6 - f5 * f7;
        float f9 = f4 * f7 + f5 * f6;
        vertexConsumer.vertex(
                matrix,
                f + vector3f.x * f8 + vector3f2.x * f9,
                f2 + vector3f.y * f8 + vector3f2.y * f9,
                f3 + vector3f.z * f8 + vector3f2.z * f9
            )
            .texture(u, v)
            .color(red, green, blue, alpha);
    }

    private void spawnFromPlayer(PlayerEntity player) {
        Vec3d entityPos = player.getEntityPos();
        Vec3d vec = this.lastPositions.put(player.getId(), entityPos);
        if (vec != null) {
            Vec3d vec2 = entityPos.subtract(vec);
            double d = Math.sqrt(vec2.x * vec2.x + vec2.z * vec2.z);
            if (!(d < 0.08) && !(vec2.lengthSquared() > 36.0)) {
                int i = MathHelper.clamp((int)(vec2.length() / 0.12), 1, 8);
                boolean flag3 = this.dashSegments.getValue() || this.dashDots.getValue();

                for (int j = 0; j < i; j++) {
                    float f = i == 1 ? 0.0F : (float)j / i;
                    this.spawnCubic(entityPos, vec2, f, flag3, player.getId());
                }

                this.trimCubics();
            }
        }
    }

    private void spawnCubic(Vec3d vec, Vec3d vec2, float f, boolean canSpark, int ownerId) {
        double x = vec.x - vec2.x * f + (this.random.nextDouble() * 0.16 - 0.08);
        double y = vec.y - vec2.y * f + this.height.getValue().floatValue() + 0.25 * this.random.nextDouble();
        double z = vec.z - vec2.z * f + (this.random.nextDouble() * 0.16 - 0.08);
        Vec3d vec3d = new Vec3d(x, y, z);
        Vec3d velocity = vec2.multiply(0.04);
        SpriteAnimation helper = SpriteAnimation.random(this.random, (long)this.randomLifetime());
        int lifetime = this.randomLifetime();
        float sizeScale = 0.88F + this.random.nextFloat() * 0.32F;
        this.cubics.add(new Cubic(ownerId, vec3d, velocity, helper, lifetime, this.nextColor(), sizeScale, canSpark, this.random));
    }

    private void tickCubics() {
        long currentTimeMillis = System.currentTimeMillis();
        boolean dashSegments = this.dashSegments.getValue();
        boolean dashDots = this.dashDots.getValue();

        for (int i = 0; i < this.cubics.size(); i++) {
            Cubic cubic = this.cubics.get(i);
            Cubic helper = this.motionSmoothing.getValue()
                    && i + 1 < this.cubics.size()
                    && this.cubics.get(i + 1).ownerId == cubic.ownerId
                ? this.cubics.get(i + 1)
                : null;
            cubic.tick(helper, this.random, dashSegments, dashDots, currentTimeMillis);
        }

        this.cubics.removeIf(helper24 -> helper24.isExpired(currentTimeMillis));
        this.trimCubics();
    }

    private boolean shouldTrail(PlayerEntity entity) {
        if (entity == null || !entity.isAlive()) {
            return false;
        } else if (entity != mc.player) {
            double squaredDistanceTo = mc.player.squaredDistanceTo(entity);
            double floatValue = this.maxDistance.getValue().floatValue();
            if (squaredDistanceTo > floatValue * floatValue) {
                return false;
            } else {
                boolean friend = Client.get().friendManager().isFriend(entity.getName().getString());
                return friend ? this.friends.getValue() : this.players.getValue();
            }
        } else {
            return !this.self.getValue() ? false : this.firstPerson.getValue() || !mc.options.getPerspective().isFirstPerson();
        }
    }

    private int randomLifetime() {
        return Math.round((550 + this.random.nextInt(280)) * this.dashLength.getValue());
    }

    private int nextColor() {
        int i = this.spawnCounter++;
        return switch (this.colorMode.getValue()) {
            case "Rainbow" -> Color.getHSBColor(
                    ((float)(System.currentTimeMillis() % 20000L) / 20000.0F * 4.0F * this.rainbowSpeed.getValue() + i * 0.012F)
                        % 1.0F,
                    0.85F,
                    1.0F
                )
                .getRGB();
            case "Random Palette" -> Color.getHSBColor(this.random.nextFloat(), 0.9F, 1.0F).getRGB();
            case "Custom" -> shadeColor(this.customColor.getValue(), i);
            default -> shadeColor(ThemeProvider.getVisualColor(), i);
        };
    }

    private static int shadeColor(int i, int i2) {
        float[] floats = Color.RGBtoHSB(i >> 16 & 0xFF, i >> 8 & 0xFF, i & 0xFF, null);
        int i3 = Color.HSBtoRGB(floats[0], Math.min(1.0F, floats[1] * 1.05F), floats[2] * 0.72F);
        float f = Math.abs(i2 % 36.0F / 36.0F * 2.0F - 1.0F);
        return ColorUtil.interpolateColor(i | 0xFF000000, i3 | 0xFF000000, f);
    }

    private void trimCubics() {
        int i = this.cubics.size() - MAX_CUBICS;
        if (i > 0) {
            this.cubics.subList(0, i).clear();
        }
    }

    private static float fadeCurve(float value) {
        float f = MathHelper.clamp(value, 0.0F, 1.0F);
        return smoothstep(0.0F, 0.08F, f) * (1.0F - smoothstep(0.3F, 1.0F, f));
    }

    private static float smoothstep(float f, float f2, float f3) {
        float f4 = MathHelper.clamp((f3 - f) / (f2 - f), 0.0F, 1.0F);
        return f4 * f4 * (3.0F - 2.0F * f4);
    }

    private static float easeInOutQuad(float value) {
        float f = MathHelper.clamp(value, 0.0F, 1.0F);
        return f <= 0.5F ? 2.0F * f * f : 1.0F - (float)Math.pow(-2.0F * f + 2.0F, 2.0) / 2.0F;
    }

    private static Identifier texture(String text) {
        return Identifier.of("zelesta", TEXTURES_DASHTRAIL_ + text);
    }

    private static Sprite singleSprite(int i, int width, int height) {
        return new Sprite(texture("dashcubics/dashcubic" + i + ".png"), width, height);
    }

    private static Sprite[] spriteSequence(int i, int i2, int width, int height) {
        Sprite[] datas = new Sprite[i2];

        for (int j = 0; j < i2; j++) {
            datas[j] = new Sprite(
                texture("dashcubics/group_dashs/group" + i + "/dashcubic" + (j + 1) + ".png"), width, height
            );
        }

        return datas;
    }

    @Environment(EnvType.CLIENT)
    private static final class CustomNativeImageBackedTexture extends NativeImageBackedTexture {
        private CustomNativeImageBackedTexture(NativeImage image) {
            super(DashTrail.ATLAS_TEXTURE_ID::toString, image);
            this.sampler = RenderSystem.getSamplerCache()
                .get(AddressMode.REPEAT, AddressMode.REPEAT, FilterMode.NEAREST, FilterMode.NEAREST, false);
        }
    }

    @Environment(EnvType.CLIENT)
    private record Sprite(Identifier id, int width, int height) {
    }

    @Environment(EnvType.CLIENT)
    private static final class QuadBatch {
        private static final int STRIDE = 10;
        private static final float[] FULL_UV = new float[]{0.0F, 0.0F, 1.0F, 1.0F};
        private float[] vertices = new float[640];
        private int[] colors = new int[64];
        private int size;

        private void clear() {
            this.size = 0;
        }

        private void add(float f, float f2, float f3, float f4, float f5, float f6, int i) {
            this.addWithUv(f, f2, f3, f4, f5, f6, i, FULL_UV);
        }

        private void addWithUv(float f, float f2, float f3, float f4, float f5, float f6, int i, float[] floats) {
            if (this.size == this.colors.length) {
                this.colors = Arrays.copyOf(this.colors, this.size * 2);
                this.vertices = Arrays.copyOf(this.vertices, this.vertices.length * 2);
            }

            int i2 = this.size * 10;
            this.vertices[i2] = f;
            this.vertices[i2 + 1] = f2;
            this.vertices[i2 + 2] = f3;
            this.vertices[i2 + 3] = f4;
            this.vertices[i2 + 4] = f5;
            this.vertices[i2 + 5] = f6;
            this.vertices[i2 + 6] = floats[0];
            this.vertices[i2 + 7] = floats[1];
            this.vertices[i2 + 8] = floats[2];
            this.vertices[i2 + 9] = floats[3];
            this.colors[this.size++] = i;
        }
    }

    @Environment(EnvType.CLIENT)
    private static final class Cubic {
        private final int ownerId;
        private final SpriteAnimation spriteAnimation;
        private final long spawnTime = System.currentTimeMillis();
        private final int lifetimeMs;
        private final int color;
        private final float sizeScale;
        private final boolean canSpark;
        private final List<Spark> sparks = new ArrayList<>();
        private Vec3d position;
        private Vec3d prevPos;
        private Vec3d velocity;
        private float roll;

        private Cubic(int ownerId, Vec3d vec3d, Vec3d velocity, SpriteAnimation spriteAnimation, int i2, int color, float sizeScale, boolean canSpark, Random random) {
            this.ownerId = ownerId;
            this.position = vec3d;
            this.prevPos = vec3d;
            this.velocity = velocity;
            this.spriteAnimation = spriteAnimation;
            this.lifetimeMs = Math.max(1, i2);
            this.color = color;
            this.sizeScale = sizeScale;
            this.canSpark = canSpark;
            this.roll = random.nextFloat() * 360.0F;
            this.updateRoll();
        }

        private void tick(Cubic helper, Random random, boolean flag3, boolean flag4, long l) {
            this.prevPos = this.position;
            Vec3d vec = helper != null ? helper.velocity : this.velocity;
            this.velocity = vec.multiply(0.9523809523809523);
            double d = this.velocity.y < 0.0 ? 1.0 : 3.5;
            this.position = this.position.add(this.velocity.x * 5.0, this.velocity.y * 5.0 / d, this.velocity.z * 5.0);
            this.updateRoll();
            if (this.canSpark && (flag3 || flag4)) {
                if (this.sparks.size() < 5 && this.lifeProgress(l) < 0.3F && random.nextInt(12) > 6) {
                    this.sparks.add(new Spark(random));
                }

                for (Spark spark : this.sparks) {
                    spark.tick();
                }

                this.sparks.removeIf(Spark::isExpired);
            } else {
                this.sparks.clear();
            }
        }

        private Vec3d lerpedPos(float value) {
            return this.prevPos.lerp(this.position, MathHelper.clamp(value, 0.0F, 1.0F));
        }

        private float lifeProgress(long l) {
            return MathHelper.clamp((float)(l - this.spawnTime) / this.lifetimeMs, 0.0F, 1.0F);
        }

        private boolean isExpired(long l) {
            if (this.lifeProgress(l) < 1.0F) {
                return false;
            } else {
                for (Spark spark : this.sparks) {
                    if (!spark.isExpired()) {
                        return false;
                    }
                }

                return true;
            }
        }

        private void updateRoll() {
            double d = Math.sqrt(this.velocity.x * this.velocity.x + this.velocity.z * this.velocity.z);
            if (!(d < MIN_ROLL_SPEED)) {
                float degrees = (float)Math.toDegrees(Math.atan2(this.velocity.z, this.velocity.x) - (Math.PI / 2));
                if (degrees < 0.0F) {
                    degrees += 360.0F;
                }

                this.roll = degrees - 60.0F;
            }
        }
    }

    @Environment(EnvType.CLIENT)
    private static final class Spark {
        private final double speed;
        private final double yawAngle;
        private final double pitchAngle;
        private final long spawnTime = System.currentTimeMillis();
        private Vec3d position = Vec3d.ZERO;
        private Vec3d prevOffset = Vec3d.ZERO;

        private Spark(Random random) {
            this.speed = random.nextDouble() / 50.0;
            this.yawAngle = Math.toRadians(random.nextDouble() * 360.0);
            this.pitchAngle = Math.toRadians(-180.0 + random.nextDouble() * 180.0);
        }

        private void tick() {
            this.prevOffset = this.position;
            this.position = this.position
                .add(Math.sin(this.yawAngle) * this.speed, Math.cos(this.pitchAngle) * this.speed, Math.cos(this.yawAngle) * this.speed);
        }

        private Vec3d lerpedOffset(float value4) {
            return this.prevOffset.lerp(this.position, MathHelper.clamp(value4, 0.0F, 1.0F));
        }

        private double remainingLife(long l) {
            return 1.0 - MathHelper.clamp((l - this.spawnTime) / 1000.0, 0.0, 1.0);
        }

        private boolean isExpired() {
            return this.remainingLife(System.currentTimeMillis()) <= 0.0;
        }
    }

    @Environment(EnvType.CLIENT)
    private static final class LineBatch {
        private float[] vertices = new float[192];
        private int[] colors = new int[32];
        private int size;

        private void clear() {
            this.size = 0;
        }

        private void add(float f, float f2, float f3, float f4, float f5, float f6, int i) {
            if (this.size == this.colors.length) {
                this.colors = Arrays.copyOf(this.colors, this.size * 2);
                this.vertices = Arrays.copyOf(this.vertices, this.vertices.length * 2);
            }

            int i2 = this.size * 6;
            this.vertices[i2] = f;
            this.vertices[i2 + 1] = f2;
            this.vertices[i2 + 2] = f3;
            this.vertices[i2 + 3] = f4;
            this.vertices[i2 + 4] = f5;
            this.vertices[i2 + 5] = f6;
            this.colors[this.size++] = i;
        }
    }

    @Environment(EnvType.CLIENT)
    private static final class SpriteAnimation {
        private final Sprite[] frames;
        private final long startTime;
        private final long durationMs;

        private SpriteAnimation(Sprite[] frames, long startTime, long l2) {
            this.frames = frames;
            this.startTime = startTime;
            this.durationMs = Math.max(1L, l2);
        }

        private static SpriteAnimation random(Random random, long l) {
            return random.nextInt(100) > 40
                ? new SpriteAnimation(DashTrail.C_NHS2[random.nextInt(DashTrail.C_NHS2.length)], System.currentTimeMillis(), l)
                : new SpriteAnimation(
                    new Sprite[]{DashTrail.SPRITES[random.nextInt(DashTrail.SPRITES.length)]}, System.currentTimeMillis(), l
                );
        }

        private Sprite frameAt(long l) {
            if (this.frames.length <= 1) {
                return this.frames[0];
            } else {
                long l2 = Math.max(0L, l - this.startTime);
                int i = MathHelper.clamp((int)((float)l2 / (float)this.durationMs * this.frames.length), 0, this.frames.length - 1);
                return this.frames[i];
            }
        }
    }
}
