package zelesta.topka.other.utils.render;

import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.vertex.VertexFormat.DrawMode;
import java.nio.ByteBuffer;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gl.UniformType;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.util.Identifier;

@Environment(EnvType.CLIENT)
final class RoundedWidgetPipeline extends WidgetPipeline {
    private static final Identifier SHADER_ID = Identifier.of("zelesta", "core/rounded_widget");
    private static final RenderPipeline PIPELINE = RenderPipelines.register(
        RenderPipeline.builder(RenderPipelines.TRANSFORMS_AND_PROJECTION_SNIPPET)
            .withLocation(Identifier.of("client", "pipeline/rounded_widget"))
            .withVertexShader(SHADER_ID)
            .withFragmentShader(SHADER_ID)
            .withVertexFormat(VertexFormats.EMPTY, DrawMode.TRIANGLES)
            .withUniform("WidgetData", UniformType.UNIFORM_BUFFER)
            .withBlend(BlendFunction.TRANSLUCENT)
            .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
            .withDepthWrite(false)
            .withCull(false)
            .build()
    );

    RoundedWidgetPipeline() {
        super("rounded_widget", PIPELINE, "WidgetData", 64, 64, 32);
    }

    void draw(float f, float f2, float f3, float f4, float f5, int i, int i2) {
        float f6 = Math.round(f * 2.0F);
        float f7 = Math.round(f2 * 2.0F);
        float f8 = Math.round((f + f3) * 2.0F) - f6;
        float f9 = Math.round((f2 + f4) * 2.0F) - f7;
        if (!(f8 <= 0.0F) && !(f9 <= 0.0F) && (i | i2) >>> 24 != 0) {
            ByteBuffer beginItem = this.beginItem();
            beginItem.putFloat(f6).putFloat(f7).putFloat(f8).putFloat(f9);
            beginItem.putFloat(Math.min(f5 * 2.0F, Math.min(f8, f9) * 0.5F));
            beginItem.putFloat(0.0F).putFloat(0.0F).putFloat(0.0F);
            putColor(beginItem, i);
            putColor(beginItem, i2);
            this.endItem();
        }
    }

    private static void putColor(ByteBuffer byteBuffer, int i) {
        byteBuffer.putFloat((i >> 16 & 0xFF) / 255.0F);
        byteBuffer.putFloat((i >> 8 & 0xFF) / 255.0F);
        byteBuffer.putFloat((i & 0xFF) / 255.0F);
        byteBuffer.putFloat((i >>> 24) / 255.0F);
    }
}
