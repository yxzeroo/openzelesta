package zelesta.hud.render.gpu;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.ScreenRect;
import net.minecraft.client.gui.render.state.SimpleGuiElementRenderState;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.texture.TextureSetup;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix3x2f;
import zelesta.topka.inject.DrawContextAccessor;

@Environment(EnvType.CLIENT)
public record TexturedQuadState(
    Matrix3x2f pose, float x0, float y0, float x1, float y1, int getColor, @Nullable ScreenRect scissorArea, @Nullable ScreenRect bounds
) implements SimpleGuiElementRenderState {
    public static void add(DrawContext context, float x02, float y02, float x12, float y12, int getColor) {
        Matrix3x2f matrix = new Matrix3x2f(context.getMatrices());
        ScreenRect scissorArea = ((DrawContextAccessor)context).night$scissorStack().peekLast();
        int sameAxis = (int)Math.floor(x02);
        int otherAxis = (int)Math.floor(y02);
        ScreenRect other = new ScreenRect(sameAxis, otherAxis, Math.max(1, (int)Math.ceil(x12) - sameAxis), Math.max(1, (int)Math.ceil(y12) - otherAxis))
            .transform(matrix);
        ScreenRect bounds = scissorArea != null ? scissorArea.intersection(other) : other;
        if (bounds != null) {
            context.state.addSimpleElement(new TexturedQuadState(matrix, x02, y02, x12, y12, getColor, scissorArea, bounds));
        }
    }

    @Override
    public void setupVertices(VertexConsumer vertices) {
        vertices.vertex(this.pose, this.x0, this.y0).color(this.getColor);
        vertices.vertex(this.pose, this.x0, this.y1).color(this.getColor);
        vertices.vertex(this.pose, this.x1, this.y1).color(this.getColor);
        vertices.vertex(this.pose, this.x1, this.y0).color(this.getColor);
    }

    @Override
    public RenderPipeline pipeline() {
        return RenderPipelines.GUI;
    }

    @Override
    public TextureSetup textureSetup() {
        return TextureSetup.empty();
    }
}
