package zelesta.hud.render.gpu;

import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.systems.CommandEncoder;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.systems.RenderSystem.ShapeIndexBuffer;
import com.mojang.blaze3d.textures.GpuTextureView;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.blaze3d.vertex.VertexFormat.DrawMode;
import it.unimi.dsi.fastutil.ints.Int2ObjectAVLTreeMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectSortedMap;
import it.unimi.dsi.fastutil.objects.Object2IntMap.Entry;
import it.unimi.dsi.fastutil.objects.Object2IntOpenHashMap;
import it.unimi.dsi.fastutil.objects.ObjectIterator;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.OptionalDouble;
import java.util.OptionalInt;
import java.util.function.Supplier;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.Framebuffer;
import net.minecraft.client.gl.GpuSampler;
import net.minecraft.client.gl.MappableRingBuffer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.ScreenRect;
import net.minecraft.client.gui.render.state.GuiRenderState;
import net.minecraft.client.gui.render.state.SimpleGuiElementRenderState;
import net.minecraft.client.render.BufferBuilder;
import net.minecraft.client.render.BuiltBuffer;
import net.minecraft.client.render.BuiltBuffer.DrawParameters;
import net.minecraft.client.render.Tessellator;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.client.texture.TextureSetup;
import net.minecraft.client.util.Window;
import net.minecraft.util.Identifier;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix3x2fc;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector4f;
import zelesta.hud.Minee;
import zelesta.topka.inject.DrawContextAccessor;

@Environment(EnvType.CLIENT)
public final class GuiDraws {
    private static final Matrix4f MODEL_VIEW = new Matrix4f().setTranslation(0.0F, 0.0F, -11000.0F);
    private static final Vector4f WHITE = new Vector4f(1.0F, 1.0F, 1.0F, 1.0F);
    private static final Vector3f NO_OFFSET = new Vector3f();
    private static final Matrix4f TEXTURE_MATRIX = new Matrix4f();
    public static final RenderPipeline MARKER = RenderPipeline.builder()
        .withLocation(Identifier.of("zelesta", "pipeline/gui_marker"))
        .withVertexShader("core/position")
        .withFragmentShader("core/position")
        .withVertexFormat(VertexFormats.POSITION, DrawMode.QUADS)
        .build();
    private static final Int2ObjectSortedMap<List<QueuedDraw>> RUNS = new Int2ObjectAVLTreeMap<>();
    private static List<QueuedDraw> pendingRun = new ArrayList<>();
    private static final Map<VertexFormat, MappableRingBuffer> VERTEX_BUFFERS = new HashMap<>();
    private static final Map<VertexFormat, MappableRingBuffer> USED_BUFFERS = new IdentityHashMap<>();
    private static boolean uploaded;
    private static ByteBuffer vertexData;
    private static ByteBuffer frameData = ByteBuffer.allocateDirect(262144).order(ByteOrder.nativeOrder());
    private static int frameDataSize;
    private static int frameNumber;
    private static GpuBufferSlice gpuBufferSlice;
    private static boolean sharingPass;
    private static RenderPass renderPass;

    private GuiDraws() {
    }

    public static Matrix4f pose(DrawContext context) {
        return pose(context.getMatrices());
    }

    public static Matrix4f pose(Matrix3x2fc matrix3x2fc) {
        return new Matrix4f(
            matrix3x2fc.m00(),
            matrix3x2fc.m01(),
            0.0F,
            0.0F,
            matrix3x2fc.m10(),
            matrix3x2fc.m11(),
            0.0F,
            0.0F,
            0.0F,
            0.0F,
            1.0F,
            0.0F,
            matrix3x2fc.m20(),
            matrix3x2fc.m21(),
            0.0F,
            1.0F
        );
    }

    public static void scissor(DrawContext context, int x1, int y1, int x2, int y2) {
        context.getMatrices().pushMatrix();
        context.getMatrices().identity();
        context.enableScissor(x1, y1, x2, y2);
        context.getMatrices().popMatrix();
    }

    public static BufferBuilder beginPhase(MineeShader shader) {
        return Tessellator.getInstance().begin(shader.mode(), shader.vertexFormat());
    }

    public static void add(DrawContext context, MineeShader shader, BlendMode blendMode, BufferBuilder bufferBuilder) {
        add(context, shader, blendMode, bufferBuilder, null);
    }

    public static void add(DrawContext context, MineeShader shader, BlendMode blendMode, BufferBuilder bufferBuilder, @Nullable RunFunction runFunction) {
        add(context.state, ((DrawContextAccessor)context).night$scissorStack().peekLast(), shader, blendMode, bufferBuilder, runFunction);
    }

    public static void add(
        GuiRenderState guiRenderState,
        @Nullable ScreenRect screenRect,
        MineeShader shader,
        BlendMode blendMode,
        BufferBuilder bufferBuilder,
        @Nullable RunFunction runFunction
    ) {
        BuiltBuffer endNullable = bufferBuilder.endNullable();
        if (endNullable != null) {
            try (endNullable) {
                queueDraw(guiRenderState, screenRect, shader, blendMode, endNullable, runFunction);
            }
        }
    }

    public static void add(DrawContext context, MineeShader shader, BlendMode blendMode, BuiltBuffer builtBuffer, @Nullable RunFunction runFunction) {
        queueDraw(context.state, ((DrawContextAccessor)context).night$scissorStack().peekLast(), shader, blendMode, builtBuffer, runFunction);
    }

    private static void queueDraw(
        GuiRenderState guiRenderState, @Nullable ScreenRect screenRect, MineeShader shader, BlendMode blendMode, BuiltBuffer builtBuffer, @Nullable RunFunction runFunction
    ) {
        DrawParameters drawParameters = builtBuffer.getDrawParameters();
        if (drawParameters.format() == shader.vertexFormat() && drawParameters.mode() == shader.mode()) {
            ByteBuffer buffer = builtBuffer.getBuffer();
            int vertexSize = drawParameters.format().getVertexSize();
            int remaining = buffer.remaining();
            int position = buffer.position();
            float maxValue = Float.MAX_VALUE;
            float maxValue2 = Float.MAX_VALUE;
            float f = -Float.MAX_VALUE;
            float f2 = -Float.MAX_VALUE;

            for (int i = 0; i < remaining; i += vertexSize) {
                float floatValue = buffer.getFloat(position + i);
                float floatValue2 = buffer.getFloat(position + i + 4);
                maxValue = Math.min(maxValue, floatValue);
                maxValue2 = Math.min(maxValue2, floatValue2);
                f = Math.max(f, floatValue);
                f2 = Math.max(f2, floatValue2);
            }

            if (f > maxValue && f2 > maxValue2) {
                int sameAxis = (int)Math.floor(maxValue);
                int otherAxis = (int)Math.floor(maxValue2);
                ScreenRect other = new ScreenRect(
                    sameAxis, otherAxis, Math.max(1, (int)Math.ceil(f) - sameAxis), Math.max(1, (int)Math.ceil(f2) - otherAxis)
                );
                if (screenRect != null) {
                    other = screenRect.intersection(other);
                    if (other == null) {
                        return;
                    }
                }

                int sourceOffset = reserveBytes(remaining + shader.blockSize() + 16);
                frameData.put(sourceOffset, buffer, position, remaining);
                int valuesAt = sourceOffset + remaining + 15 & -16;
                shader.storeValues(frameData, valuesAt);
                guiRenderState.addSimpleElement(
                    new QueuedDraw(
                        shader, blendMode, sourceOffset, remaining, drawParameters.vertexCount(), drawParameters.indexCount(), valuesAt, shader.snapshotTextures(), screenRect, other, runFunction
                    )
                );
            }
        } else {
            throw new IllegalArgumentException("Mesh " + drawParameters.format() + "/" + drawParameters.mode() + " does not match shader " + shader.name());
        }
    }

    private static int reserveBytes(int i) {
        int frameDataSize2 = frameDataSize;
        frameDataSize = frameDataSize2 + i + 15 & -16;
        if (frameDataSize > frameData.capacity()) {
            ByteBuffer byteBuffer = ByteBuffer.allocateDirect(Integer.highestOneBit(frameDataSize) << 1).order(ByteOrder.nativeOrder());
            byteBuffer.put(0, frameData, 0, frameDataSize2);
            frameData = byteBuffer;
        }

        return frameDataSize2;
    }

    public static void onRecordMesh(RenderPipeline renderPipeline, int i) {
        if (renderPipeline == MARKER && !pendingRun.isEmpty()) {
            RUNS.put(i, pendingRun);
            pendingRun = new ArrayList<>();
        }
    }

    @Nullable
    public static List<QueuedDraw> runAt(int i) {
        return RUNS.isEmpty() ? null : RUNS.get(i);
    }

    public static boolean hasRuns() {
        return !RUNS.isEmpty();
    }

    public static void onGuiRendered() {
        RUNS.clear();
        pendingRun.clear();
        uploaded = false;
        gpuBufferSlice = null;
    }

    public static boolean canShare() {
        return RenderSystem.outputColorTextureOverride == null;
    }

    public static void beginSharedPass(int i, int i2) {
        try {
            uploadFrame();

            for (List<QueuedDraw> helpers : RUNS.subMap(i, i2).values()) {
                for (QueuedDraw helper : helpers) {
                    if (helper.setPosition == null) {
                        uploadUniforms(helper);
                    }
                }
            }
        } catch (RuntimeException exception) {
            Minee.LOGGER.error("[zelesta] GUI drawing error", exception);
        }

        sharingPass = canShare();
    }

    public static RenderPass sharedPass(Supplier<RenderPass> supplier) {
        if (!sharingPass) {
            return supplier.get();
        } else {
            if (renderPass == null) {
                renderPass = supplier.get();
            }

            return renderPass;
        }
    }

    public static boolean isShared(RenderPass renderPass2) {
        return renderPass2 != null && renderPass2 == renderPass;
    }

    public static void closeSharedPass() {
        RenderPass renderPass2 = renderPass;
        renderPass = null;
        if (renderPass2 != null) {
            renderPass2.close();
        }
    }

    public static void endSharedPass() {
        sharingPass = false;
        closeSharedPass();
    }

    public static void endFrame() {
        for (MappableRingBuffer mappableRingBuffer : USED_BUFFERS.values()) {
            mappableRingBuffer.rotate();
        }

        USED_BUFFERS.clear();
        frameDataSize = 0;
        frameNumber++;
    }

    public static void renderRun(List<QueuedDraw> helpers, Framebuffer framebuffer) {
        try {
            uploadFrame();
            renderPreparedDraws(helpers, framebuffer);
        } catch (RuntimeException exception) {
            Minee.LOGGER.error("[zelesta] GUI drawing error", exception);
        }
    }

    private static void uploadFrame() {
        if (!uploaded) {
            uploaded = true;
            gpuBufferSlice = RenderSystem.getDynamicUniforms().write(MODEL_VIEW, WHITE, NO_OFFSET, TEXTURE_MATRIX);
            Object2IntOpenHashMap<VertexFormat> object2IntOpenHashMap = new Object2IntOpenHashMap<>();
            Object2IntOpenHashMap<DrawMode> object2IntOpenHashMap2 = new Object2IntOpenHashMap<>();

            for (List<QueuedDraw> helpers : RUNS.values()) {
                for (QueuedDraw helper : helpers) {
                    object2IntOpenHashMap.addTo(helper.mineeShader.vertexFormat(), helper.byteLength);
                    object2IntOpenHashMap2.addTo(helper.mineeShader.mode(), helper.getIndexCount);
                }
            }

            CommandEncoder commandEncoder = RenderSystem.getDevice().createCommandEncoder();

            for (Entry<VertexFormat> entry : object2IntOpenHashMap.object2IntEntrySet()) {
                VertexFormat vertexFormat = entry.getKey();
                int intValue = entry.getIntValue();
                MappableRingBuffer mappableRingBuffer = VERTEX_BUFFERS.get(vertexFormat);
                if (mappableRingBuffer == null || mappableRingBuffer.size() < intValue) {
                    if (mappableRingBuffer != null) {
                        mappableRingBuffer.close();
                    }

                    int size = Math.max(65536, Integer.highestOneBit(intValue - 1) << 1);
                    mappableRingBuffer = new MappableRingBuffer(() -> "zelesta GUI vertices " + vertexFormat, 42, size);
                    VERTEX_BUFFERS.put(vertexFormat, mappableRingBuffer);
                }

                USED_BUFFERS.put(vertexFormat, mappableRingBuffer);
                if (vertexData == null || vertexData.capacity() < intValue) {
                    vertexData = ByteBuffer.allocateDirect(Math.max(65536, Integer.highestOneBit(intValue - 1) << 1))
                        .order(ByteOrder.nativeOrder());
                }

                vertexData.clear();

                for (List<QueuedDraw> helpers2 : RUNS.values()) {
                    for (QueuedDraw helper2 : helpers2) {
                        if (helper2.mineeShader.vertexFormat() == vertexFormat) {
                            helper2.baseVertex = vertexData.position() / vertexFormat.getVertexSize();
                            vertexData.put(vertexData.position(), frameData, helper2.sourceOffset, helper2.byteLength);
                            vertexData.position(vertexData.position() + helper2.byteLength);
                        }
                    }
                }

                vertexData.flip();
                commandEncoder.writeToBuffer(mappableRingBuffer.getBlocking().slice(0L, intValue), vertexData);
            }

            for (Entry<DrawMode> entry2 : object2IntOpenHashMap2.object2IntEntrySet()) {
                if (entry2.getIntValue() > 0) {
                    RenderSystem.getSequentialBuffer(entry2.getKey()).getIndexBuffer(entry2.getIntValue());
                }
            }
        }
    }

    private static void renderPreparedDraws(List<QueuedDraw> helpers, Framebuffer framebuffer) {
        int i = helpers.size();

        for (int j = 0; j < i; j++) {
            QueuedDraw helper = helpers.get(j);
            if (helper.setPosition != null) {
                closeSharedPass();
                helper.setPosition.run(helper);
                uploadUniforms(helper);
            }
        }

        boolean flag3 = false;

        for (int k = 0; k < i; k++) {
            if (!helpers.get(k).skippedChunkCount) {
                flag3 = true;
                break;
            }
        }

        if (flag3) {
            CommandEncoder commandEncoder = RenderSystem.getDevice().createCommandEncoder();
            GpuTextureView colorAttachment = RenderSystem.outputColorTextureOverride != null
                ? RenderSystem.outputColorTextureOverride
                : framebuffer.getColorAttachmentView();
            RenderPass pass = sharedPass(
                () -> commandEncoder.createRenderPass(
                    () -> "zelesta GUI",
                    colorAttachment,
                    OptionalInt.empty(),
                    framebuffer.useDepthAttachment ? framebuffer.getDepthAttachmentView() : null,
                    OptionalDouble.empty()
                )
            );

            try {
                RenderSystem.bindDefaultUniforms(pass);
                pass.setUniform("DynamicTransforms", gpuBufferSlice);
                int i2 = 0;

                while (i2 < i) {
                    QueuedDraw helper2 = helpers.get(i2);
                    if (helper2.skippedChunkCount) {
                        i2++;
                    } else {
                        int getIndexCount = helper2.getIndexCount;

                        int i3;
                        for (i3 = i2 + 1;
                            i3 < i && canMerge(helpers.get(i3 - 1), helpers.get(i3));
                            i3++
                        ) {
                            getIndexCount += helpers.get(i3).getIndexCount;
                        }

                        drawBatch(pass, helper2, getIndexCount);
                        i2 = i3;
                    }
                }
            } finally {
                if (!isShared(pass)) {
                    pass.close();
                }
            }
        }
    }

    private static void uploadUniforms(QueuedDraw helper) {
        if (!helper.skippedChunkCount && helper.frame == frameNumber && isDrawable(helper)) {
            helper.uniforms = helper.mineeShader.blockSize() == 0 ? null : helper.mineeShader.upload(frameData, helper.valuesAt);
        } else {
            helper.skippedChunkCount = true;
        }
    }

    private static boolean canMerge(QueuedDraw helper, QueuedDraw helper2) {
        DrawMode mode = helper.mineeShader.mode();
        return !helper2.skippedChunkCount
            && !helper.skippedChunkCount
            && helper.mineeShader == helper2.mineeShader
            && helper.blend == helper2.blend
            && (mode == DrawMode.QUADS || mode == DrawMode.TRIANGLES)
            && helper2.baseVertex == helper.baseVertex + helper.vertexCount
            && Objects.equals(helper.scissor, helper2.scissor)
            && Objects.equals(helper.uniforms, helper2.uniforms)
            && helper.textures.equals(helper2.textures);
    }

    private static void drawBatch(RenderPass renderPass, QueuedDraw helper, int requiredSize) {
        renderPass.setPipeline(helper.mineeShader.pipeline(helper.blend));
        if (helper.uniforms != null) {
            renderPass.setUniform("MineeParams", helper.uniforms);
        }

        for (java.util.Map.Entry<String, MineeShader.TextureBinding> entry : helper.textures.entrySet()) {
            renderPass.bindTexture(entry.getKey(), entry.getValue().view(), entry.getValue().sampler());
        }

        if (helper.scissor != null) {
            enableScissor(helper.scissor, renderPass);
        } else {
            renderPass.disableScissor();
        }

        renderPass.setVertexBuffer(0, VERTEX_BUFFERS.get(helper.mineeShader.vertexFormat()).getBlocking());
        ShapeIndexBuffer sequentialBuffer = RenderSystem.getSequentialBuffer(helper.mineeShader.mode());
        renderPass.setIndexBuffer(sequentialBuffer.getIndexBuffer(requiredSize), sequentialBuffer.getIndexType());
        renderPass.drawIndexed(helper.baseVertex, 0, requiredSize, 1);
    }

    private static boolean isDrawable(QueuedDraw helper) {
        if (!helper.mineeShader.ready(helper.blend)) {
            return false;
        } else {
            for (String sampler : helper.mineeShader.getSamplers()) {
                MineeShader.TextureBinding texture = helper.textures.get(sampler);
                if (texture == null || texture.view() == null) {
                    return false;
                }
            }

            return true;
        }
    }

    static void enableScissor(ScreenRect screenRect, RenderPass renderPass) {
        Window window = MinecraftClient.getInstance().getWindow();
        int scaleFactor = window.getScaleFactor();
        int x = screenRect.getLeft() * scaleFactor;
        int y = window.getHeight() - screenRect.getBottom() * scaleFactor;
        renderPass.enableScissor(x, y, Math.max(0, screenRect.width() * scaleFactor), Math.max(0, screenRect.height() * scaleFactor));
    }

    @Environment(EnvType.CLIENT)
    public static final class QueuedDraw implements SimpleGuiElementRenderState {
        final MineeShader mineeShader;
        final BlendMode blend;
        final int frame = GuiDraws.frameNumber;
        final int sourceOffset;
        final int byteLength;
        final int vertexCount;
        final int getIndexCount;
        final int valuesAt;
        final Map<String, MineeShader.TextureBinding> textures;
        @Nullable
        final ScreenRect scissor;
        final ScreenRect bounds;
        @Nullable
        final RunFunction setPosition;
        int baseVertex;
        boolean skippedChunkCount;
        @Nullable
        GpuBufferSlice uniforms;

        QueuedDraw(
            MineeShader mineeShader,
            BlendMode blend,
            int sourceOffset,
            int byteLength,
            int vertexCount,
            int getIndexCount,
            int valuesAt,
            Map<String, MineeShader.TextureBinding> map2,
            @Nullable ScreenRect scissor,
            ScreenRect bounds,
            @Nullable RunFunction setPosition
        ) {
            this.mineeShader = mineeShader;
            this.blend = blend;
            this.sourceOffset = sourceOffset;
            this.byteLength = byteLength;
            this.vertexCount = vertexCount;
            this.getIndexCount = getIndexCount;
            this.valuesAt = valuesAt;
            this.textures = (setPosition == null ? map2 : new LinkedHashMap<>(map2));
            this.scissor = scissor;
            this.bounds = bounds;
            this.setPosition = setPosition;
        }

        public void texture(String text, GpuTextureView view, GpuSampler sampler) {
            this.textures.put(text, new MineeShader.TextureBinding(view, sampler));
        }

        public void skip() {
            this.skippedChunkCount = true;
        }

        public ScreenRect getArea() {
            return this.bounds;
        }

        @Override
        public void setupVertices(VertexConsumer vertices) {
            GuiDraws.pendingRun.add(this);

            for (int i = 0; i < 4; i++) {
                vertices.vertex(0.0F, 0.0F, 0.0F);
            }
        }

        @Override
        public RenderPipeline pipeline() {
            return GuiDraws.MARKER;
        }

        @Override
        public TextureSetup textureSetup() {
            return TextureSetup.empty();
        }

        @Nullable
        @Override
        public ScreenRect scissorArea() {
            return this.scissor;
        }

        @Override
        public ScreenRect bounds() {
            return this.bounds;
        }
    }

    @FunctionalInterface
    @Environment(EnvType.CLIENT)
    public interface RunFunction {
        void run(QueuedDraw helper);
    }
}
