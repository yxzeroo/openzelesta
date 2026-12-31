package zelesta.topka.features.module.impl.render;

import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.vertex.VertexFormat.DrawMode;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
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
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.Heightmap.Type;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import zelesta.topka.features.module.api.Category;
import zelesta.topka.features.module.api.Module;
import zelesta.topka.features.module.api.ModuleInfo;
import zelesta.topka.features.module.api.settings.impl.ColorSetting;
import zelesta.topka.features.module.api.settings.impl.ModeSetting;
import zelesta.topka.features.module.api.settings.impl.SliderSetting;
import zelesta.topka.other.manager.event_impl.EventRender3D;
import zelesta.topka.other.manager.event_impl.MotionEvent;
import zelesta.topka.other.manager.event_impl.WorldLoadEvent;
import zelesta.topka.other.manager.events.orbit.EventHandler;
import zelesta.topka.other.utils.animation.Animation;
import zelesta.topka.other.utils.animation.Easings;
import zelesta.topka.other.utils.annotation.IMinecraft;
import zelesta.topka.other.utils.colors.ColorUtil;
import zelesta.topka.other.utils.math.MathUtil;

@ModuleInfo(
    name = "3D Cubes",
    desc = "Glowing 3D cubes",
    category = Category.RENDER
)
@Environment(EnvType.CLIENT)
public class ThreeDCubes extends Module {
    public ModeSetting typeColor = new ModeSetting(this, "Color Mode", "Theme", "Rainbow", "Custom");
    public SliderSetting rainbowSpeed = new SliderSetting(this, "Rainbow speed", 1.0F, 0.1F, 4.0F, 0.1F)
        .withManualMax(6.0F)
        .setVisible(() -> this.typeColor.is("Rainbow"));
    public ColorSetting tintColor = new ColorSetting(this, "Color", -16711681).setVisible(() -> this.typeColor.is("Custom"));
    public SliderSetting cubeCount = new SliderSetting(this, "Cube count", 100.0F, 50.0F, 300.0F, 1.0F).withManualMax(500.0F);
    public SliderSetting cubeSize = new SliderSetting(this, "Cube size", 0.26F, 0.1F, 0.6F, 0.02F).withManualMax(0.9F);
    private static final long LIFETIME_MS = 1500L;
    private static final double MAX_RENDER_DISTANCE_SQ = 9216.0;
    private static final float[][] CUBE_VERTICES = new float[][]{
        {-1.0F, -1.0F, -1.0F},
        {1.0F, -1.0F, -1.0F},
        {1.0F, -1.0F, 1.0F},
        {-1.0F, -1.0F, 1.0F},
        {-1.0F, 1.0F, -1.0F},
        {1.0F, 1.0F, -1.0F},
        {1.0F, 1.0F, 1.0F},
        {-1.0F, 1.0F, 1.0F}
    };
    private static final int[][] CUBE_FACES = new int[][]{{0, 1, 2, 3}, {4, 5, 6, 7}, {0, 1, 5, 4}, {2, 3, 7, 6}, {1, 2, 6, 5}, {3, 0, 4, 7}};
    private static final int[][] CUBE_EDGES = new int[][]{
        {0, 1}, {1, 2}, {2, 3}, {3, 0}, {4, 5}, {5, 6}, {6, 7}, {7, 4}, {0, 4}, {1, 5}, {2, 6}, {3, 7}
    };
    private final List<Cube> cubes = new ArrayList<>();
    private final List<Cube> visibleCubes = new ArrayList<>();
    private final BufferAllocator bufferAllocator = new BufferAllocator(65536);
    private long lastFrameNanos = System.nanoTime();
    private static final Identifier GLOW_TEXTURE = Identifier.of("client", "textures/particles/glow.png");
    private static final RenderPipeline FILL_PIPELINE = RenderPipelines.register(
        RenderPipeline.builder(RenderPipelines.POSITION_COLOR_SNIPPET)
            .withLocation(Identifier.of("client", "svetoch_fill"))
            .withVertexFormat(VertexFormats.POSITION_COLOR, DrawMode.QUADS)
            .withCull(false)
            .withDepthTestFunction(DepthTestFunction.LEQUAL_DEPTH_TEST)
            .withDepthWrite(false)
            .withBlend(BlendFunction.TRANSLUCENT)
            .build()
    );
    private static final RenderLayer FILL_LAYER = RenderLayer.of(
        "svetoch_fill", RenderSetup.builder(FILL_PIPELINE).expectedBufferSize(8192).build()
    );
    private static final RenderPipeline LINE_PIPELINE = RenderPipelines.register(
        RenderPipeline.builder(RenderPipelines.POSITION_COLOR_SNIPPET)
            .withLocation(Identifier.of("client", "svetoch_lines"))
            .withVertexFormat(VertexFormats.POSITION_COLOR, DrawMode.DEBUG_LINES)
            .withCull(false)
            .withDepthTestFunction(DepthTestFunction.LEQUAL_DEPTH_TEST)
            .withDepthWrite(false)
            .withBlend(BlendFunction.TRANSLUCENT)
            .build()
    );
    private static final RenderLayer LINE_LAYER = RenderLayer.of(
        "svetoch_lines", RenderSetup.builder(LINE_PIPELINE).expectedBufferSize(8192).build()
    );
    private static final RenderPipeline GLOW_PIPELINE = RenderPipelines.register(
        RenderPipeline.builder(RenderPipelines.POSITION_TEX_COLOR_SNIPPET)
            .withLocation(Identifier.of("client", "svetoch_glow"))
            .withVertexFormat(VertexFormats.POSITION_TEXTURE_COLOR, DrawMode.QUADS)
            .withCull(false)
            .withDepthTestFunction(DepthTestFunction.LEQUAL_DEPTH_TEST)
            .withDepthWrite(false)
            .withBlend(BlendFunction.LIGHTNING)
            .build()
    );
    private static final RenderLayer GLOW_LAYER = RenderLayer.of(
        "svetoch_glow_big",
        RenderSetup.builder(GLOW_PIPELINE).texture("Sampler0", GLOW_TEXTURE).translucent().expectedBufferSize(4096).build()
    );

    public int getColor() {
        return switch (this.typeColor.getValue()) {
            case "Rainbow" -> ColorUtil.getGlobalRainbow(this.rainbowSpeed.getValue());
            case "Custom" -> this.tintColor.getValue();
            default -> ColorUtil.getClientColor1(1);
        };
    }

    @Override
    public void toggle() {
        super.toggle();
        this.cubes.clear();
    }

    @EventHandler
    public void onWorldLoad(WorldLoadEvent event) {
        this.cubes.clear();
    }

    @EventHandler
    public void onUpdate(MotionEvent event) {
        if (mc.player != null && mc.world != null) {
            int intValue = this.cubeCount.getValue().intValue();
            int i = Math.clamp((long)Math.ceilDiv(intValue, 60), 3, 9);
            int b = 24;

            for (int j = 0; j < i && this.cubes.size() < intValue; j++) {
                Vec3d pos = mc.player
                    .getEntityPos()
                    .add(MathUtil.randomValue((float)(-b), (float)b), 0.0, MathUtil.randomValue((float)(-b), (float)b));
                BlockPos topPosition = mc.world.getTopPosition(Type.MOTION_BLOCKING, BlockPos.ofFloored(pos));
                double x = topPosition.getX() + MathUtil.randomValue(-3.0F, 3.0F);
                double z = topPosition.getZ() + MathUtil.randomValue(-3.0F, 3.0F);
                double y = mc.player.getY() + MathUtil.randomValue(mc.player.getHeight(), (float)b);
                Vec3d pos2 = new Vec3d(x, y, z);

                while (!mc.world.isAir(BlockPos.ofFloored(pos2)) && pos2.y < mc.world.getTopYInclusive()) {
                    pos2 = pos2.add(0.0, 1.0, 0.0);
                }

                Vec3d vec = new Vec3d(
                    mc.player.getVelocity().x + MathUtil.randomValue(-0.6F, 0.6F),
                    MathUtil.randomValue(-0.01, 0.44),
                    mc.player.getVelocity().z + MathUtil.randomValue(-0.6F, 0.6F)
                );
                this.cubes.add(new Cube(pos2, vec));
            }
        }
    }

    @EventHandler
    public void onRender3D(EventRender3D event) {
        if (!this.cubes.isEmpty() && mc.player != null && mc.world != null) {
            long currentTimeMillis = System.currentTimeMillis();
            long nanoTime = System.nanoTime();
            float f = (float)Math.min((nanoTime - this.lastFrameNanos) / 1.0E9, 0.1) * 60.0F;
            this.lastFrameNanos = nanoTime;
            MatrixStack matrixStack = event.getMatrixStack();
            Vec3d cameraPos = mc.gameRenderer.getCamera().getCameraPos();
            Matrix4f positionMatrix = matrixStack.peek().getPositionMatrix();
            Quaternionf rotation = mc.gameRenderer.getCamera().getRotation();
            float f2 = (float)(currentTimeMillis % 9000L) / 9000.0F * 360.0F;
            float radians = (float)Math.toRadians(f2 * 0.5F);
            int color = this.getColor();
            int red = color >> 16 & 0xFF;
            int green = color >> 8 & 0xFF;
            int blue = color & 0xFF;
            float cubeSize = this.cubeSize.getValue();
            Immediate immediate = VertexConsumerProvider.immediate(this.bufferAllocator);
            this.visibleCubes.clear();
            Iterator<Cube> iterator = this.cubes.iterator();

            while (iterator.hasNext()) {
                Cube helper = iterator.next();
                helper.update(currentTimeMillis, f);
                if (helper.shouldRemove()) {
                    iterator.remove();
                } else {
                    double d;
                    double d2;
                    double d3;
                    if (!(helper.alphaValue <= 0.01F)
                        && !(
                            (d3 = helper.x - cameraPos.x) * d3 + (d2 = helper.y - cameraPos.y) * d2 + (d = helper.z - cameraPos.z) * d
                                > MAX_RENDER_DISTANCE_SQ
                        )) {
                        helper.cubeMatrix
                            .set(positionMatrix)
                            .translate((float)d3, (float)d2, (float)d)
                            .rotateY((float)Math.toRadians(f2 + helper.phase))
                            .rotateX(radians);
                        helper.glowMatrix.set(positionMatrix).translate((float)d3, (float)d2, (float)d).rotate(rotation);
                        this.visibleCubes.add(helper);
                    }
                }
            }

            if (!this.visibleCubes.isEmpty()) {
                VertexConsumer buffer = immediate.getBuffer(FILL_LAYER);

                for (Cube visibleCube : this.visibleCubes) {
                    int alpha = (int)(visibleCube.alphaValue * 0.2F * 255.0F);
                    if (alpha > 0) {
                        int[][] ints = CUBE_FACES;
                        int length = ints.length;

                        for (int i = 0; i < length; i++) {
                            int[] ints2;
                            for (int i2 : ints2 = ints[i]) {
                                float[] floats = CUBE_VERTICES[i2];
                                buffer.vertex(visibleCube.cubeMatrix, floats[0] * cubeSize, floats[1] * cubeSize, floats[2] * cubeSize)
                                    .color(red, green, blue, alpha);
                            }
                        }
                    }
                }

                buffer = immediate.getBuffer(LINE_LAYER);

                for (Cube helper3 : this.visibleCubes) {
                    int alpha2 = (int)(helper3.alphaValue * 255.0F);
                    if (alpha2 > 0) {
                        for (int[] ints3 : CUBE_EDGES) {
                            float[] floats2 = CUBE_VERTICES[ints3[0]];
                            float[] floats3 = CUBE_VERTICES[ints3[1]];
                            buffer.vertex(helper3.cubeMatrix, floats2[0] * cubeSize, floats2[1] * cubeSize, floats2[2] * cubeSize)
                                .color(red, green, blue, alpha2);
                            buffer.vertex(helper3.cubeMatrix, floats3[0] * cubeSize, floats3[1] * cubeSize, floats3[2] * cubeSize)
                                .color(red, green, blue, alpha2);
                        }
                    }
                }

                buffer = immediate.getBuffer(GLOW_LAYER);

                for (Cube helper4 : this.visibleCubes) {
                    addGlowQuad(buffer, helper4.glowMatrix, red, green, blue, (int)(80.0F * helper4.alphaValue), cubeSize * 6.0F);
                }

                immediate.draw();
            }
        }
    }

    private static void addGlowQuad(VertexConsumer vertexConsumer, Matrix4f matrix, int red, int green, int blue, int alpha, float x) {
        if (alpha > 0) {
            vertexConsumer.vertex(matrix, -x, -x, 0.0F)
                .color(red, green, blue, alpha)
                .texture(0.0F, 1.0F)
                .overlay(OverlayTexture.DEFAULT_UV)
                .light(15728880)
                .normal(0.0F, 0.0F, 1.0F);
            vertexConsumer.vertex(matrix, x, -x, 0.0F)
                .color(red, green, blue, alpha)
                .texture(1.0F, 1.0F)
                .overlay(OverlayTexture.DEFAULT_UV)
                .light(15728880)
                .normal(0.0F, 0.0F, 1.0F);
            vertexConsumer.vertex(matrix, x, x, 0.0F)
                .color(red, green, blue, alpha)
                .texture(1.0F, 0.0F)
                .overlay(OverlayTexture.DEFAULT_UV)
                .light(15728880)
                .normal(0.0F, 0.0F, 1.0F);
            vertexConsumer.vertex(matrix, -x, x, 0.0F)
                .color(red, green, blue, alpha)
                .texture(0.0F, 0.0F)
                .overlay(OverlayTexture.DEFAULT_UV)
                .light(15728880)
                .normal(0.0F, 0.0F, 1.0F);
        }
    }

    @Environment(EnvType.CLIENT)
    private static class Cube {
        private static final double SPEED_SCALE = 0.05;
        private static final double BOUNCE_DAMPING = 0.85;
        private static final double GRAVITY = 1.0E-4;
        double x;
        double y;
        double z;
        double motionX;
        double motionY;
        double motionZ;
        final long start;
        final float phase;
        boolean fadingOut;
        float alphaValue;
        final Animation alpha = new Animation();
        final Matrix4f cubeMatrix = new Matrix4f();
        final Matrix4f glowMatrix = new Matrix4f();

        Cube(Vec3d vec, Vec3d vec2) {
            this.start = System.currentTimeMillis();
            this.phase = (float)(Math.random() * 100.0);
            this.x = vec.x;
            this.y = vec.y;
            this.z = vec.z;
            this.motionX = vec2.x * 0.05;
            this.motionY = vec2.y * 0.05;
            this.motionZ = vec2.z * 0.05;
            this.alpha.set(0.0);
            this.alpha.animate(1.0, 0.5, Easings.LINEAR, true);
        }

        void update(long l, float f) {
            double x2 = this.x + this.motionX * f;
            double y2 = this.y + this.motionY * f;
            double z2 = this.z + this.motionZ * f;
            if (Math.floor(x2) == Math.floor(this.x) && Math.floor(y2) == Math.floor(this.y) && Math.floor(z2) == Math.floor(this.z)) {
                if (isSolidBlock(x2, y2, z2)) {
                    this.motionX = -this.motionX * 0.85;
                    this.motionY = -this.motionY * 0.85;
                    this.motionZ = -this.motionZ * 0.85;
                } else {
                    this.x = x2;
                    this.y = y2;
                    this.z = z2;
                }
            } else {
                if (isSolidBlock(x2, this.y, this.z)) {
                    this.motionX = -this.motionX * 0.85;
                } else {
                    this.x = x2;
                }

                if (isSolidBlock(this.x, y2, this.z)) {
                    this.motionY = -this.motionY * 0.85;
                } else {
                    this.y = y2;
                }

                if (isSolidBlock(this.x, this.y, z2)) {
                    this.motionZ = -this.motionZ * 0.85;
                } else {
                    this.z = z2;
                }
            }

            this.motionY -= GRAVITY * f;
            if (!this.fadingOut && l - this.start > LIFETIME_MS) {
                this.fadingOut = true;
                this.alpha.animate(0.0, 2.0, Easings.LINEAR, true);
            }

            this.alpha.update();
            this.alphaValue = this.alpha.get();
        }

        boolean shouldRemove() {
            return this.fadingOut && this.alphaValue <= 0.01F;
        }

        private static boolean isSolidBlock(double x2, double y2, double z2) {
            BlockPos pos = BlockPos.ofFloored(x2, y2, z2);
            return IMinecraft.mc.world.getBlockState(pos).isFullCube(IMinecraft.mc.world, pos);
        }
    }
}
