package zelesta.topka.other.utils.render;

import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.vertex.VertexFormat.DrawMode;
import java.nio.ByteBuffer;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gl.UniformType;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.util.Identifier;

@Environment(EnvType.CLIENT)
public class CircleProgressPipeline extends WidgetPipeline {
    private static final Identifier PIPELINE_ID = Identifier.of("client", "pipeline/circle_progress");
    private static final Identifier VERTEX_SHADER = Identifier.of("client", "core/circle_progress");
    private static final Identifier FRAGMENT_SHADER = Identifier.of("client", "core/circle_progress");
    private static final RenderPipeline PIPELINE = RenderPipelines.register(
        RenderPipeline.builder(RenderPipelines.TRANSFORMS_AND_PROJECTION_SNIPPET)
            .withLocation(PIPELINE_ID)
            .withVertexShader(VERTEX_SHADER)
            .withFragmentShader(FRAGMENT_SHADER)
            .withVertexFormat(VertexFormats.EMPTY, DrawMode.TRIANGLES)
            .withUniform("CircleData", UniformType.UNIFORM_BUFFER)
            .withBlend(BlendFunction.TRANSLUCENT)
            .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
            .withDepthWrite(false)
            .withCull(false)
            .build()
    );
    private static final int MAX_ITEMS = 64;
    private static final int ITEM_BYTES = 64;
    private static final int BUFFER_COUNT = 32;

    public CircleProgressPipeline() {
        super("circle_progress", PIPELINE, "CircleData", 64, 64, BUFFER_COUNT);
    }

    @Override
    public int batchLayer() {
        return 0;
    }

    public void draw(float f, float f2, float f3, float f4, float f5, int i) {
        if (!(f3 <= 0.0F) && !(f4 <= 0.0F)) {
            MinecraftClient client = MinecraftClient.getInstance();
            if (client.getFramebuffer() != null) {
                ByteBuffer beginItem = this.beginItem();
                float f6 = f4 * 0.75F + 1.0F;
                float f7 = (f3 + f6) * 2.0F;
                float f8 = f - f7 / 2.0F;
                float f9 = f2 - f7 / 2.0F;
                beginItem.putFloat(f8);
                beginItem.putFloat(f9);
                beginItem.putFloat(f7);
                beginItem.putFloat(f7);
                beginItem.putFloat(f3 + f6);
                beginItem.putFloat(f3);
                beginItem.putFloat(f4);
                beginItem.putFloat(Math.max(0.0F, Math.min(1.0F, f5)));
                beginItem.putFloat((i >> 16 & 0xFF) / 255.0F);
                beginItem.putFloat((i >> 8 & 0xFF) / 255.0F);
                beginItem.putFloat((i & 0xFF) / 255.0F);
                beginItem.putFloat((i >> 24 & 0xFF) / 255.0F);
                beginItem.putFloat(0.0F);
                beginItem.putFloat(0.0F);
                beginItem.putFloat(0.0F);
                beginItem.putFloat(0.0F);
                this.endItem();
            }
        }
    }
}
