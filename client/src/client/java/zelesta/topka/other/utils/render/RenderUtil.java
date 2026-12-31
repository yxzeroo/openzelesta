package zelesta.topka.other.utils.render;

import java.awt.Color;
import lombok.experimental.UtilityClass;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.util.Identifier;
import org.joml.Matrix4f;
import zelesta.engine.Client;
import zelesta.topka.other.utils.annotation.IMinecraft;
import zelesta.topka.other.utils.colors.ColorUtil;

@Environment(EnvType.CLIENT)
@UtilityClass
public class RenderUtil implements IMinecraft {
    @Environment(EnvType.CLIENT)
    @UtilityClass
    public static class Blur {
        public static void blur(float f, float f2, float f3, float f4, float f5, int i) {
            Draw2D.blur(f, f2, f3, f4, f5, i);
        }

        public static void blur(float f, float f2, float f3, float f4, float f5, float f6, int i) {
            Draw2D.blur(f, f2, f3, f4, f5, f6, i);
        }

        public static void blur(
            float f, float f2, float f3, float f4, float f5, float f6, float f7, float f8, float f9, int i
        ) {
            Draw2D.blur(f, f2, f3, f4, f5, f6, f7, f8, f9, i);
        }

        public static void glass(
            float f,
            float f2,
            float f3,
            float f4,
            float f5,
            float f6,
            int i,
            float f7,
            float f8,
            float f9,
            float f10
        ) {
            Draw2D.blur(f, f2, f3, f4, f5, f6, i);
        }

        public static void glass(float f, float f2, float f3, float f4, float f5, float f6, float f7, float f8) {
            Draw2D.blur(f, f2, f3, f4, f5, f6, 0);
        }

        public static void glass(
            float f,
            float f2,
            float f3,
            float f4,
            float f5,
            float f6,
            float f7,
            float f8,
            float f9,
            int i,
            float f10,
            float f11,
            float f12,
            float f13
        ) {
            Draw2D.glass(f, f2, f3, f4, f5, f6, f7, f8, f9, i);
        }
    }

    @Environment(EnvType.CLIENT)
    @UtilityClass
    public static class Textures {
        public static void texture(Identifier identifier, float f, float f2, float f3, float f4, int i) {
            Draw2D.texture(identifier, f, f2, f3, f4, 0.0F, 0.0F, 1.0F, 1.0F, i, 1.0F, 0.0F);
        }

        public static void texture(Identifier identifier, float f, float f2, float f3, float f4, float f5, int i) {
            Draw2D.texture(identifier, f, f2, f3, f4, 0.0F, 0.0F, 1.0F, 1.0F, i, f5, 0.0F);
        }

        public static void texture(Identifier identifier, float f, float f2, float f3, float f4, float f5, float f6, int i) {
            Draw2D.texture(identifier, f, f2, f3, f4, 0.0F, 0.0F, 1.0F, 1.0F, i, f5, f6);
        }

        public static void texture(
            Identifier identifier, float f, float f2, float f3, float f4, float f5, float f6, float f7, float f8, int i
        ) {
            Draw2D.texture(identifier, f, f2, f3, f4, f5, f6, f7, f8, i, 1.0F, 0.0F);
        }

        public static void texture(
            Identifier identifier,
            float f,
            float f2,
            float f3,
            float f4,
            float f5,
            float f6,
            float f7,
            float f8,
            int i,
            float f9
        ) {
            Draw2D.texture(identifier, f, f2, f3, f4, f5, f6, f7, f8, i, 1.0F, f9);
        }

        public static void texture(
            Identifier identifier,
            float f,
            float f2,
            float f3,
            float f4,
            float f5,
            float f6,
            float f7,
            float f8,
            int i,
            float f9,
            float f10
        ) {
            Draw2D.texture(identifier, f, f2, f3, f4, f5, f6, f7, f8, i, f9, f10);
        }

        public static void drawTexture(
            DrawContext context,
            Identifier identifier,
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
            int i
        ) {
            drawTexture(context, identifier, f, f2, f3, f4, f5, f6, f7, f8, f9, f10, i, 0.0F);
        }

        public static void drawTexture(
            DrawContext context,
            Identifier identifier,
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
            int i,
            float f11
        ) {
            float f12 = f5 / f9;
            float f13 = f6 / f10;
            float f14 = (f5 + f7) / f9;
            float f15 = (f6 + f8) / f10;
            Draw2D.texture(identifier, f, f2, f3, f4, f12, f13, f14, f15, i, 1.0F, f11);
        }

        public static void icon(Identifier id, float f, float f2, float f3, float f4, int i) {
            if (MinecraftClient.getInstance().getResourceManager().getResource(id).isPresent()) {
                texture(id, f, f2, f3, f3, 1.0F, f4, i);
            } else {
                float f5 = f3 * 0.3F;
                Shapes.rect(f + f5, f2 + f5, f3 - f5 * 2.0F, f3 - f5 * 2.0F, i, f4 * 0.5F);
            }
        }
    }

    @Environment(EnvType.CLIENT)
    @UtilityClass
    public static class Shapes {
        public static void outline(float f, float f2, float f3, float f4, float f5, int i) {
            Draw2D.outline(f, f2, f3, f4, f5, i);
        }

        public static void outline(float f, float f2, float f3, float f4, float f5, int i, float f6) {
            Draw2D.outline(f, f2, f3, f4, f5, i, f6);
        }

        public static void outline(
            float f, float f2, float f3, float f4, float f5, int i, float f6, float f7, float f8, float f9
        ) {
            Draw2D.outline(f, f2, f3, f4, f5, i, f6, f7, f8, f9);
        }

        public static void glassOutline(float f, float f2, float f3, float f4, float f5, float f6, float f7, float f8) {
            Draw2D.glassOutline(f, f2, f3, f4, f5, f6, f7, f8);
        }

        public static void glassOutline(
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
            float f11
        ) {
            Draw2D.glassOutline(f, f2, f3, f4, f5, f6, f7, f8, f9, f10, f11);
        }

        public static void rect(float f, float f2, float f3, float f4, int i) {
            Draw2D.rect(f, f2, f3, f4, i);
        }

        public static void rect(float f, float f2, float f3, float f4, int i, float f5) {
            Draw2D.rect(f, f2, f3, f4, i, f5);
        }

        public static void rect(float f, float f2, float f3, float f4, int i, float f5, float f6, float f7, float f8) {
            Draw2D.rect(f, f2, f3, f4, i, f5, f6, f7, f8);
        }

        public static void glow(float f, float f2, float f3, float f4, int i, float f5, float f6, float f7) {
        }

        public static void glow(float f, float f2, float f3, float f4, int i, float f5, float f6, float f7, float f8) {
        }

        public static void glow(
            float f,
            float f2,
            float f3,
            float f4,
            int i,
            float f5,
            float f6,
            float f7,
            float f8,
            float f9,
            float f10,
            float f11
        ) {
        }

        public static void clientRect(float f, float f2, float f3, float f4, float f5, float f6) {
            int color = ColorUtil.getColor(255, f5);
            gradientRect(
                f,
                f2,
                f3,
                f4,
                new int[]{
                    new Color(24, 25, 31, ColorUtil.alpha(color)).getRGB(),
                    new Color(30, 32, 37, ColorUtil.alpha(color)).getRGB(),
                    new Color(14, 15, 21, ColorUtil.alpha(color)).getRGB(),
                    new Color(13, 14, 20, ColorUtil.alpha(color)).getRGB()
                },
                f6
            );
        }

        public static void gradientRect(float f, float f2, float f3, float f4, int[] ints, float f5) {
            Draw2D.gradientRect(f, f2, f3, f4, ints, f5);
        }

        public static void gradientRect(
            float f, float f2, float f3, float f4, int[] ints, float f5, float f6, float f7, float f8
        ) {
            Draw2D.gradientRect(f, f2, f3, f4, ints, f5, f6, f7, f8);
        }

        public static void roundedCircleProgress(
            DrawContext context, float f, float f2, float f3, float f4, float f5, int i, int i2, int i3
        ) {
            f5 = Math.max(0.0F, Math.min(1.0F, f5));
            if (!(f3 <= 0.0F) && !(f4 <= 0.0F)) {
                Render2D render2D = Client.get().render2D();
                render2D.flushAll();
                render2D.getCircleProgressPipeline().draw(f, f2, f3, f4, 1.0F, i);
                if (f5 > 0.0F) {
                    render2D.getCircleProgressPipeline().draw(f, f2, f3, f4, f5, ColorUtil.overCol(i2, i3, 0.65F));
                }

                render2D.getCircleProgressPipeline().flush();
            }
        }
    }

    @Environment(EnvType.CLIENT)
    @UtilityClass
    public static class Matrices {
        public static final Matrix4f lastProjMat = new Matrix4f();
        public static final Matrix4f lastModMat = new Matrix4f();
        public static final Matrix4f lastWorldSpaceMatrix = new Matrix4f();
    }

    @Environment(EnvType.CLIENT)
    @UtilityClass
    public static class Unused {
    }
}
