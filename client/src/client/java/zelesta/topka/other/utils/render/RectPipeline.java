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
public class RectPipeline extends WidgetPipeline {
    private static final Identifier PIPELINE_ID = Identifier.of("client", "pipeline/rect");
    private static final Identifier VERTEX_SHADER_ID = Identifier.of("client", "core/rect");
    private static final Identifier FRAGMENT_SHADER_ID = Identifier.of("client", "core/rect");
    private static final RenderPipeline PIPELINE = RenderPipelines.register(
        RenderPipeline.builder(RenderPipelines.TRANSFORMS_AND_PROJECTION_SNIPPET)
            .withLocation(PIPELINE_ID)
            .withVertexShader(VERTEX_SHADER_ID)
            .withFragmentShader(FRAGMENT_SHADER_ID)
            .withVertexFormat(VertexFormats.EMPTY, DrawMode.TRIANGLES)
            .withUniform("RectData", UniformType.UNIFORM_BUFFER)
            .withBlend(BlendFunction.TRANSLUCENT)
            .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
            .withDepthWrite(false)
            .withCull(false)
            .build()
    );
    private static final int MAX_ITEMS = 64;
    private static final int ITEM_BYTES = 224;
    private static final int UNIFORM_BUFFER_COUNT = 96;
    private final int[] gridColors = new int[9];

    public RectPipeline() {
        super("rect", PIPELINE, "RectData", MAX_ITEMS, ITEM_BYTES, UNIFORM_BUFFER_COUNT);
    }

    @Override
    public int batchLayer() {
        return 0;
    }

    public void drawRect(float f, float f2, float f3, float f4, int i, float f5) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.getFramebuffer() != null) {
            for (int j = 0; j < 9; j++) {
                this.gridColors[j] = i;
            }

            this.addRect(f, f2, f3, f4, f, f2, f3, f4, 0.0F, f5, f5, f5, f5, 0.0F, 0.0F, 1.0F, 0);
            this.endItem();
        }
    }

    public void drawRect(float f, float f2, float f3, float f4, int[] ints, float[] floats) {
        this.drawRect(f, f2, f3, f4, ints, floats, 0.0F);
    }

    public void drawRect(float f, float f2, float f3, float f4, int[] ints, float[] floats, float f5) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.getFramebuffer() != null) {
            this.spreadColors(ints);
            this.addRect(
                f, f2, f3, f4, f, f2, f3, f4, f5, floats[0], floats[1], floats[2], floats[3], 0.0F, 0.0F, 1.0F, 0
            );
            this.endItem();
        }
    }

    public void drawGlow(float f, float f2, float f3, float f4, int i, float f5, float f6, float f7, float f8) {
        if (!(f3 <= 0.0F) && !(f4 <= 0.0F) && !(f6 <= 0.0F) && !(f7 <= 0.0F)) {
            MinecraftClient client = MinecraftClient.getInstance();
            if (client.getFramebuffer() != null) {
                for (int j = 0; j < 9; j++) {
                    this.gridColors[j] = i;
                }

                float f9 = Math.max(0.5F, f6);
                this.addRect(
                    f - f9,
                    f2 - f9,
                    f3 + f9 * 2.0F,
                    f4 + f9 * 2.0F,
                    f,
                    f2,
                    f3,
                    f4,
                    0.0F,
                    f5,
                    f5,
                    f5,
                    f5,
                    f6,
                    f7,
                    f8,
                    i
                );
                this.endItem();
            }
        }
    }

    public void drawGlow(float f, float f2, float f3, float f4, int i, float[] floats, float f5, float f6) {
        this.drawGlow(f, f2, f3, f4, i, floats, f5, f6, 1.0F);
    }

    public void drawGlow(float f, float f2, float f3, float f4, int i, float[] floats, float f5, float f6, float f7) {
        if (!(f3 <= 0.0F) && !(f4 <= 0.0F) && !(f5 <= 0.0F) && !(f6 <= 0.0F)) {
            MinecraftClient client = MinecraftClient.getInstance();
            if (client.getFramebuffer() != null) {
                for (int j = 0; j < 9; j++) {
                    this.gridColors[j] = i;
                }

                float f8 = Math.max(0.5F, f5);
                this.addRect(
                    f - f8,
                    f2 - f8,
                    f3 + f8 * 2.0F,
                    f4 + f8 * 2.0F,
                    f,
                    f2,
                    f3,
                    f4,
                    0.0F,
                    floats[0],
                    floats[1],
                    floats[2],
                    floats[3],
                    f5,
                    f6,
                    f7,
                    i
                );
                this.endItem();
            }
        }
    }

    private void spreadColors(int[] ints) {
        if (ints.length == 1) {
            for (int i = 0; i < 9; i++) {
                this.gridColors[i] = ints[0];
            }
        } else if (ints.length == 4) {
            this.gridColors[0] = ints[0];
            this.gridColors[1] = this.averageColor(ints[0], ints[1]);
            this.gridColors[2] = ints[1];
            this.gridColors[3] = this.averageColor(ints[0], ints[3]);
            this.gridColors[4] = this.averageColor(ints[0], ints[1], ints[2], ints[3]);
            this.gridColors[5] = this.averageColor(ints[1], ints[2]);
            this.gridColors[6] = ints[3];
            this.gridColors[7] = this.averageColor(ints[3], ints[2]);
            this.gridColors[8] = ints[2];
        } else if (ints.length >= 9) {
            System.arraycopy(ints, 0, this.gridColors, 0, 9);
        } else {
            for (int j = 0; j < 9; j++) {
                this.gridColors[j] = ints[j % ints.length];
            }
        }
    }

    private int averageColor(int... ints) {
        int i = 0;
        int i2 = 0;
        int i3 = 0;
        int i4 = 0;

        for (int i5 : ints) {
            i4 += i5 >> 24 & 0xFF;
            i += i5 >> 16 & 0xFF;
            i2 += i5 >> 8 & 0xFF;
            i3 += i5 & 0xFF;
        }

        int length = ints.length;
        return i4 / length << 24 | i / length << 16 | i2 / length << 8 | i3 / length;
    }

    private void addRect(
        float f,
        float f2,
        float f3,
        float f4,
        float f5,
        float f6,
        float f7,
        float f8,
        float f9,
        float f10,
        float f11,
        float f12,
        float f13,
        float f14,
        float f15,
        float f16,
        int i
    ) {
        ByteBuffer beginItem = this.beginItem();
        beginItem.putFloat(f);
        beginItem.putFloat(f2);
        beginItem.putFloat(f3);
        beginItem.putFloat(f4);
        beginItem.putFloat(f10);
        beginItem.putFloat(f11);
        beginItem.putFloat(f12);
        beginItem.putFloat(f13);

        for (int j = 0; j < 9; j++) {
            int i2 = this.gridColors[j];
            float f17 = (i2 >> 24 & 0xFF) / 255.0F;
            float f18 = (i2 >> 16 & 0xFF) / 255.0F;
            float f19 = (i2 >> 8 & 0xFF) / 255.0F;
            float f20 = (i2 & 0xFF) / 255.0F;
            beginItem.putFloat(f18);
            beginItem.putFloat(f19);
            beginItem.putFloat(f20);
            beginItem.putFloat(f17);
        }

        beginItem.putFloat(f5);
        beginItem.putFloat(f6);
        beginItem.putFloat(f7);
        beginItem.putFloat(f8);
        beginItem.putFloat(f14);
        beginItem.putFloat(f15);
        beginItem.putFloat(Math.max(0.05F, f16));
        beginItem.putFloat(f9);
        beginItem.putFloat((i >> 16 & 0xFF) / 255.0F);
        beginItem.putFloat((i >> 8 & 0xFF) / 255.0F);
        beginItem.putFloat((i & 0xFF) / 255.0F);
        beginItem.putFloat((i >> 24 & 0xFF) / 255.0F);
    }
}
