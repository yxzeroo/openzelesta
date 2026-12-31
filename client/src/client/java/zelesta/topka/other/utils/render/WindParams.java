package zelesta.topka.other.utils.render;

import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import java.nio.ByteBuffer;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.gl.RenderPipelines;
import org.lwjgl.system.MemoryUtil;
import zelesta.topka.features.module.impl.render.WindSway;

@Environment(EnvType.CLIENT)
public final class WindParams {
    private static final int UNIFORM_BYTES = 16;
    private static final double TIME_WRAP_SECONDS = 3600.0;
    private static GpuBuffer uniformBuffer;
    private static ByteBuffer uniformData;
    private static boolean pipelinesChecked;
    private static boolean failed;
    private static boolean active;
    private static long lastUpdateNanos;
    private static double windTime;

    private WindParams() {
    }

    public static void beginFrame() {
        WindSway windSway = WindSway.get();
        if (!failed && windSway != null && windSway.isEnabled()) {
            try {
                if (!pipelinesChecked) {
                    pipelinesChecked = true;
                    if (!RenderSystem.getDevice().precompilePipeline(WindSway.SOLID_PIPELINE).isValid()
                        || !RenderSystem.getDevice().precompilePipeline(WindSway.CUTOUT_PIPELINE).isValid()) {
                        failed = true;
                        active = false;
                        return;
                    }
                }

                if (uniformBuffer == null || uniformBuffer.isClosed()) {
                    uniformBuffer = RenderSystem.getDevice().createBuffer(() -> "client:wind_params", 136, 16L);
                    uniformData = MemoryUtil.memAlloc(UNIFORM_BYTES);
                }

                long nanoTime = System.nanoTime();
                float f = lastUpdateNanos == 0L ? 0.016F : Math.min((float)(nanoTime - lastUpdateNanos) * 1.0E-9F, 0.1F);
                lastUpdateNanos = nanoTime;
                windTime = (windTime + f * (0.25 + windSway.speed.getValue().floatValue() * 1.5)) % TIME_WRAP_SECONDS;
                uniformData.clear();
                uniformData.putFloat((float)windTime);
                uniformData.putFloat(windSway.grass.getValue());
                uniformData.putFloat(windSway.leaves.getValue());
                uniformData.putFloat(windSway.gusts.getValue() ? 1.0F : 0.0F);
                uniformData.flip();
                RenderSystem.getDevice().createCommandEncoder().writeToBuffer(uniformBuffer.slice(), uniformData);
                active = true;
            } catch (RuntimeException exception) {
                failed = true;
                active = false;
                reset();
            }
        } else {
            active = false;
            lastUpdateNanos = 0L;
        }
    }

    public static RenderPipeline substitute(RenderPipeline renderPipeline) {
        if (!active || uniformBuffer == null || uniformBuffer.isClosed()) {
            return renderPipeline;
        } else if (renderPipeline == RenderPipelines.SOLID_TERRAIN) {
            return WindSway.SOLID_PIPELINE;
        } else {
            return renderPipeline == RenderPipelines.CUTOUT_TERRAIN ? WindSway.CUTOUT_PIPELINE : renderPipeline;
        }
    }

    public static void bind(RenderPass renderPass) {
        if (uniformBuffer != null && !uniformBuffer.isClosed()) {
            renderPass.setUniform("WindParams", uniformBuffer);
        }
    }

    public static void reset() {
        active = false;
        lastUpdateNanos = 0L;
        if (uniformBuffer != null) {
            uniformBuffer.close();
            uniformBuffer = null;
        }

        if (uniformData != null) {
            MemoryUtil.memFree(uniformData);
            uniformData = null;
        }
    }
}
