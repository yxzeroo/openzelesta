package zelesta.topka.features.module.impl.render;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.gl.Framebuffer;
import net.minecraft.client.render.Camera;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;
import org.joml.Vector4f;
import zelesta.topka.features.module.api.Category;
import zelesta.topka.features.module.api.Module;
import zelesta.topka.features.module.api.ModuleInfo;
import zelesta.topka.features.module.api.settings.impl.BooleanSetting;
import zelesta.topka.features.module.api.settings.impl.SliderSetting;
import zelesta.topka.other.manager.event_impl.EventRender3D;
import zelesta.topka.other.manager.event_impl.WorldLoadEvent;
import zelesta.topka.other.manager.events.orbit.EventHandler;
import zelesta.topka.other.utils.colors.ColorChoice;
import zelesta.topka.other.utils.colors.ColorUtil;
import zelesta.topka.other.utils.other.Instance;
import zelesta.topka.other.utils.render.GlassVaporRenderer;
import zelesta.topka.other.utils.render.RenderUtil;

@ModuleInfo(
    name = "Glass Vapor",
    category = Category.RENDER,
    desc = "Vapor movement trail"
)
@Environment(EnvType.CLIENT)
public class GlassVapor extends Module {
    private static final int MAX_DROPLETS = 240;
    private static final float NEAR_PLANE = 0.05F;
    private static final float BOUNDS_SCALE = 1.85F;
    public final SliderSetting density = new SliderSetting(this, "Density", 5.0F, 1.0F, 12.0F, 1.0F);
    public final SliderSetting spawnRate = new SliderSetting(this, "Drops per second", 14.0F, 4.0F, 30.0F, 1.0F);
    public final BooleanSetting onJumps = new BooleanSetting(this, "On jumps", true);
    public final SliderSetting blobSize = new SliderSetting(this, "Size", 0.3F, 0.15F, 0.55F, 0.01F);
    public final SliderSetting riseHeight = new SliderSetting(this, "Rise height", 1.6F, 0.6F, 3.0F, 0.1F);
    public final SliderSetting lifetime = new SliderSetting(this, "Lifetime", 1600.0F, 900.0F, 3000.0F, 50.0F);
    public final SliderSetting distort = new SliderSetting(this, "Distortion", 1.0F, 0.2F, 3.0F, 0.1F);
    public final SliderSetting ripple = new SliderSetting(this, "Ripple", 1.0F, 0.0F, 3.0F, 0.1F);
    public final SliderSetting rim = new SliderSetting(this, "Rim", 0.7F, 0.0F, 1.5F, 0.05F);
    public final SliderSetting chroma = new SliderSetting(this, "Chroma", 0.35F, 0.0F, 1.0F, 0.05F);
    public final SliderSetting tintStrength = new SliderSetting(this, "Tint strength", 45.0F, 0.0F, 100.0F, 1.0F);
    public final ColorChoice tint = new ColorChoice(this, "Tint mode", "Tint", -6234881).defaultTo("Custom");
    private final List<Droplet> droplets = new ArrayList<>();
    private final float[] uniformValues = new float[3856];
    private final Matrix4f viewProjection = new Matrix4f();
    private final Vector4f clipPosition = new Vector4f();
    private final Vector4f clipDirection = new Vector4f();
    private final GlassVaporRenderer glassVaporRenderer = new GlassVaporRenderer();
    private Vec3d lastPos;
    private Vec3d lastSpawnPos;
    private long nextSpawnMs;
    private long spawnCounter;
    private float screenX;
    private float screenY;
    private float screenDepth;
    private float axisScreenY;

    public static GlassVapor get() {
        return Instance.get(GlassVapor.class);
    }

    @Override
    public void onEnable() {
        this.droplets.clear();
        this.lastPos = mc.player == null ? null : new Vec3d(mc.player.getX(), mc.player.getY(), mc.player.getZ());
        this.lastSpawnPos = null;
        this.nextSpawnMs = 0L;
        this.spawnCounter = 0L;
        this.glassVaporRenderer.reset();
    }

    @Override
    public void onDisable() {
        this.droplets.clear();
        this.lastPos = null;
        this.lastSpawnPos = null;
        this.glassVaporRenderer.close();
    }

    @EventHandler
    public void onWorldLoad(WorldLoadEvent event) {
        this.droplets.clear();
        this.lastPos = null;
        this.lastSpawnPos = null;
        this.nextSpawnMs = 0L;
        this.spawnCounter = 0L;
        this.glassVaporRenderer.reset();
    }

    @EventHandler
    public void onRender3D(EventRender3D event) {
        if (mc.player != null && mc.world != null) {
            long currentTimeMillis = System.currentTimeMillis();
            float tickDelta = event.getTickDelta();
            Vec3d lerpedPos = mc.player.getLerpedPos(tickDelta);
            Vec3d vec3d = this.lastPos;
            boolean flag = false;
            if (vec3d != null) {
                double d = lerpedPos.x - vec3d.x;
                double d2 = lerpedPos.y - vec3d.y;
                double d3 = lerpedPos.z - vec3d.z;
                double d4 = d * d + d3 * d3;
                boolean flag2 = mc.player.isOnGround() && d4 > 1.0E-6;
                boolean flag3 = this.onJumps.getValue() && !mc.player.isOnGround() && (d4 > 1.0E-6 || Math.abs(d2) > 1.0E-4);
                flag = flag2 || flag3;
            }

            this.spawnDroplet(lerpedPos, flag, currentTimeMillis);
            this.lastPos = lerpedPos;
            this.droplets.removeIf(helper -> (float)(currentTimeMillis - helper.spawnMs) >= helper.delayMs + helper.burstMs + helper.riseMs);
            this.renderDroplets(event, currentTimeMillis);
        } else {
            this.droplets.clear();
            this.lastPos = null;
            this.lastSpawnPos = null;
        }
    }

    private void spawnDroplet(Vec3d lastSpawnPos, boolean flag, long spawnMs) {
        if (flag) {
            float f = MathHelper.clamp(1.5F / Math.max(1.0F, this.density.getValue()), 0.1F, 1.5F);
            if (this.lastSpawnPos == null || !(this.lastSpawnPos.squaredDistanceTo(lastSpawnPos) < f * f)) {
                this.lastSpawnPos = lastSpawnPos;
                long l = this.spawnCounter++;
                long l2 = (long)(1000.0F / Math.max(1.0F, this.spawnRate.getValue()));
                if (spawnMs >= this.nextSpawnMs) {
                    this.nextSpawnMs = spawnMs + (long)((float)l2 * (0.8F + 0.4F * hashUnit(l + 11L)));
                    Droplet helper = new Droplet();
                    helper.x = lastSpawnPos.x + (hashUnit(l) - 0.5F) * 0.35F;
                    helper.y = lastSpawnPos.y + 0.02;
                    helper.z = lastSpawnPos.z + (hashUnit(l + 1L) - 0.5F) * 0.35F;
                    helper.spawnMs = spawnMs;
                    helper.delayMs = 0.0F;
                    helper.burstMs = 120.0F * (0.8F + 0.4F * hashUnit(l + 3L));
                    helper.riseMs = this.lifetime.getValue() * (0.85F + 0.3F * hashUnit(l + 4L));
                    helper.dropR = this.blobSize.getValue() * (0.75F + 0.5F * hashUnit(l + 6L));
                    helper.colorIndex = (int)(l * 30L % 360L);
                    helper.riseMul = 0.85F + hashUnit(l + 7L) * 0.35F;
                    helper.wobAmp = 0.1F + hashUnit(l + 8L) * 0.12F;
                    helper.wobSpeed = 1.6F + hashUnit(l + 9L) * 1.8F;
                    helper.phase = hashUnit(l + 10L) * (float) (Math.PI * 2);
                    this.droplets.add(helper);

                    while (this.droplets.size() > 240) {
                        this.droplets.remove(0);
                    }
                }
            }
        }
    }

    private void renderDroplets(EventRender3D event, long l) {
        if (!this.droplets.isEmpty() && mc.getFramebuffer() != null) {
            Framebuffer framebuffer = mc.getFramebuffer();
            Camera camera = mc.gameRenderer.getCamera();
            Vec3d cameraPos = camera.getCameraPos();
            float f = Math.max(192.0F, (mc.options.getViewDistance().getValue() + 1) * 16.0F);
            float riseHeight = this.riseHeight.getValue();
            Arrays.fill(this.uniformValues, 0.0F);
            this.viewProjection.set(RenderUtil.Matrices.lastProjMat).mul(event.getMatrixStack().peek().getPositionMatrix());
            int i = 0;

            for (int j = this.droplets.size() - 1; j >= 0 && i < 240; j--) {
                Droplet helper = this.droplets.get(j);
                float f3 = (float)(l - helper.spawnMs);
                if (!(f3 < helper.delayMs)) {
                    float f4;
                    float f5;
                    float f6;
                    float f7;
                    float f8;
                    if (f3 < helper.delayMs + helper.burstMs) {
                        float f9 = smoothstep((f3 - helper.delayMs) / helper.burstMs);
                        f4 = helper.dropR * f9;
                        f5 = f4 * (0.55F + 0.3F * f9);
                        f6 = f5 * 0.55F;
                        f7 = smoothstep(Math.min(f9 * 2.0F, 1.0F));
                        f8 = 0.15F * f9;
                    } else {
                        float f10 = (f3 - helper.delayMs - helper.burstMs) / helper.riseMs;
                        f4 = helper.dropR * (1.0F - 0.45F * f10);
                        float f11 = (float)Math.sin(Math.PI * smoothstep(Math.min(f10 * 1.2F, 1.0F)));
                        f5 = f4 * (0.85F + 1.15F * f11);
                        f6 = helper.dropR * 0.85F * 0.55F + riseHeight * helper.riseMul * (float)Math.pow(f10, 1.3);
                        f7 = 1.0F - smoothstep(MathHelper.clamp((f10 - 0.72F) / 0.28F, 0.0F, 1.0F));
                        f8 = 0.15F + 0.85F * f10;
                    }

                    if (!(f7 <= 0.01F) && !(f4 <= 0.01F)) {
                        float f12 = (float)l * 0.001F;
                        float f13 = (float)(Math.sin(f12 * helper.wobSpeed + helper.phase) * helper.wobAmp * f8);
                        float f14 = (float)(Math.cos(f12 * helper.wobSpeed * 0.83F + helper.phase * 1.7F) * helper.wobAmp * f8);
                        float f15 = f4 * BOUNDS_SCALE;
                        float f16 = f5 * BOUNDS_SCALE;
                        i = this.packDroplet(
                            i,
                            cameraPos,
                            helper.x + f13,
                            helper.y + f6,
                            helper.z + f14,
                            f15,
                            f16,
                            f15,
                            f7,
                            Math.max(f15, f16) * 0.55F,
                            helper.colorIndex,
                            helper.phase,
                            0.1F,
                            1.0F,
                            f
                        );
                    }
                }
            }

            if (i != 0) {
                this.uniformValues[0] = i;
                this.uniformValues[1] = (float)framebuffer.textureWidth / Math.max(1, framebuffer.textureHeight);
                this.uniformValues[2] = (float)(l % 100000L) / 1000.0F;
                this.uniformValues[3] = 0.016F * this.distort.getValue();
                this.uniformValues[4] = this.rim.getValue();
                this.uniformValues[5] = MathHelper.clamp(this.tintStrength.getValue() / 100.0F, 0.0F, 1.0F);
                this.uniformValues[6] = 0.008F * this.ripple.getValue();
                this.uniformValues[7] = 1.0F;
                this.uniformValues[8] = 0.05F;
                this.uniformValues[9] = f;
                this.uniformValues[10] = this.chroma.getValue() * 0.6F;
                this.uniformValues[11] = 0.0F;
                this.glassVaporRenderer.apply(framebuffer, this.uniformValues);
            }
        }
    }

    private int packDroplet(
        int i,
        Vec3d vec,
        double d,
        double d2,
        double d3,
        float f,
        float f2,
        float f3,
        float f4,
        float f5,
        int i2,
        float f6,
        float f7,
        float f8,
        float f9
    ) {
        float f10 = (float)(d - vec.x);
        float f11 = (float)(d2 - vec.y);
        float f12 = (float)(d3 - vec.z);
        float f13 = f4 * cameraFade(f10, f11, f12, f5);
        if (!(f13 <= 0.01F) && this.projectToScreen(f10, f11, f12, f9)) {
            float screenX = this.screenX;
            float screenY = this.screenY;
            float screenDepth = this.screenDepth;
            float f17 = this.projectAxis(f, 0.0F, 0.0F);
            float axisScreenY = this.axisScreenY;
            float f19 = this.projectAxis(0.0F, f2, 0.0F);
            float axisScreenY2 = this.axisScreenY;
            float f21 = this.projectAxis(0.0F, 0.0F, f3);
            float axisScreenY3 = this.axisScreenY;
            float f23 = f17 * f17 + f19 * f19 + f21 * f21;
            float f24 = f17 * axisScreenY + f19 * axisScreenY2 + f21 * axisScreenY3;
            float f25 = axisScreenY * axisScreenY + axisScreenY2 * axisScreenY2 + axisScreenY3 * axisScreenY3;
            float f26 = 0.5F * (f23 + f25);
            float f27 = (float)Math.sqrt(0.25F * (f23 - f25) * (f23 - f25) + f24 * f24);
            float f28 = f26 + f27;
            float f29 = Math.max(f26 - f27, 1.0E-12F);
            float f30 = (float)Math.sqrt(f28);
            float f31 = (float)Math.sqrt(f29);
            if (!(f30 < 1.0E-5F) && !(f31 < 1.0E-5F)) {
                f13 *= sizeFade(f30, f31);
                if (!(f13 <= 0.01F) && isOnScreen(screenX, screenY, f30, f31)) {
                    float f32;
                    float f33;
                    if (Math.abs(f24) > 1.0E-10F) {
                        f32 = f24;
                        f33 = f28 - f23;
                    } else if (f23 >= f25) {
                        f32 = 1.0F;
                        f33 = 0.0F;
                    } else {
                        f32 = 0.0F;
                        f33 = 1.0F;
                    }

                    float f34 = (float)Math.sqrt(f32 * f32 + f33 * f33);
                    if (f34 < 1.0E-12F) {
                        f32 = 1.0F;
                        f33 = 0.0F;
                        f34 = 1.0F;
                    }

                    f32 /= f34;
                    f33 /= f34;
                    int i3 = 16 + i * 16;
                    this.uniformValues[i3] = screenX;
                    this.uniformValues[i3 + 1] = screenY;
                    this.uniformValues[i3 + 2] = screenDepth;
                    this.uniformValues[i3 + 3] = f13;
                    this.uniformValues[i3 + 4] = f32 * f30;
                    this.uniformValues[i3 + 5] = f33 * f30;
                    this.uniformValues[i3 + 6] = -f33 * f31;
                    this.uniformValues[i3 + 7] = f32 * f31;
                    this.uniformValues[i3 + 8] = 0.0F;
                    this.uniformValues[i3 + 9] = f6;
                    this.uniformValues[i3 + 10] = f7;
                    this.uniformValues[i3 + 11] = f8;
                    int clientColor = ColorUtil.getClientColor1(i2);
                    int i4 = ColorUtil.interpolateColor(clientColor, this.tint.get(), 0.35F);
                    this.uniformValues[i3 + 12] = (i4 >> 16 & 0xFF) / 255.0F;
                    this.uniformValues[i3 + 13] = (i4 >> 8 & 0xFF) / 255.0F;
                    this.uniformValues[i3 + 14] = (i4 & 0xFF) / 255.0F;
                    return i + 1;
                } else {
                    return i;
                }
            } else {
                return i;
            }
        } else {
            return i;
        }
    }

    private boolean projectToScreen(float f, float f2, float f3, float f4) {
        this.clipPosition.set(f, f2, f3, 1.0F);
        this.viewProjection.transform(this.clipPosition);
        if (this.clipPosition.w <= 0.05F) {
            return false;
        } else {
            float f5 = 1.0F / this.clipPosition.w;
            this.screenX = this.clipPosition.x * f5 * 0.5F + 0.5F;
            this.screenY = this.clipPosition.y * f5 * 0.5F + 0.5F;
            this.screenDepth = linearizeDepth(this.clipPosition.z * f5 * 0.5F + 0.5F, 0.05F, f4);
            return true;
        }
    }

    private float projectAxis(float f, float f2, float f3) {
        this.clipDirection.set(f, f2, f3, 0.0F);
        this.viewProjection.transform(this.clipDirection);
        float f4 = 1.0F / (this.clipPosition.w * this.clipPosition.w);
        float f5 = 0.5F * (this.clipDirection.x * this.clipPosition.w - this.clipPosition.x * this.clipDirection.w) * f4;
        this.axisScreenY = 0.5F * (this.clipDirection.y * this.clipPosition.w - this.clipPosition.y * this.clipDirection.w) * f4;
        return f5;
    }

    private static boolean isOnScreen(float f, float f2, float f3, float f4) {
        float f5 = (f3 + f4) * 1.5F + 0.05F;
        return f >= -f5 && f <= 1.0F + f5 && f2 >= -f5 && f2 <= 1.0F + f5;
    }

    private static float cameraFade(float f, float f2, float f3, float f4) {
        float f5 = (float)Math.sqrt(f * f + f2 * f2 + f3 * f3) - f4;
        return smoothstep(MathHelper.clamp((f5 - 0.6F) / 0.75F, 0.0F, 1.0F));
    }

    private static float sizeFade(float f, float f2) {
        float f3 = Math.max(f, f2);
        return 1.0F - smoothstep(MathHelper.clamp((f3 - 0.5F) / 0.35F, 0.0F, 1.0F));
    }

    private static float linearizeDepth(float f, float f2, float f3) {
        float f4 = f * 2.0F - 1.0F;
        return 2.0F * f2 * f3 / (f3 + f2 - f4 * (f3 - f2));
    }

    private static float smoothstep(float value) {
        value = MathHelper.clamp(value, 0.0F, 1.0F);
        return value * value * (3.0F - 2.0F * value);
    }

    private static float hashUnit(long l) {
        long l2 = (l ^ l >>> 33) * -336448155523654707L;
        l2 ^= l2 >>> 33;
        return (float)(l2 >>> 8 & 16777215L) / 1.6777216E7F;
    }

    @Environment(EnvType.CLIENT)
    private static final class Droplet {
        double x;
        double y;
        double z;
        long spawnMs;
        float delayMs;
        float burstMs;
        float riseMs;
        float dropR;
        int colorIndex;
        float riseMul;
        float wobAmp;
        float wobSpeed;
        float phase;
    }
}
