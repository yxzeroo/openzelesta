package zelesta.topka.other.utils.render;

import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.systems.CommandEncoder;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.OptionalDouble;
import java.util.OptionalInt;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.MinecraftClient;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector4f;

@Environment(EnvType.CLIENT)
public final class DrawBatcher {
    private static final Vector4f COLOR_MODULATOR = new Vector4f(1.0F, 1.0F, 1.0F, 1.0F);
    private static final Vector3f MODEL_OFFSET = new Vector3f(0.0F, 0.0F, 0.0F);
    private static final Matrix4f TEXTURE_MATRIX = new Matrix4f();
    private static final Comparator<Owner> LAYER_ORDER = Comparator.comparingInt(Owner::batchLayer);
    private static final ArrayList<Owner> PENDING = new ArrayList<>(16);
    private static final ArrayList<Batched> SEGMENTS = new ArrayList<>(64);
    private static final ArrayList<Owner> SEGMENTED_OWNERS = new ArrayList<>(8);
    private static boolean enabled = false;
    private static boolean flushing = false;

    private DrawBatcher() {
    }

    public static boolean isEnabled() {
        return enabled;
    }

    public static void setEnabled(boolean enabled2) {
        if (!enabled2 && enabled) {
            flushPending();
        }

        enabled = enabled2;
    }

    public static void register(Owner owner) {
        if (!PENDING.contains(owner)) {
            PENDING.add(owner);
        }
    }

    public static void barrier() {
        if (!flushing) {
            int i = PENDING.size();
            if (i != 0) {
                for (int j = 0; j < i; j++) {
                    if (!PENDING.get(j).segmented()) {
                        flushPending();
                        return;
                    }
                }

                PENDING.sort(LAYER_ORDER);
                int[] current = ScissorUtil.current();
                boolean flag2 = false;

                for (int k = 0; k < i; k++) {
                    Owner owner = PENDING.get(k);
                    int takeSegment = owner.takeSegment();
                    if (takeSegment > 0) {
                        SEGMENTS.add(new Batched(owner, takeSegment, current));
                    }

                    if (!SEGMENTED_OWNERS.contains(owner)) {
                        SEGMENTED_OWNERS.add(owner);
                    }

                    flag2 |= owner.segmentsFull();
                }

                PENDING.clear();
                if (flag2) {
                    flushRuns();
                }
            }
        }
    }

    public static void flushRuns() {
        if (!flushing && !SEGMENTED_OWNERS.isEmpty()) {
            if (PENDING.isEmpty()) {
                flushPending();
            } else {
                flushing = true;

                try {
                    CommandEncoder commandEncoder = RenderSystem.getDevice().createCommandEncoder();

                    for (Owner owner : SEGMENTED_OWNERS) {
                        owner.uploadBatch(commandEncoder);
                    }

                    try (RenderPass renderPass = openPass(commandEncoder)) {
                        drawSegments(renderPass);
                    }
                } finally {
                    for (Owner owner2 : SEGMENTED_OWNERS) {
                        owner2.dropDrawn();
                    }

                    SEGMENTS.clear();
                    SEGMENTED_OWNERS.clear();
                    flushing = false;
                }
            }
        }
    }

    private static void drawSegments(RenderPass renderPass) {
        int[] scissor = null;

        for (Batched data : SEGMENTS) {
            if (data.scissor() != scissor) {
                scissor = data.scissor();
                ScissorUtil.apply(renderPass, scissor);
            }

            data.owner().drawSegment(renderPass, data.count());
        }

        if (scissor != null) {
            renderPass.disableScissor();
        }
    }

    private static RenderPass openPass(CommandEncoder commandEncoder) {
        MinecraftClient client = MinecraftClient.getInstance();
        GpuBufferSlice slice = writeTransforms();
        RenderPass renderPass = commandEncoder.createRenderPass(
            () -> "client:2d_batch",
            client.getFramebuffer().getColorAttachmentView(),
            OptionalInt.empty(),
            client.getFramebuffer().getDepthAttachmentView(),
            OptionalDouble.empty()
        );
        RenderSystem.bindDefaultUniforms(renderPass);
        renderPass.setUniform("DynamicTransforms", slice);
        return renderPass;
    }

    public static void flushPending() {
        if (!flushing) {
            for (Owner owner : SEGMENTED_OWNERS) {
                register(owner);
            }

            int i = PENDING.size();
            if (i != 0) {
                MinecraftClient client = MinecraftClient.getInstance();
                if (client != null && client.getFramebuffer() != null) {
                    PENDING.sort(LAYER_ORDER);
                    flushing = true;

                    try {
                        CommandEncoder commandEncoder = RenderSystem.getDevice().createCommandEncoder();

                        for (int j = 0; j < i; j++) {
                            PENDING.get(j).uploadBatch(commandEncoder);
                        }

                        try (RenderPass renderPass = openPass(commandEncoder)) {
                            drawSegments(renderPass);
                            ScissorUtil.apply(renderPass);

                            for (int k = 0; k < i; k++) {
                                PENDING.get(k).drawBatch(renderPass);
                            }
                        } finally {
                            for (int l = 0; l < i; l++) {
                                PENDING.get(l).discardBatch();
                            }

                            PENDING.clear();
                            SEGMENTS.clear();
                            SEGMENTED_OWNERS.clear();
                        }
                    } finally {
                        flushing = false;
                    }
                } else {
                    for (int m = 0; m < i; m++) {
                        PENDING.get(m).discardBatch();
                    }

                    PENDING.clear();
                    SEGMENTS.clear();
                    SEGMENTED_OWNERS.clear();
                }
            }
        }
    }

    public static void drawImmediate(Owner owner) {
        drawImmediate(owner, true);
    }

    public static void drawImmediate(Owner owner, boolean flag2) {
        if (enabled) {
            register(owner);
        } else {
            MinecraftClient client = MinecraftClient.getInstance();
            if (client != null && client.getFramebuffer() != null) {
                CommandEncoder commandEncoder = RenderSystem.getDevice().createCommandEncoder();
                if (flag2) {
                    owner.uploadBatch(commandEncoder);
                }

                GpuBufferSlice slice = writeTransforms();

                try (RenderPass renderPass = commandEncoder.createRenderPass(
                        () -> "client:2d_immediate",
                        client.getFramebuffer().getColorAttachmentView(),
                        OptionalInt.empty(),
                        client.getFramebuffer().getDepthAttachmentView(),
                        OptionalDouble.empty()
                    )) {
                    ScissorUtil.apply(renderPass);
                    RenderSystem.bindDefaultUniforms(renderPass);
                    renderPass.setUniform("DynamicTransforms", slice);
                    owner.drawBatch(renderPass);
                } finally {
                    owner.discardBatch();
                }
            } else {
                owner.discardBatch();
            }
        }
    }

    private static GpuBufferSlice writeTransforms() {
        return RenderSystem.getDynamicUniforms().write(RenderSystem.getModelViewMatrix(), COLOR_MODULATOR, MODEL_OFFSET, TEXTURE_MATRIX);
    }

    @Environment(EnvType.CLIENT)
    private record Batched(Owner owner, int count, int[] scissor) {
    }

    @Environment(EnvType.CLIENT)
    public interface Owner {
        default int batchLayer() {
            return 0;
        }

        void uploadBatch(CommandEncoder commandEncoder);

        void drawBatch(RenderPass renderPass);

        void discardBatch();

        default boolean segmented() {
            return false;
        }

        default int takeSegment() {
            return 0;
        }

        default boolean segmentsFull() {
            return false;
        }

        default void drawSegment(RenderPass renderPass, int i) {
        }

        default void dropDrawn() {
        }
    }
}
