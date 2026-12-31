package zelesta.hud.render;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.textures.GpuTextureView;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.GpuSampler;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.render.BufferBuilder;
import net.minecraft.client.texture.AbstractTexture;
import net.minecraft.util.Identifier;
import org.joml.Matrix4f;
import zelesta.hud.render.gpu.BlendMode;
import zelesta.hud.render.gpu.GuiDraws;
import zelesta.hud.render.gpu.MineeShader;
import zelesta.hud.render.style.Corners;
import zelesta.hud.util.ArgbUtil;

@Environment(EnvType.CLIENT)
public final class ImageBatch {
    private static final float[] RADII = new float[4];
    private static final float[] CORNER_SHAPES = new float[4];

    private ImageBatch() {
    }

    public static void renderPreparedDraws(
        DrawContext context,
        AbstractTexture abstractTexture,
        float f,
        float f2,
        float f3,
        float f4,
        float f5,
        float f6,
        float f7,
        float f8,
        Corners corners,
        float f9
    ) {
        tinted(context, abstractTexture, f, f2, f3, f4, f5, f6, f7, f8, corners, f9, -1, -1);
    }

    public static void tinted(
        DrawContext context,
        AbstractTexture abstractTexture,
        float f,
        float f2,
        float f3,
        float f4,
        float f5,
        float f6,
        float f7,
        float f8,
        Corners corners,
        float f9,
        int i,
        int i2
    ) {
        if (abstractTexture != null && abstractTexture.getGlTextureView() != null) {
            GpuSampler gpuSampler = abstractTexture.getSampler() != null ? abstractTexture.getSampler() : RenderSystem.getSamplerCache().get(FilterMode.LINEAR);
            drawImage(context, abstractTexture.getGlTextureView(), gpuSampler, f, f2, f3, f4, f5, f6, f7, f8, corners, f9, i, i2);
        }
    }

    public static void renderPreparedDraws(
        DrawContext context,
        GpuTextureView gpuTextureView,
        GpuSampler gpuSampler,
        float f,
        float f2,
        float f3,
        float f4,
        float f5,
        float f6,
        float f7,
        float f8,
        Corners corners,
        float f9
    ) {
        drawImage(context, gpuTextureView, gpuSampler, f, f2, f3, f4, f5, f6, f7, f8, corners, f9, -1, -1);
    }

    private static void drawImage(
        DrawContext context,
        GpuTextureView gpuTextureView,
        GpuSampler gpuSampler,
        float f,
        float f2,
        float f3,
        float f4,
        float x,
        float y,
        float u,
        float v,
        Corners corners,
        float f5,
        int i,
        int i2
    ) {
        MineeShader roundedImage = Shaders.roundedImage();
        if (!(u <= 0.0F) && !(v <= 0.0F) && !(f5 <= 0.001F)) {
            corners.writeRadii(RADII, 0);
            corners.writeShapes(CORNER_SHAPES, 0);
            roundedImage.safeGetUniform("Size").setter(u, v);
            roundedImage.safeGetUniform("Radius").setter(RADII[0], RADII[1], RADII[2], RADII[3]);
            roundedImage.safeGetUniform("Corner").setter(CORNER_SHAPES[0], CORNER_SHAPES[1], CORNER_SHAPES[2], CORNER_SHAPES[3]);
            roundedImage.safeGetUniform("UvRect").setter(f, f2, f3, f4);
            roundedImage.setSampler("Sampler0", gpuTextureView, gpuSampler);
            int argb = ArgbUtil.fade(i, f5);
            int argb2 = ArgbUtil.fade(i2, f5);
            int argb3 = i == i2 ? argb : ArgbUtil.lerp(argb, argb2, 0.5F);
            Matrix4f matrix = GuiDraws.pose(context);
            BufferBuilder bufferBuilder = GuiDraws.beginPhase(roundedImage);
            bufferBuilder.vertex(matrix, x, y, 0.0F).texture(0.0F, 0.0F).color(argb);
            bufferBuilder.vertex(matrix, x, y + v, 0.0F).texture(0.0F, v).color(argb3);
            bufferBuilder.vertex(matrix, x + u, y + v, 0.0F).texture(u, v).color(argb2);
            bufferBuilder.vertex(matrix, x + u, y, 0.0F).texture(u, 0.0F).color(argb3);
            GuiDraws.add(context, roundedImage, BlendMode.NORMAL, bufferBuilder);
        }
    }

    public static void playerFace(DrawContext context, Identifier id, float f, float f2, float f3, Corners corners, float f4) {
        AbstractTexture texture = MinecraftClient.getInstance().getTextureManager().getTexture(id);
        renderPreparedDraws(context, texture, 0.125F, 0.125F, 0.25F, 0.25F, f, f2, f3, f3, corners, f4);
        renderPreparedDraws(context, texture, 0.625F, 0.125F, 0.75F, 0.25F, f, f2, f3, f3, corners, f4);
    }
}
