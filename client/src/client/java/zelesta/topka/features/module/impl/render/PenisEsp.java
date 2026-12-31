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
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;
import zelesta.engine.Client;
import zelesta.topka.features.module.api.Category;
import zelesta.topka.features.module.api.Module;
import zelesta.topka.features.module.api.ModuleInfo;
import zelesta.topka.features.module.api.settings.impl.BooleanSetting;
import zelesta.topka.features.module.api.settings.impl.ColorSetting;
import zelesta.topka.features.module.api.settings.impl.SliderSetting;
import zelesta.topka.features.module.impl.movement.Speed;
import zelesta.topka.other.manager.event_impl.EventRender3D;
import zelesta.topka.other.manager.events.orbit.EventHandler;
import zelesta.topka.other.utils.other.Instance;

@ModuleInfo(
    name = "PenisEsp",
    desc = "Custom player model",
    category = Category.RENDER
)
@Environment(EnvType.CLIENT)
public class PenisEsp extends Module {
    private static final int LENGTH_SEGMENTS = 24;
    private static final int SIDE_SEGMENTS = 20;
    private static final float[] PROFILE_POSITIONS = new float[]{0.0F, 0.45F, 0.72F, 0.8F, 0.86F, 0.92F, 1.0F};
    private static final float[] PROFILE_RADII = new float[]{1.0F, 0.9F, 0.82F, 0.88F, 1.13F, 0.9F, 0.0F};
    private static final float FLOAT_NEG_0_35 = -0.35F;
    private static final float LIGHT_Y = 0.82F;
    private static final float LIGHT_Z = 0.45F;
    private static final float DIFFUSE_STRENGTH = 0.55F;
    private static final float FILL_LIGHT_Y = 0.12F;
    private static final float FLOAT_NEG_0_55 = -0.55F;
    private final BooleanSetting showSelf = new BooleanSetting(this, "Show self", false);
    private final BooleanSetting friends = new BooleanSetting(this, "Friends", true);
    private final BooleanSetting throughWalls = new BooleanSetting(this, "Through walls", false);
    private final SliderSetting ownLength = new SliderSetting(this, "Own length", 0.9F, 0.2F, 2.0F, 0.05F);
    private final SliderSetting friendsLength = new SliderSetting(this, "Friends length", 1.4F, 0.2F, 2.0F, 0.05F);
    private final SliderSetting enemiesLength = new SliderSetting(this, "Enemies length", 0.5F, 0.2F, 2.0F, 0.05F);
    private final SliderSetting girth = new SliderSetting(this, "Girth", 0.11F, 0.05F, 0.22F, 0.005F);
    private final SliderSetting balls = new SliderSetting(this, "Balls", 0.115F, 0.05F, 0.2F, 0.005F);
    private final SliderSetting angle = new SliderSetting(this, "Angle", 10.0F, -60.0F, 40.0F, 1.0F);
    private final SliderSetting droop = new SliderSetting(this, "Droop", 55.0F, 0.0F, 90.0F, 1.0F);
    private final SliderSetting sway = new SliderSetting(this, "Sway", 6.0F, 0.0F, 20.0F, 0.5F);
    private final SliderSetting detail = new SliderSetting(this, "Detail", 10.0F, 6.0F, 16.0F, 1.0F);
    private final SliderSetting opacity = new SliderSetting(this, "Opacity", 100.0F, 30.0F, 100.0F, 1.0F);
    private final SliderSetting range = new SliderSetting(this, "Range", 64.0F, 16.0F, 128.0F, 1.0F);
    private final ColorSetting shaftColor = new ColorSetting(this, "Shaft color", -2053015);
    private final ColorSetting tipColor = new ColorSetting(this, "Tip color", -1021302);
    private static final RenderPipeline DEPTH_PIPELINE = RenderPipelines.register(
        RenderPipeline.builder(RenderPipelines.POSITION_COLOR_SNIPPET)
            .withLocation(Identifier.of("client", "penisesp"))
            .withVertexFormat(VertexFormats.POSITION_COLOR, DrawMode.TRIANGLES)
            .withCull(false)
            .withDepthTestFunction(DepthTestFunction.LEQUAL_DEPTH_TEST)
            .withDepthWrite(true)
            .withBlend(BlendFunction.TRANSLUCENT)
            .build()
    );
    private static final RenderPipeline SEE_THROUGH_PIPELINE = RenderPipelines.register(
        RenderPipeline.builder(RenderPipelines.POSITION_COLOR_SNIPPET)
            .withLocation(Identifier.of("client", "penisesp_seethrough"))
            .withVertexFormat(VertexFormats.POSITION_COLOR, DrawMode.TRIANGLES)
            .withCull(false)
            .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
            .withDepthWrite(false)
            .withBlend(BlendFunction.TRANSLUCENT)
            .build()
    );
    private static final RenderLayer DEPTH_LAYER = RenderLayer.of(
        "penisesp", RenderSetup.builder(DEPTH_PIPELINE).expectedBufferSize(1048576).build()
    );
    private static final RenderLayer SEE_THROUGH_LAYER = RenderLayer.of(
        "penisesp_seethrough", RenderSetup.builder(SEE_THROUGH_PIPELINE).expectedBufferSize(1048576).build()
    );
    private final BufferAllocator bufferAllocator = new BufferAllocator(1048576);
    private final float[] ringXs = new float[24];
    private final float[] ringYs = new float[24];
    private final float[] ringZs = new float[24];
    private final float[] sideXs = new float[24];
    private final float[] sideZs = new float[24];
    private final float[] upXs = new float[24];
    private final float[] upYs = new float[24];
    private final float[] upZs = new float[24];
    private final float[] ringRadii = new float[24];
    private final int[] ringColors = new int[24];
    private final float[] segmentCosines = new float[20];
    private final float[] segmentSines = new float[20];

    public static PenisEsp get() {
        return Instance.get(PenisEsp.class);
    }

    @EventHandler
    public void onRender(EventRender3D event) {
        if (mc.player != null && mc.world != null) {
            int i = Math.min(20, Math.max(6, this.detail.getValue().intValue()));
            int i2 = Math.min(24, i + 4);
            float tickDelta = event.getTickDelta();
            long currentTimeMillis = System.currentTimeMillis();
            int i3 = (int)(this.opacity.getValue() * 2.55F);

            for (int j = 0; j < i; j++) {
                float value = (float)((Math.PI * 2) * j / i);
                this.segmentCosines[j] = MathHelper.cos(value);
                this.segmentSines[j] = MathHelper.sin(value);
            }

            Matrix4f positionMatrix = event.getMatrixStack().peek().getPositionMatrix();
            Vec3d cameraPos = mc.gameRenderer.getCamera().getCameraPos();
            Immediate immediate = VertexConsumerProvider.immediate(this.bufferAllocator);
            VertexConsumer buffer = immediate.getBuffer(this.throughWalls.getValue() ? SEE_THROUGH_LAYER : DEPTH_LAYER);

            for (PlayerEntity player : mc.world.getPlayers()) {
                if (player.isAlive() && !player.isInvisible() && (player != mc.player || this.showSelf.getValue())) {
                    boolean flag = player != mc.player && Client.get().friendManager().isFriend(player.getNameForScoreboard());
                    if (!flag || this.friends.getValue()) {
                        float f = (float)(MathHelper.lerp((double)tickDelta, player.lastRenderX, player.getX()) - cameraPos.x);
                        float f2 = (float)(
                            Speed.tpAuraRenderY(player, MathHelper.lerp((double)tickDelta, player.lastRenderY, player.getY())) - cameraPos.y
                        );
                        float f3 = (float)(MathHelper.lerp((double)tickDelta, player.lastRenderZ, player.getZ()) - cameraPos.z);
                        float range = this.range.getValue();
                        if (!(f * f + f2 * f2 + f3 * f3 > range * range)) {
                            this.drawPlayerModel(buffer, positionMatrix, player, f, f2, f3, tickDelta, currentTimeMillis, i2, i, i3, flag);
                        }
                    }
                }
            }

            immediate.draw();
        }
    }

    private void drawPlayerModel(
        VertexConsumer vertexConsumer,
        Matrix4f matrix4f,
        PlayerEntity player,
        float f,
        float f2,
        float f3,
        float delta,
        long l,
        int i,
        int i2,
        int alpha,
        boolean flag
    ) {
        float f4 = (player == mc.player ? this.ownLength : (flag ? this.friendsLength : this.enemiesLength)).getValue();
        float girth = this.girth.getValue();
        float balls = this.balls.getValue();
        float radians = (float)Math.toRadians(MathHelper.lerpAngleDegrees(delta, player.lastBodyYaw, player.bodyYaw));
        float f7 = -MathHelper.sin(radians);
        float f8 = MathHelper.cos(radians);
        float f9 = -f8;
        float f10 = f + f7 * 0.06F;
        float f11 = f2 + player.getHeight() * 0.46F - (player.isSneaking() ? 0.18F : 0.0F);
        float f12 = f3 + f8 * 0.06F;
        float f13 = balls * 1.25F;
        float f14 = balls * 0.45F;
        float f15 = balls * 0.55F;
        int shaftColor = this.shaftColor.getValue();
        this.drawSphere(
            vertexConsumer,
            matrix4f,
            f10 - f9 * f13 + f7 * f14,
            f11 - f15,
            f12 - f7 * f13 + f8 * f14,
            balls,
            i2,
            shaftColor,
            alpha
        );
        this.drawSphere(
            vertexConsumer,
            matrix4f,
            f10 + f9 * f13 + f7 * f14,
            f11 - f15,
            f12 + f7 * f13 + f8 * f14,
            balls,
            i2,
            shaftColor,
            alpha
        );
        float f16 = f4 / (i - 1);
        float f17 = player.getId() * 1.7F;
        float f18 = MathHelper.sin((float)l * 0.0016F + f17);
        float f19 = f10 + f7 * balls * 0.35F;
        float f20 = f11 + balls * 0.5F;
        float f21 = f12 + f8 * balls * 0.35F;
        float f22 = f9;
        float f23 = f7;

        for (int j = 0; j < i; j++) {
            float f24 = (float)j / (i - 1);
            float value = radians + (float)Math.toRadians(this.sway.getValue() * f18 * 0.6F) * f24;
            float value2 = (float)Math.toRadians(this.angle.getValue() - this.droop.getValue() * (float)Math.pow(f24, 1.25))
                + (float)Math.toRadians(this.sway.getValue() * 0.35F) * f18 * f24;
            float f25 = -MathHelper.sin(value) * MathHelper.cos(value2);
            float f26 = MathHelper.sin(value2);
            float f27 = MathHelper.cos(value) * MathHelper.cos(value2);
            this.ringXs[j] = f19;
            this.ringYs[j] = f20;
            this.ringZs[j] = f21;
            float f28 = -f25;
            float f29 = (float)Math.sqrt(f27 * f27 + f28 * f28);
            if (f29 > 0.02F) {
                f22 = f27 / f29;
                f23 = f28 / f29;
            }

            this.sideXs[j] = f22;
            this.sideZs[j] = f23;
            this.upXs[j] = f26 * f23;
            this.upYs[j] = f27 * f22 - f25 * f23;
            this.upZs[j] = -f26 * f22;
            this.ringRadii[j] = girth * profileRadius(f24);
            this.ringColors[j] = lerpColor(shaftColor, this.tipColor.getValue(), smoothstep(0.5F, 0.95F, f24));
            f19 += f25 * f16;
            f20 += f26 * f16;
            f21 += f27 * f16;
        }

        for (int k = 0; k < i - 1; k++) {
            for (int m = 0; m < i2; m++) {
                int i5 = (m + 1) % i2;
                this.addShaftVertex(vertexConsumer, matrix4f, k, m, alpha);
                this.addShaftVertex(vertexConsumer, matrix4f, k + 1, m, alpha);
                this.addShaftVertex(vertexConsumer, matrix4f, k + 1, i5, alpha);
                this.addShaftVertex(vertexConsumer, matrix4f, k, m, alpha);
                this.addShaftVertex(vertexConsumer, matrix4f, k + 1, i5, alpha);
                this.addShaftVertex(vertexConsumer, matrix4f, k, i5, alpha);
            }
        }
    }

    private void addShaftVertex(VertexConsumer vertexConsumer, Matrix4f matrix4f, int i, int i2, int alpha) {
        float f = this.segmentCosines[i2];
        float f2 = this.segmentSines[i2];
        float f3 = this.sideXs[i] * f + this.upXs[i] * f2;
        float f4 = this.upYs[i] * f2;
        float f5 = this.sideZs[i] * f + this.upZs[i] * f2;
        float f6 = this.ringRadii[i];
        this.addShadedVertex(
            vertexConsumer,
            matrix4f,
            this.ringXs[i] + f3 * f6,
            this.ringYs[i] + f4 * f6,
            this.ringZs[i] + f5 * f6,
            this.ringColors[i],
            f3,
            f4,
            f5,
            alpha
        );
    }

    private void drawSphere(
        VertexConsumer vertexConsumer, Matrix4f matrix4f, float f, float f2, float f3, float f4, int i, int i2, int alpha
    ) {
        int i4 = Math.max(4, i / 2);

        for (int j = 0; j < i4; j++) {
            float value = (float) Math.PI * j / i4;
            float value2 = (float) Math.PI * (j + 1) / i4;
            float f5 = MathHelper.sin(value);
            float f6 = MathHelper.sin(value2);

            for (int k = 0; k < i; k++) {
                int i5 = (k + 1) % i;
                if (j == 0) {
                    this.addSphereVertex(vertexConsumer, matrix4f, f, f2, f3, f4, f6, value2, i5, i2, alpha);
                    this.addSphereVertex(vertexConsumer, matrix4f, f, f2, f3, f4, f6, value2, k, i2, alpha);
                    this.addShadedVertex(vertexConsumer, matrix4f, f, f2 + f4, f3, i2, 0.0F, 1.0F, 0.0F, alpha);
                } else if (j == i4 - 1) {
                    this.addSphereVertex(vertexConsumer, matrix4f, f, f2, f3, f4, f5, value, k, i2, alpha);
                    this.addSphereVertex(vertexConsumer, matrix4f, f, f2, f3, f4, f5, value, i5, i2, alpha);
                    this.addShadedVertex(vertexConsumer, matrix4f, f, f2 - f4, f3, i2, 0.0F, -1.0F, 0.0F, alpha);
                } else {
                    this.addSphereVertex(vertexConsumer, matrix4f, f, f2, f3, f4, f5, value, k, i2, alpha);
                    this.addSphereVertex(vertexConsumer, matrix4f, f, f2, f3, f4, f5, value, i5, i2, alpha);
                    this.addSphereVertex(vertexConsumer, matrix4f, f, f2, f3, f4, f6, value2, i5, i2, alpha);
                    this.addSphereVertex(vertexConsumer, matrix4f, f, f2, f3, f4, f5, value, k, i2, alpha);
                    this.addSphereVertex(vertexConsumer, matrix4f, f, f2, f3, f4, f6, value2, i5, i2, alpha);
                    this.addSphereVertex(vertexConsumer, matrix4f, f, f2, f3, f4, f6, value2, k, i2, alpha);
                }
            }
        }
    }

    private void addSphereVertex(
        VertexConsumer vertexConsumer,
        Matrix4f matrix4f,
        float f,
        float f2,
        float f3,
        float f4,
        float f5,
        float value,
        int i,
        int i2,
        int alpha
    ) {
        float f6 = this.segmentCosines[i] * f5;
        float f7 = MathHelper.cos(value);
        float f8 = this.segmentSines[i] * f5;
        this.addShadedVertex(vertexConsumer, matrix4f, f + f6 * f4, f2 + f7 * f4, f3 + f8 * f4, i2, f6, f7, f8, alpha);
    }

    private void addShadedVertex(
        VertexConsumer vertexConsumer, Matrix4f matrix, float x, float y, float z, int i, float f, float f2, float f3, int alpha
    ) {
        float f4 = 0.4F
            + 0.55F * Math.max(0.0F, f * -0.35F + f2 * 0.82F + f3 * 0.45F)
            + 0.2F * Math.max(0.0F, f * 0.55F + f2 * FILL_LIGHT_Y + f3 * -0.55F);
        if (f4 > 1.0F) {
            f4 = 1.0F;
        }

        vertexConsumer.vertex(matrix, x, y, z)
            .color((int)((i >> 16 & 0xFF) * f4), (int)((i >> 8 & 0xFF) * f4), (int)((i & 0xFF) * f4), alpha);
    }

    private static float profileRadius(float f) {
        int i = 1;

        while (i < PROFILE_POSITIONS.length - 1 && PROFILE_POSITIONS[i] < f) {
            i++;
        }

        float f2 = PROFILE_POSITIONS[i] - PROFILE_POSITIONS[i - 1];
        float f3 = f2 <= 0.0F ? 1.0F : (f - PROFILE_POSITIONS[i - 1]) / f2;
        float f4 = f3 * f3 * (3.0F - 2.0F * f3);
        return PROFILE_RADII[i - 1] + (PROFILE_RADII[i] - PROFILE_RADII[i - 1]) * f4;
    }

    private static int lerpColor(int i, int i2, float f) {
        int i3 = (int)((i >> 16 & 0xFF) + ((i2 >> 16 & 0xFF) - (i >> 16 & 0xFF)) * f);
        int i4 = (int)((i >> 8 & 0xFF) + ((i2 >> 8 & 0xFF) - (i >> 8 & 0xFF)) * f);
        int i5 = (int)((i & 0xFF) + ((i2 & 0xFF) - (i & 0xFF)) * f);
        return 0xFF000000 | i3 << 16 | i4 << 8 | i5;
    }

    private static float smoothstep(float f, float f2, float f3) {
        float f4 = MathHelper.clamp((f3 - f) / (f2 - f), 0.0F, 1.0F);
        return f4 * f4 * (3.0F - 2.0F * f4);
    }
}
