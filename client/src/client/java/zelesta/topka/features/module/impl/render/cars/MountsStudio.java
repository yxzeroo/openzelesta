package zelesta.topka.features.module.impl.render.cars;

import com.mojang.blaze3d.systems.CommandEncoder;
import com.mojang.blaze3d.systems.GpuDevice;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.AddressMode;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.textures.GpuTexture;
import com.mojang.blaze3d.textures.GpuTextureView;
import com.mojang.blaze3d.textures.TextureFormat;
import java.nio.ByteBuffer;
import java.util.Arrays;
import java.util.OptionalDouble;
import java.util.Random;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.block.BlockState;
import net.minecraft.block.MapColor;
import net.minecraft.client.gl.GpuSampler;
import net.minecraft.client.texture.NativeImage.Format;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.util.math.BlockPos.Mutable;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.LightType;
import org.lwjgl.system.MemoryUtil;

@Environment(EnvType.CLIENT)
public final class MountsStudio {
    private static final int FACE_SIZE = 32;
    private static final int FACE_COUNT = 6;
    private static final int TEXEL_COUNT = 6144;
    private static final int[] TRACE_ORDER = shuffledTexelOrder();
    private static final float[][] TEXEL_DIRECTIONS = cubemapDirections();
    private static final float TRACE_DISTANCE = 42.0F;
    private final int[][] faceColors = new int[6][1024];
    private final Rays rays = new Rays();
    private GpuTexture reflectionTexture;
    private GpuTextureView view;
    private GpuSampler sampler;
    private ByteBuffer uniformData;
    private int nextTexel;
    private int tracedTexels;
    private long lastUploadNanos;
    private boolean dirty;
    private ClientWorld clientWorld;
    private double originX = Double.NaN;
    private double originZ;

    public GpuTextureView view() {
        return this.view;
    }

    public GpuSampler sampler() {
        return this.sampler;
    }

    public void update(ClientWorld clientWorld, Vec3d vec, float f, boolean flag2) {
        this.ensure();
        if (clientWorld != this.clientWorld) {
            this.clientWorld = clientWorld;

            for (int[] faceColor : this.faceColors) {
                Arrays.fill(faceColor, -8355712);
            }

            this.tracedTexels = 0;
            this.nextTexel = 0;
        }

        boolean flag3 = Double.isNaN(this.originX) || Math.abs(vec.x - this.originX) + Math.abs(vec.z - this.originZ) > 0.4;
        if (flag3) {
            this.originX = vec.x;
            this.originZ = vec.z;
        }

        int i = this.tracedTexels < TEXEL_COUNT ? 1400 : (flag3 ? 340 : 60) / (flag2 ? 4 : 1);
        double x = vec.x;
        double d = vec.y + 1.05;
        double z = vec.z;

        for (int j = 0; j < i; j++) {
            int i2 = TRACE_ORDER[this.nextTexel];
            this.nextTexel = (this.nextTexel + 1) % TEXEL_COUNT;
            float[] floats = TEXEL_DIRECTIONS[i2];
            this.faceColors[i2 / 1024][i2 % 1024] = this.rays
                .trace(clientWorld, x, d, z, floats[0], floats[1], floats[2], f, 42.0, 72);
            this.tracedTexels++;
        }

        this.dirty = true;
        long nanoTime = System.nanoTime();
        if (this.dirty && nanoTime - this.lastUploadNanos > 120000000L) {
            this.lastUploadNanos = nanoTime;
            this.uploadCubemap();
            this.dirty = false;
        }
    }

    public void studio() {
        this.ensure();

        for (int i = 0; i < 6; i++) {
            for (int j = 0; j < 1024; j++) {
                float[] floats = TEXEL_DIRECTIONS[i * 32 * 32 + j];
                float value3 = floats[1];
                float delta = MathHelper.clamp(-value3 * 3.0F, 0.0F, 1.0F);
                int i2 = MathHelper.floor(MathHelper.lerp(delta, 54.0F, 10.0F) + MathHelper.clamp(value3, 0.0F, 1.0F) * 40.0F);
                int i3 = i2 + 6;
                int i4 = i2 + 18;
                this.faceColors[i][j] = 0xFF000000 | i3 << 16 | i2 << 8 | i4;
            }
        }

        this.clientWorld = null;
        this.uploadCubemap();
    }

    private void ensure() {
        if (this.reflectionTexture == null) {
            GpuDevice device = RenderSystem.getDevice();
            this.reflectionTexture = device.createTexture(() -> "Realistic Cars reflections", 21, TextureFormat.RGBA8, 32, 32, 6, 6);
            this.view = device.createTextureView(this.reflectionTexture);
            this.sampler = device.createSampler(
                AddressMode.CLAMP_TO_EDGE, AddressMode.CLAMP_TO_EDGE, FilterMode.LINEAR, FilterMode.LINEAR, 1, OptionalDouble.empty()
            );
            this.uniformData = MemoryUtil.memAlloc(4096);

            for (int[] faceColor : this.faceColors) {
                Arrays.fill(faceColor, -8355712);
            }
        }
    }

    private void uploadCubemap() {
        CommandEncoder commandEncoder = RenderSystem.getDevice().createCommandEncoder();

        for (int i = 0; i < 6; i++) {
            int[] ints = this.faceColors[i];
            int width = 32;

            for (int j = 0; j < 6; j++) {
                ByteBuffer buf = this.uniformData.clear();

                for (int k = 0; k < width * width; k++) {
                    int i2 = ints[k];
                    buf.put((byte)(i2 >> 16)).put((byte)(i2 >> 8)).put((byte)i2).put((byte)(i2 >>> 24));
                }

                buf.flip();
                commandEncoder.writeToTexture(this.reflectionTexture, buf, Format.RGBA, j, i, 0, 0, width, width);
                if (j + 1 < 6) {
                    int i3 = width >> 1;
                    int[] ints2 = new int[i3 * i3];

                    for (int l = 0; l < i3; l++) {
                        for (int m = 0; m < i3; m++) {
                            int i4 = ints[l * 2 * width + m * 2];
                            int i5 = ints[l * 2 * width + m * 2 + 1];
                            int i6 = ints[(l * 2 + 1) * width + m * 2];
                            int i7 = ints[(l * 2 + 1) * width + m * 2 + 1];
                            ints2[l * i3 + m] = averageChannel(i4, i5, i6, i7, 24) << 24
                                | averageChannel(i4, i5, i6, i7, 16) << 16
                                | averageChannel(i4, i5, i6, i7, 8) << 8
                                | averageChannel(i4, i5, i6, i7, 0);
                        }
                    }

                    ints = ints2;
                    width = i3;
                }
            }
        }
    }

    private static int averageChannel(int i, int i2, int i3, int i4, int i5) {
        return (i >>> i5 & 0xFF) + (i2 >>> i5 & 0xFF) + (i3 >>> i5 & 0xFF) + (i4 >>> i5 & 0xFF) + 2 >> 2;
    }

    public void close() {
        if (this.view != null) {
            this.view.close();
        }

        if (this.reflectionTexture != null) {
            this.reflectionTexture.close();
        }

        if (this.sampler != null) {
            this.sampler.close();
        }

        if (this.uniformData != null) {
            MemoryUtil.memFree(this.uniformData);
        }

        this.view = null;
        this.reflectionTexture = null;
        this.sampler = null;
        this.uniformData = null;
        this.clientWorld = null;
        this.tracedTexels = 0;
        this.nextTexel = 0;
        this.originX = Double.NaN;
    }

    private static int[] shuffledTexelOrder() {
        int[] ints = new int[TEXEL_COUNT];
        int i = 0;

        while (i < TEXEL_COUNT) {
            ints[i] = i++;
        }

        Random random = new Random(2636928640L);

        for (int j = 6143; j > 0; j--) {
            int i2 = random.nextInt(j + 1);
            int i3 = ints[j];
            ints[j] = ints[i2];
            ints[i2] = i3;
        }

        return ints;
    }

    private static float[][] cubemapDirections() {
        float[][] floats = new float[TEXEL_COUNT][];

        for (int i = 0; i < 6; i++) {
            for (int j = 0; j < 32; j++) {
                for (int k = 0; k < 32; k++) {
                    float f = (k + 0.5F) / 32.0F * 2.0F - 1.0F;
                    float f2 = (j + 0.5F) / 32.0F * 2.0F - 1.0F;

                    float[] floats2 = switch (i) {
                        case 0 -> new float[]{1.0F, -f2, -f};
                        case 1 -> new float[]{-1.0F, -f2, f};
                        case 2 -> new float[]{f, 1.0F, f2};
                        case 3 -> new float[]{f, -1.0F, -f2};
                        case 4 -> new float[]{f, -f2, 1.0F};
                        default -> new float[]{-f, -f2, -1.0F};
                    };
                    float f3 = MathHelper.sqrt(floats2[0] * floats2[0] + floats2[1] * floats2[1] + floats2[2] * floats2[2]);
                    floats[i * 32 * 32 + j * 32 + k] = new float[]{floats2[0] / f3, floats2[1] / f3, floats2[2] / f3};
                }
            }
        }

        return floats;
    }

    @Environment(EnvType.CLIENT)
    static final class Rays {
        private final Mutable mutable = new Mutable();
        private final Mutable airPos = new Mutable();
        private double distance;

        double distance() {
            return this.distance;
        }

        int trace(
            ClientWorld world,
            double value3,
            double value4,
            double value5,
            double d,
            double d2,
            double d3,
            float f,
            double d4,
            int i
        ) {
            int x = MathHelper.floor(value3);
            int y = MathHelper.floor(value4);
            int z = MathHelper.floor(value5);
            int i2 = d > 0.0 ? 1 : -1;
            int i3 = d2 > 0.0 ? 1 : -1;
            int i4 = d3 > 0.0 ? 1 : -1;
            double d5 = d == 0.0 ? 1.0E30 : Math.abs(1.0 / d);
            double d6 = d2 == 0.0 ? 1.0E30 : Math.abs(1.0 / d2);
            double d7 = d3 == 0.0 ? 1.0E30 : Math.abs(1.0 / d3);
            double d8 = d == 0.0 ? 1.0E30 : (d > 0.0 ? x + 1 - value3 : value3 - x) * d5;
            double d9 = d2 == 0.0 ? 1.0E30 : (d2 > 0.0 ? y + 1 - value4 : value4 - y) * d6;
            double d10 = d3 == 0.0 ? 1.0E30 : (d3 > 0.0 ? z + 1 - value5 : value5 - z) * d7;
            int bottomY = world.getBottomY();
            int topYInclusive = world.getTopYInclusive();
            this.airPos.set(x, y, z);
            this.distance = 1.0E30;
            int i5 = 0;

            while (i5 < i) {
                int b;
                double distance;
                if (d8 < d9 && d8 < d10) {
                    x += i2;
                    distance = d8;
                    d8 += d5;
                    b = 0;
                } else if (d9 < d10) {
                    y += i3;
                    distance = d9;
                    d9 += d6;
                    b = 1;
                } else {
                    z += i4;
                    distance = d10;
                    d10 += d7;
                    b = 2;
                }

                if (!(distance > d4) && y >= bottomY && y < topYInclusive) {
                    this.mutable.set(x, y, z);
                    if (world.isChunkLoaded(this.mutable)) {
                        BlockState blockState = world.getBlockState(this.mutable);
                        if (blockState.isAir() || !blockState.blocksMovement() && blockState.getFluidState().isEmpty()) {
                            this.airPos.set(x, y, z);
                            i5++;
                            continue;
                        }

                        this.distance = distance;
                        return this.shadeHit(world, blockState, b, i3, distance, f, d4);
                    }
                }
                break;
            }

            return -16777216;
        }

        private int shadeHit(ClientWorld world, BlockState state, int i, int i2, double d, float f, double d2) {
            MapColor mapColor = state.getMapColor(world, this.mutable);
            int i3 = mapColor == MapColor.CLEAR ? 8026746 : mapColor.color;
            if (!state.getFluidState().isEmpty()) {
                i3 = 3824262;
            }

            float f2 = i == 1 ? (i2 < 0 ? 1.0F : 0.55F) : (i == 0 ? 0.78F : 0.68F);
            float f3 = world.getLightLevel(LightType.SKY, this.airPos) / 15.0F;
            float f4 = world.getLightLevel(LightType.BLOCK, this.airPos) / 15.0F;
            float f5 = state.getLuminance() / 15.0F;
            float f6 = Math.max(Math.max(f3 * (0.06F + 0.94F * f), f4 * 0.92F), f5) + 0.03F;
            f6 = MathHelper.clamp(f6 * f2, 0.0F, 1.0F);
            int i4 = Math.round((i3 >> 16 & 0xFF) * f6);
            int i5 = Math.round((i3 >> 8 & 0xFF) * f6);
            int i6 = Math.round((i3 & 0xFF) * f6);
            float f7 = MathHelper.clamp((float)((d - d2 * 0.62) / (d2 * 0.38)), 0.0F, 1.0F);
            int i7 = Math.round(f7 * 255.0F);
            return i7 << 24 | i4 << 16 | i5 << 8 | i6;
        }
    }
}
