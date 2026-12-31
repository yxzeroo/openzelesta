package zelesta.topka.other.utils.render;

import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.systems.CommandEncoder;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import java.nio.ByteBuffer;
import java.util.ArrayList;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.MinecraftClient;
import org.lwjgl.system.MemoryUtil;

@Environment(EnvType.CLIENT)
public abstract class WidgetPipeline implements DrawBatcher.Owner {
    protected static final float FIXED_GUI_SCALE = 2.0F;
    private static final int HEADER_BYTES = 16;
    private final String name;
    private final RenderPipeline renderPipeline;
    private final String uniformName;
    private final int maxItems;
    private final int uniformBytes;
    private final int uniformBufferCount;
    private GpuBuffer[] uniformBuffers;
    private int nextUniformIndex = 0;
    private GpuBuffer vertexBuffer;
    private ByteBuffer uniformData;
    private boolean initialized = false;
    private int pendingItems = 0;
    private int drawnSegments = 0;
    private int takenSegments = 0;
    private final ArrayList<DrawCall> arrayList = new ArrayList<>();

    protected WidgetPipeline(String name, RenderPipeline renderPipeline, String uniformName, int maxItems, int i2, int uniformBufferCount) {
        this.name = name;
        this.renderPipeline = renderPipeline;
        this.uniformName = uniformName;
        this.maxItems = maxItems;
        this.uniformBytes = 16 + maxItems * i2;
        this.uniformBufferCount = uniformBufferCount;
    }

    private void ensureInitialized() {
        if (!this.initialized) {
            this.uniformData = MemoryUtil.memAlloc(this.uniformBytes);
            ByteBuffer data = MemoryUtil.memAlloc(4);
            data.putInt(0);
            data.flip();
            this.vertexBuffer = RenderSystem.getDevice().createBuffer(() -> "client:" + this.name + "_dummy_vertex", 32, data);
            MemoryUtil.memFree(data);
            this.uniformBuffers = new GpuBuffer[this.uniformBufferCount];
            this.initialized = true;
        }
    }

    private GpuBuffer nextUniformBuffer() {
        GpuBuffer buffer = this.uniformBuffers[this.nextUniformIndex];
        if (buffer == null) {
            int nextUniformIndex = this.nextUniformIndex;
            buffer = RenderSystem.getDevice().createBuffer(() -> "client:" + this.name + "_uniform_" + nextUniformIndex, 136, this.uniformBytes);
            this.uniformBuffers[this.nextUniformIndex] = buffer;
        }

        this.nextUniformIndex = (this.nextUniformIndex + 1) % this.uniformBufferCount;
        return buffer;
    }

    protected final ByteBuffer beginItem() {
        this.ensureInitialized();
        if (this.pendingItems == 0) {
            this.uniformData.clear();
            this.uniformData.position(16);
        }

        return this.uniformData;
    }

    protected final void endItem() {
        this.pendingItems++;
        if (DrawBatcher.isEnabled()) {
            DrawBatcher.register(this);
            if (this.pendingItems >= this.maxItems) {
                if (this.arrayList.size() >= this.uniformBufferCount - 1) {
                    DrawBatcher.flushPending();
                } else {
                    this.sealBatch();
                }
            }
        } else {
            DrawBatcher.drawImmediate(this);
        }
    }

    private void sealBatch() {
        if (this.pendingItems != 0) {
            MinecraftClient client = MinecraftClient.getInstance();
            float f = client.getWindow().getFramebufferWidth() / 2.0F;
            float f2 = client.getWindow().getFramebufferHeight() / 2.0F;
            int position = this.uniformData.position();
            this.uniformData.position(0);
            this.uniformData.putFloat(f);
            this.uniformData.putFloat(f2);
            this.uniformData.putFloat(2.0F);
            this.uniformData.putFloat(0.0F);
            this.uniformData.position(0);
            this.uniformData.limit(position);
            GpuBuffer buffer = this.nextUniformBuffer();
            RenderSystem.getDevice().createCommandEncoder().writeToBuffer(buffer.slice(0L, this.uniformData.remaining()), this.uniformData);
            this.uniformData.limit(this.uniformData.capacity());
            this.arrayList.add(new DrawCall(buffer, this.pendingItems));
            this.pendingItems = 0;
        }
    }

    @Override
    public final void uploadBatch(CommandEncoder commandEncoder) {
        this.sealBatch();
    }

    @Override
    public final void drawBatch(RenderPass renderPass) {
        this.drawSegment(renderPass, this.arrayList.size() - this.drawnSegments);
        this.discardBatch();
    }

    @Override
    public final void discardBatch() {
        this.arrayList.clear();
        this.drawnSegments = 0;
        this.takenSegments = 0;
    }

    @Override
    public final boolean segmented() {
        return true;
    }

    @Override
    public final int takeSegment() {
        this.sealBatch();
        int i = this.arrayList.size() - this.takenSegments;
        this.takenSegments = this.arrayList.size();
        return i;
    }

    @Override
    public final boolean segmentsFull() {
        return this.arrayList.size() >= this.uniformBufferCount - 1;
    }

    @Override
    public final void drawSegment(RenderPass renderPass, int i) {
        if (i > 0) {
            renderPass.setPipeline(this.renderPipeline);
            renderPass.setVertexBuffer(0, this.vertexBuffer);

            for (int j = this.drawnSegments + i; this.drawnSegments < j; this.drawnSegments++) {
                DrawCall drawCall = this.arrayList.get(this.drawnSegments);
                renderPass.setUniform(this.uniformName, drawCall.buffer());
                renderPass.draw(0, drawCall.count() * 6);
            }
        }
    }

    @Override
    public final void dropDrawn() {
        this.arrayList.subList(0, this.drawnSegments).clear();
        this.takenSegments = this.takenSegments - this.drawnSegments;
        this.drawnSegments = 0;
    }

    public final void flush() {
        if (this.pendingItems != 0 || !this.arrayList.isEmpty()) {
            DrawBatcher.drawImmediate(this);
        }
    }

    public void close() {
        this.pendingItems = 0;
        this.discardBatch();
        if (this.uniformBuffers != null) {
            for (GpuBuffer gpuBuffer : this.uniformBuffers) {
                if (gpuBuffer != null) {
                    gpuBuffer.close();
                }
            }

            this.uniformBuffers = null;
        }

        this.nextUniformIndex = 0;
        if (this.vertexBuffer != null) {
            this.vertexBuffer.close();
            this.vertexBuffer = null;
        }

        if (this.uniformData != null) {
            MemoryUtil.memFree(this.uniformData);
            this.uniformData = null;
        }

        this.initialized = false;
    }

    @Environment(EnvType.CLIENT)
    private record DrawCall(GpuBuffer buffer, int count) {
    }
}
