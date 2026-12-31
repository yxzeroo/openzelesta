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
public class OutlinePipeline extends WidgetPipeline {
    private static final Identifier PIPELINE_ID = Identifier.of("client", "pipeline/outline");
    private static final Identifier VERTEX_SHADER_ID = Identifier.of("client", "core/outline");
    private static final Identifier FRAGMENT_SHADER_ID = Identifier.of("client", "core/outline");
    private static final RenderPipeline PIPELINE = RenderPipelines.register(
        RenderPipeline.builder(RenderPipelines.TRANSFORMS_AND_PROJECTION_SNIPPET)
            .withLocation(PIPELINE_ID)
            .withVertexShader(VERTEX_SHADER_ID)
            .withFragmentShader(FRAGMENT_SHADER_ID)
            .withVertexFormat(VertexFormats.EMPTY, DrawMode.TRIANGLES)
            .withUniform("OutlineData", UniformType.UNIFORM_BUFFER)
            .withBlend(BlendFunction.TRANSLUCENT)
            .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
            .withDepthWrite(false)
            .withCull(false)
            .build()
    );
    private static final int MAX_ITEMS = 64;
    private static final int ITEM_BYTES = 208;
    private static final int UNIFORM_BUFFER_COUNT = 32;

    public OutlinePipeline() {
        super("outline", PIPELINE, "OutlineData", MAX_ITEMS, ITEM_BYTES, UNIFORM_BUFFER_COUNT);
    }

    @Override
    public int batchLayer() {
        return 1;
    }

    public void drawOutline(float f, float f2, float f3, float f4, float f5, int i, float f6, float f7) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.getFramebuffer() != null) {
            ByteBuffer beginItem = this.beginItem();
            beginItem.putFloat(f);
            beginItem.putFloat(f2);
            beginItem.putFloat(f3);
            beginItem.putFloat(f4);
            beginItem.putFloat(f6);
            beginItem.putFloat(f6);
            beginItem.putFloat(f6);
            beginItem.putFloat(f6);
            float f8 = (i >> 24 & 0xFF) / 255.0F;
            float f9 = (i >> 16 & 0xFF) / 255.0F;
            float f10 = (i >> 8 & 0xFF) / 255.0F;
            float f11 = (i & 0xFF) / 255.0F;

            for (int j = 0; j < 8; j++) {
                beginItem.putFloat(f9);
                beginItem.putFloat(f10);
                beginItem.putFloat(f11);
                beginItem.putFloat(f8);
            }

            for (int k = 0; k < 8; k++) {
                beginItem.putFloat(f5);
            }

            beginItem.putFloat(f7);
            beginItem.putFloat(0.0F);
            beginItem.putFloat(0.0F);
            beginItem.putFloat(0.0F);
            this.endItem();
        }
    }

    public void drawOutline(float f, float f2, float f3, float f4, int[] ints, float[] floats, float[] floats2, float f5) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.getFramebuffer() != null) {
            ByteBuffer beginItem = this.beginItem();
            beginItem.putFloat(f);
            beginItem.putFloat(f2);
            beginItem.putFloat(f3);
            beginItem.putFloat(f4);
            beginItem.putFloat(floats2[0]);
            beginItem.putFloat(floats2[1]);
            beginItem.putFloat(floats2[2]);
            beginItem.putFloat(floats2[3]);

            for (int i = 0; i < 8; i++) {
                int i2 = i < ints.length ? ints[i] : ints[ints.length - 1];
                float f6 = (i2 >> 24 & 0xFF) / 255.0F;
                float f7 = (i2 >> 16 & 0xFF) / 255.0F;
                float f8 = (i2 >> 8 & 0xFF) / 255.0F;
                float f9 = (i2 & 0xFF) / 255.0F;
                beginItem.putFloat(f7);
                beginItem.putFloat(f8);
                beginItem.putFloat(f9);
                beginItem.putFloat(f6);
            }

            for (int j = 0; j < 8; j++) {
                float f10 = j < floats.length ? floats[j] : floats[floats.length - 1];
                beginItem.putFloat(f10);
            }

            beginItem.putFloat(f5);
            beginItem.putFloat(0.0F);
            beginItem.putFloat(0.0F);
            beginItem.putFloat(0.0F);
            this.endItem();
        }
    }
}
