package zelesta.topka.features.module.impl.render;

import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.vertex.VertexFormat.DrawMode;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Map.Entry;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.RenderSetup;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.VertexConsumerProvider.Immediate;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.client.util.BufferAllocator;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.BlockPos.Mutable;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;
import zelesta.topka.features.module.api.Category;
import zelesta.topka.features.module.api.Module;
import zelesta.topka.features.module.api.ModuleInfo;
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
    name = "GroundTiles",
    desc = "Glowing floor tiles",
    category = Category.RENDER
)
@Environment(EnvType.CLIENT)
public class GroundTiles extends Module {
    public final SliderSetting length = new SliderSetting(this, "Length", 1500.0F, 500.0F, 4000.0F, 50.0F);
    public final SliderSetting groundOpacity = new SliderSetting(this, "Opacity", 0.55F, 0.1F, 1.0F, 0.05F);
    public final SliderSetting groundGlow = new SliderSetting(this, "Edge glow", 0.8F, 0.0F, 1.0F, 0.05F);
    public final SliderSetting groundGlowHeight = new SliderSetting(this, "Edge height", 0.35F, 0.05F, 1.0F, 0.05F);
    public final ModeSetting colorMode = new ModeSetting(this, "Color", "Theme", "Rainbow", "Custom");
    public final SliderSetting rainbowSpeed = new SliderSetting(this, "Rainbow speed", 1.0F, 0.1F, 4.0F, 0.1F)
        .setVisible(() -> this.colorMode.is("Rainbow"));
    public final ColorSetting trailColor = new ColorSetting(this, "Color", -49088).setVisible(() -> this.colorMode.is("Custom"));
    private static final double MIN_MOVE_DISTANCE_SQ = 9.0E-4;
    private static final int GROUND_SEARCH_DEPTH = 2;
    private static final int SUPPORT_CHECK_INTERVAL = 5;
    private static final long COLLAPSE_FADE_MS = 300L;
    private static final float FADE_IN_MS = 220.0F;
    private static final float DARKEN_FACTOR = 0.6F;
    private static final double SURFACE_OFFSET = 0.02;
    private static final RenderPipeline FILL_PIPELINE = RenderPipelines.register(
        RenderPipeline.builder(RenderPipelines.POSITION_COLOR_SNIPPET)
            .withLocation(Identifier.of("client", "pipeline/ground_tiles_fill"))
            .withVertexFormat(VertexFormats.POSITION_COLOR, DrawMode.QUADS)
            .withCull(false)
            .withDepthTestFunction(DepthTestFunction.LEQUAL_DEPTH_TEST)
            .withDepthWrite(false)
            .withDepthBias(-2.0F, -20.0F)
            .withBlend(BlendFunction.TRANSLUCENT)
            .build()
    );
    private static final RenderPipeline GLOW_PIPELINE = RenderPipelines.register(
        RenderPipeline.builder(RenderPipelines.POSITION_COLOR_SNIPPET)
            .withLocation(Identifier.of("client", "pipeline/ground_tiles_glow"))
            .withVertexFormat(VertexFormats.POSITION_COLOR, DrawMode.QUADS)
            .withCull(false)
            .withDepthTestFunction(DepthTestFunction.LEQUAL_DEPTH_TEST)
            .withDepthWrite(false)
            .withDepthBias(-1.0F, -6.0F)
            .withBlend(BlendFunction.LIGHTNING)
            .build()
    );
    private static final RenderLayer FILL_LAYER = RenderLayer.of(
        "client_ground_tiles_fill", RenderSetup.builder(FILL_PIPELINE).translucent().expectedBufferSize(16384).build()
    );
    private static final RenderLayer GLOW_LAYER = RenderLayer.of(
        "client_ground_tiles_glow", RenderSetup.builder(GLOW_PIPELINE).translucent().expectedBufferSize(16384).build()
    );
    private final Map<Long, Long> tiles = new LinkedHashMap<>();
    private final Map<Long, Long> collapsingTiles = new HashMap<>();
    private final Mutable mutable = new Mutable();
    private long lastTilePos = Long.MIN_VALUE;
    private Vec3d lastPos;
    private int ticksSinceSupportCheck;
    private final BufferAllocator bufferAllocator = new BufferAllocator(65536);
    private final Immediate immediate = VertexConsumerProvider.immediate(this.bufferAllocator);

    public static GroundTiles get() {
        return Instance.get(GroundTiles.class);
    }

    @Override
    protected void onDisable() {
        super.onDisable();
        this.reset();
    }

    @EventHandler
    public void onWorldLoad(WorldLoadEvent event) {
        this.reset();
    }

    private void reset() {
        this.tiles.clear();
        this.collapsingTiles.clear();
        this.lastTilePos = Long.MIN_VALUE;
        this.lastPos = null;
    }

    @EventHandler
    public void onTick(EventTick event) {
        if (mc.player != null && mc.world != null) {
            long currentTimeMillis = System.currentTimeMillis();
            long longValue = this.length.getValue().longValue();
            this.trackStep(currentTimeMillis);
            if (++this.ticksSinceSupportCheck >= SUPPORT_CHECK_INTERVAL) {
                this.ticksSinceSupportCheck = 0;

                for (long pos : this.tiles.keySet()) {
                    if (!this.collapsingTiles.containsKey(pos) && !this.isSolidBlock(this.mutable.set(pos))) {
                        this.collapsingTiles.put(pos, currentTimeMillis);
                    }
                }
            }

            this.tiles.entrySet().removeIf(entry -> currentTimeMillis - entry.getValue() > longValue);
            this.collapsingTiles.entrySet().removeIf(entry2 -> {
                boolean flag = currentTimeMillis - entry2.getValue() > COLLAPSE_FADE_MS;
                if (flag) {
                    this.tiles.remove(entry2.getKey());
                }

                return flag || !this.tiles.containsKey(entry2.getKey());
            });
        } else {
            this.reset();
        }
    }

    private void trackStep(long l) {
        Vec3d entityPos = mc.player.getEntityPos();
        if (this.lastPos != null) {
            double d = entityPos.x - this.lastPos.x;
            double d2 = entityPos.z - this.lastPos.z;
            if (d * d + d2 * d2 < MIN_MOVE_DISTANCE_SQ) {
                return;
            }
        }

        this.lastPos = entityPos;
        BlockPos blockPos = this.supportingBlockUnderPlayer();
        if (blockPos == null) {
            this.lastTilePos = Long.MIN_VALUE;
        } else {
            long longValue = blockPos.asLong();
            if (longValue != this.lastTilePos) {
                this.lastTilePos = longValue;
                this.tiles.put(longValue, l);
                this.collapsingTiles.remove(longValue);
            }
        }
    }

    private BlockPos supportingBlockUnderPlayer() {
        this.mutable.set(MathHelper.floor(mc.player.getX()), MathHelper.floor(mc.player.getY()) - 1, MathHelper.floor(mc.player.getZ()));

        for (int i = 0; i <= 2; i++) {
            if (this.isSolidBlock(this.mutable)) {
                return this.mutable.toImmutable();
            }

            this.mutable.move(Direction.DOWN);
        }

        return null;
    }

    private boolean isSolidBlock(BlockPos pos) {
        BlockState blockState = mc.world.getBlockState(pos);
        return !blockState.isAir() && Block.isShapeFullCube(blockState.getCollisionShape(mc.world, pos));
    }

    private float collapseFade(long l, long l2) {
        Long collapsingTile = this.collapsingTiles.get(l);
        return collapsingTile == null ? 1.0F : MathHelper.clamp(1.0F - (float)(l2 - collapsingTile) / 300.0F, 0.0F, 1.0F);
    }

    private int resolveColor() {
        return switch (this.colorMode.getValue()) {
            case "Rainbow" -> ColorUtil.getGlobalRainbow(this.rainbowSpeed.getValue());
            case "Custom" -> this.trailColor.getValue();
            default -> ThemeProvider.getVisualColor();
        };
    }

    @EventHandler
    public void onRender(EventRender3D event) {
        if (mc.player != null && mc.world != null && !this.tiles.isEmpty()) {
            long currentTimeMillis = System.currentTimeMillis();
            float longValue = (float)this.length.getValue().longValue();
            Vec3d cameraPos = mc.gameRenderer.getCamera().getCameraPos();
            Matrix4f positionMatrix = event.getMatrixStack().peek().getPositionMatrix();
            int color = this.resolveColor();
            VertexConsumer buffer = this.immediate.getBuffer(FILL_LAYER);

            for (Entry<Long, Long> entry : this.tiles.entrySet()) {
                long l = currentTimeMillis - entry.getValue();
                float f = this.tileAlpha(entry.getKey(), l, longValue, currentTimeMillis) * this.groundOpacity.getValue();
                if (!(f <= 0.001F)) {
                    int argb = ColorUtil.replAlpha(shadeColor(color, (float)l / longValue), (int)(f * 255.0F));
                    BlockPos fromLong = BlockPos.fromLong(entry.getKey());
                    float x = (float)(fromLong.getX() - cameraPos.x);
                    float z = (float)(fromLong.getZ() - cameraPos.z);
                    double d = Math.sqrt(
                        square(fromLong.getX() + 0.5 - cameraPos.x)
                            + square(fromLong.getY() + 0.5 - cameraPos.y)
                            + square(fromLong.getZ() + 0.5 - cameraPos.z)
                    );
                    float y = (float)(fromLong.getY() + 1.0 + SURFACE_OFFSET - cameraPos.y + MathHelper.clamp(d * 0.004, 0.0, 0.6));
                    buffer.vertex(positionMatrix, x, y, z).color(argb);
                    buffer.vertex(positionMatrix, x, y, z + 1.0F).color(argb);
                    buffer.vertex(positionMatrix, x + 1.0F, y, z + 1.0F).color(argb);
                    buffer.vertex(positionMatrix, x + 1.0F, y, z).color(argb);
                }
            }

            float groundGlow = this.groundGlow.getValue();
            if (groundGlow > 0.001F) {
                float groundGlowHeight = this.groundGlowHeight.getValue();
                VertexConsumer vertexConsumer = this.immediate.getBuffer(GLOW_LAYER);

                for (Entry<Long, Long> entry2 : this.tiles.entrySet()) {
                    long l2 = currentTimeMillis - entry2.getValue();
                    float f4 = this.tileAlpha(entry2.getKey(), l2, longValue, currentTimeMillis) * groundGlow;
                    if (!(f4 <= 0.001F)) {
                        int argb2 = ColorUtil.replAlpha(shadeColor(color, (float)l2 / longValue), (int)(f4 * 255.0F));
                        BlockPos pos = BlockPos.fromLong(entry2.getKey());
                        float f5 = (float)(pos.getX() - cameraPos.x);
                        float f6 = f5 + 1.0F;
                        float f7 = (float)(pos.getZ() - cameraPos.z);
                        float f8 = f7 + 1.0F;
                        float f9 = (float)(pos.getY() + 1.001 - cameraPos.y);
                        float f10 = f9 + groundGlowHeight;
                        if (!this.tiles.containsKey(pos.north().asLong())) {
                            drawGlowSide(vertexConsumer, positionMatrix, f5, f7, f6, f7, f9, f10, argb2);
                        }

                        if (!this.tiles.containsKey(pos.south().asLong())) {
                            drawGlowSide(vertexConsumer, positionMatrix, f6, f8, f5, f8, f9, f10, argb2);
                        }

                        if (!this.tiles.containsKey(pos.west().asLong())) {
                            drawGlowSide(vertexConsumer, positionMatrix, f5, f8, f5, f7, f9, f10, argb2);
                        }

                        if (!this.tiles.containsKey(pos.east().asLong())) {
                            drawGlowSide(vertexConsumer, positionMatrix, f6, f7, f6, f8, f9, f10, argb2);
                        }
                    }
                }
            }

            this.immediate.draw();
        }
    }

    private float tileAlpha(long l, long l2, float f, long l3) {
        if (l2 >= 0L && !((float)l2 > f)) {
            float f2 = 1.0F - (float)l2 / f;
            float f3 = MathHelper.clamp((float)l2 / FADE_IN_MS, 0.0F, 1.0F);
            return f3 * smoothstep(f2) * this.collapseFade(l, l3);
        } else {
            return 0.0F;
        }
    }

    private static int shadeColor(int i, float value) {
        return ColorUtil.overCol(i, ColorUtil.multDark(i, DARKEN_FACTOR), smoothstep(MathHelper.clamp(value, 0.0F, 1.0F)));
    }

    private static void drawGlowSide(
        VertexConsumer vertexConsumer, Matrix4f matrix, float x, float z, float x2, float z2, float y, float y2, int argb
    ) {
        int argb2 = argb & 16777215;
        vertexConsumer.vertex(matrix, x, y, z).color(argb);
        vertexConsumer.vertex(matrix, x2, y, z2).color(argb);
        vertexConsumer.vertex(matrix, x2, y2, z2).color(argb2);
        vertexConsumer.vertex(matrix, x, y2, z).color(argb2);
    }

    private static float smoothstep(float f) {
        return f * f * (3.0F - 2.0F * f);
    }

    private static double square(double d) {
        return d * d;
    }
}
