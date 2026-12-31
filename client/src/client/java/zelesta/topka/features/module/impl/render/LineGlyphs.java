package zelesta.topka.features.module.impl.render;

import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.vertex.VertexFormat.DrawMode;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.block.BlockState;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.VertexConsumerProvider.Immediate;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.client.util.BufferAllocator;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import zelesta.topka.features.module.api.Category;
import zelesta.topka.features.module.api.Module;
import zelesta.topka.features.module.api.ModuleInfo;
import zelesta.topka.features.module.api.settings.impl.BooleanSetting;
import zelesta.topka.features.module.api.settings.impl.SliderSetting;
import zelesta.topka.other.manager.event_impl.EventRender3D;
import zelesta.topka.other.manager.event_impl.EventTick;
import zelesta.topka.other.manager.event_impl.WorldLoadEvent;
import zelesta.topka.other.manager.events.orbit.EventHandler;
import zelesta.topka.other.utils.colors.ColorChoice;
import zelesta.topka.other.utils.colors.ColorUtil;

@ModuleInfo(
    name = "LineGlyphs",
    desc = "Glowing grid glyphs",
    category = Category.RENDER
)
@Environment(EnvType.CLIENT)
public class LineGlyphs extends Module {
    private static final RenderPipeline GLYPH_PIPELINE = RenderPipelines.register(
        RenderPipeline.builder(RenderPipelines.POSITION_TEX_COLOR_SNIPPET)
            .withLocation(Identifier.of("client", "pipeline/line_glyphs"))
            .withVertexFormat(VertexFormats.POSITION_TEXTURE_COLOR, DrawMode.QUADS)
            .withBlend(BlendFunction.TRANSLUCENT)
            .withDepthTestFunction(DepthTestFunction.LEQUAL_DEPTH_TEST)
            .withDepthWrite(false)
            .withCull(false)
            .build()
    );
    private static final RenderLayer GLYPH_LAYER = FireFlies.layer(
        "client_line_glyphs", GLYPH_PIPELINE, "textures/particles/firefly_bloom.png"
    );
    private static final float[][] GLOW_PASSES = new float[][]{{1.0F, 0.0F, 1.0F}, {1.5F, 4.0F, 0.1F}, {1.9F, 9.0F, 0.04F}};
    private static final long FADE_DURATION_MS = 500L;
    private static final long COLOR_OFFSET_PER_GLYPH = 400L;
    private static final long COLOR_OFFSET_PER_POINT = 120L;
    public final SliderSetting count = new SliderSetting(this, "Count", 70.0F, 10.0F, 200.0F, 1.0F);
    public final BooleanSetting slowSpeed = new BooleanSetting(this, "Slow speed", false);
    public final BooleanSetting glow = new BooleanSetting(this, "Glow", true);
    private final ColorChoice colorChoice = new ColorChoice(this, "Color", "Custom color", -6862849);
    private final List<Glyph> glyphs = new ArrayList<>();
    private final Random random = new Random();
    private final BufferAllocator bufferAllocator = new BufferAllocator(65536);
    private final Vector3f cameraForward = new Vector3f();
    private float[] pointCoords = new float[48];
    private float[] segmentWidths = new float[16];
    private int[] pointColors = new int[16];

    @Override
    protected void onDisable() {
        super.onDisable();
        this.glyphs.clear();
    }

    @EventHandler
    public void onWorldLoad(WorldLoadEvent event) {
        this.glyphs.clear();
    }

    @EventHandler
    public void onTick(EventTick event) {
        if (mc.player != null && mc.world != null) {
            boolean slowSpeed = this.slowSpeed.getValue();

            for (Glyph helper : this.glyphs) {
                helper.tick(slowSpeed);
            }

            long currentTimeMillis = System.currentTimeMillis();
            this.glyphs.removeIf(helper2 -> helper2.dying && currentTimeMillis - helper2.deathTime > FADE_DURATION_MS);
            int intValue = this.count.getValue().intValue();

            while (this.glyphs.size() < intValue) {
                this.glyphs.add(new Glyph(this.randomSpawnPos(), this.randomInt(7, 12)));
            }
        }
    }

    @EventHandler
    public void onRender(EventRender3D event) {
        if (mc.player != null && mc.world != null && !this.glyphs.isEmpty()) {
            Camera camera = mc.gameRenderer.getCamera();
            Vec3d cameraPos = camera.getCameraPos();
            camera.getRotation().transform(0.0F, 0.0F, -1.0F, this.cameraForward);
            float tickDelta = event.getTickDelta();
            float f = 2.0F / (event.getProjectionMatrix().m11() * mc.getWindow().getFramebufferHeight());
            Matrix4f positionMatrix = event.getMatrixStack().peek().getPositionMatrix();
            boolean glow = this.glow.getValue();
            int i = glow ? GLOW_PASSES.length : 1;
            Immediate immediate = VertexConsumerProvider.immediate(this.bufferAllocator);
            VertexConsumer buffer = immediate.getBuffer(glow ? FireFlies.BLOOM_LAYER : GLYPH_LAYER);

            for (int j = 0; j < this.glyphs.size(); j++) {
                Glyph helper = this.glyphs.get(j);
                int i2 = helper.points.size();
                if (i2 >= 2) {
                    if (this.segmentWidths.length < i2) {
                        this.pointCoords = new float[i2 * 6];
                        this.segmentWidths = new float[i2 * 2];
                        this.pointColors = new int[i2 * 2];
                    }

                    float f2 = helper.projectPoints(tickDelta, cameraPos);
                    float f3 = 1.0E-4F + 3.0F * MathHelper.clamp(1.0F - f2 / 20.0F, 0.0F, 1.0F);
                    float f4 = helper.fadeAlpha();

                    for (int k = 0; k < i2; k++) {
                        int i3 = this.colorChoice.get(j * COLOR_OFFSET_PER_GLYPH + k * COLOR_OFFSET_PER_POINT) | 0xFF000000;
                        this.pointColors[k] = ColorUtil.overCol(i3, -1, 0.1F);
                    }

                    for (int l = 0; l < i; l++) {
                        float[] floats = GLOW_PASSES[l];
                        float f5 = Math.min(f3 * floats[0] + floats[1], 15.0F) * 0.5F * f;
                        float f6 = f4 * floats[2];

                        for (int m = 0; m < i2 - 1; m++) {
                            int i4 = m * 3;
                            int i5 = i4 + 3;
                            float f7 = this.pointCoords[i4] * this.cameraForward.x
                                + this.pointCoords[i4 + 1] * this.cameraForward.y
                                + this.pointCoords[i4 + 2] * this.cameraForward.z;
                            float f8 = this.pointCoords[i5] * this.cameraForward.x
                                + this.pointCoords[i5 + 1] * this.cameraForward.y
                                + this.pointCoords[i5 + 2] * this.cameraForward.z;
                            if (!(f7 < -0.5F) || !(f8 < -0.5F)) {
                                int argb = ColorUtil.replAlpha(this.pointColors[m], f6 * (0.25F + (float)m / i2 / 1.75F));
                                int i7 = ColorUtil.replAlpha(
                                    this.pointColors[m + 1], f6 * (0.25F + (float)(m + 1) / i2 / 1.75F)
                                );
                                FireFlies.beam(
                                    buffer,
                                    positionMatrix,
                                    this.pointCoords[i4],
                                    this.pointCoords[i4 + 1],
                                    this.pointCoords[i4 + 2],
                                    this.pointCoords[i5],
                                    this.pointCoords[i5 + 1],
                                    this.pointCoords[i5 + 2],
                                    f5 * this.segmentWidths[m],
                                    f5 * this.segmentWidths[m + 1],
                                    argb,
                                    i7
                                );
                            }
                        }
                    }
                }
            }

            immediate.draw();
        }
    }

    private BlockPos randomSpawnPos() {
        double intValue = mc.options.getFov().getValue().intValue();
        float yaw = mc.player.getYaw();
        BlockPos pos = BlockPos.ofFloored(mc.player.getX(), mc.player.getY(), mc.player.getZ());

        for (int i = 0; i < 16; i++) {
            double d = this.randomInt(6, 24);
            float radians = (float)Math.toRadians(this.randomInt((int)(yaw - intValue * 0.75), (int)(yaw + intValue * 0.75)));
            BlockPos pos2 = pos.add((int)(-MathHelper.sin(radians) * d), this.randomInt(0, 12), (int)(MathHelper.cos(radians) * d));
            if (this.isPassable(pos2)) {
                return pos2;
            }
        }

        return pos;
    }

    private boolean isPassable(BlockPos pos) {
        BlockState blockState = mc.world.getBlockState(pos);
        return blockState.isAir() ? true : blockState.getFluidState().isEmpty() && blockState.getCollisionShape(mc.world, pos).isEmpty();
    }

    private int randomInt(int i, int i2) {
        return i2 <= i ? i : this.random.nextInt(i2 - i) + i;
    }

    private static BlockPos offsetByAngles(BlockPos pos, int i, int i2, int i3) {
        float radians = (float)Math.toRadians(i);
        int i4 = (int)(MathHelper.sin((float)Math.toRadians(i2)) * i3);
        float f = i2 != 0 ? 0.0F : i3;
        return pos.add((int)(-MathHelper.sin(radians) * f), i4, (int)(MathHelper.cos(radians) * f));
    }

    @Environment(EnvType.CLIENT)
    private final class Glyph {
        private final List<BlockPos> points = new ArrayList<>();
        private final long spawnTime = System.currentTimeMillis();
        private int yaw = LineGlyphs.this.random.nextInt(4) * 90;
        private int pitch = (LineGlyphs.this.random.nextInt(2) - 1) * 90;
        private int segmentsLeft;
        private int ticksLeft;
        private int segmentTicks;
        private boolean dying;
        private long deathTime;

        private Glyph(BlockPos pos, int segmentsLeft) {
            this.points.add(pos);
            this.segmentsLeft = segmentsLeft;
        }

        private void tick(boolean flag2) {
            if (this.segmentsLeft == 0 && !this.dying) {
                this.dying = true;
                this.deathTime = System.currentTimeMillis();
            }

            if (this.ticksLeft > 0) {
                this.ticksLeft = Math.max(0, this.ticksLeft - (flag2 ? 1 : 2));
            } else if (!this.dying) {
                BlockPos point = this.points.get(this.points.size() - 1);

                for (int i = 0; i < 6; i++) {
                    int pitch = this.pitch;

                    for (int j = 0; j < 150 && Math.abs(pitch - this.pitch) != 90; j++) {
                        pitch = (LineGlyphs.this.random.nextInt(4) - 2) * 90;
                    }

                    int yaw = LineGlyphs.this.random.nextInt(4) * 90;
                    int segmentTicks = LineGlyphs.this.randomInt(0, 3);
                    BlockPos pos = LineGlyphs.offsetByAngles(point, yaw, pitch, segmentTicks);
                    if (LineGlyphs.this.isPassable(pos)) {
                        this.yaw = yaw;
                        this.pitch = pitch;
                        this.ticksLeft = this.segmentTicks = segmentTicks;
                        this.points.add(pos);
                        this.segmentsLeft--;
                        return;
                    }
                }

                this.segmentsLeft = 0;
            }
        }

        private float projectPoints(float f, Vec3d vec) {
            float delta = MathHelper.clamp(1.0F - (this.ticksLeft - f) / Math.max(1, this.segmentTicks), 0.0F, 1.0F);
            int i = this.points.size();
            float maxValue = Float.MAX_VALUE;

            for (int j = 0; j < i; j++) {
                BlockPos point = this.points.get(j);
                float f2 = (float)(point.getX() - vec.x);
                float f3 = (float)(point.getY() - vec.y);
                float f4 = (float)(point.getZ() - vec.z);
                float f5 = (float)Math.sqrt(f2 * f2 + f3 * f3 + f4 * f4);
                maxValue = Math.min(maxValue, f5);
                if (j == i - 1 && !this.dying) {
                    BlockPos pos = this.points.get(i - 2);
                    f2 = (float)(MathHelper.lerp(delta, pos.getX(), point.getX()) - vec.x);
                    f3 = (float)(MathHelper.lerp(delta, pos.getY(), point.getY()) - vec.y);
                    f4 = (float)(MathHelper.lerp(delta, pos.getZ(), point.getZ()) - vec.z);
                    f5 = (float)Math.sqrt(f2 * f2 + f3 * f3 + f4 * f4);
                }

                LineGlyphs.this.pointCoords[j * 3] = f2;
                LineGlyphs.this.pointCoords[j * 3 + 1] = f3;
                LineGlyphs.this.pointCoords[j * 3 + 2] = f4;
                LineGlyphs.this.segmentWidths[j] = f5;
            }

            return maxValue;
        }

        private float fadeAlpha() {
            long currentTimeMillis = System.currentTimeMillis();
            return this.dying
                ? Math.max(0.0F, 1.0F - (float)(currentTimeMillis - this.deathTime) / 500.0F)
                : Math.min(1.0F, (float)(currentTimeMillis - this.spawnTime) / 500.0F);
        }
    }
}
