package zelesta.topka.other.screen;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.render.state.GuiRenderState;
import net.minecraft.client.gui.render.state.TextGuiElementRenderState;
import net.minecraft.client.render.BufferBuilder;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.text.OrderedText;
import net.minecraft.text.StyleSpriteSource;
import net.minecraft.text.TextColor;
import net.minecraft.util.Identifier;
import org.joml.Matrix3x2fc;
import org.joml.Matrix4f;
import zelesta.engine.Client;
import zelesta.hud.render.Shaders;
import zelesta.hud.render.gpu.BlendMode;
import zelesta.hud.render.gpu.GuiDraws;
import zelesta.hud.render.gpu.MineeShader;
import zelesta.hud.render.gpu.TextureImage;
import zelesta.topka.other.utils.render.font.Font;
import zelesta.topka.other.utils.render.font.Fonts;
import zelesta.topka.other.utils.render.font.Glyph;

@Environment(EnvType.CLIENT)
public final class MenuText {
    private static final float FONT_SIZE = 10.0F;
    private static final float CENTER_OFFSET_Y = 4.0F;
    private static final float EDGE_SOFTNESS = 0.75F;
    private static final Identifier TEXTURE_ID = Identifier.of("zelesta", "font/menu_sf_medium");
    private static TextureImage textureImage;

    private MenuText() {
    }

    public static boolean draw(GuiRenderState guiRenderState, TextGuiElementRenderState textGuiElementRenderState) {
        OrderedText orderedText = textGuiElementRenderState.orderedText;
        int color = textGuiElementRenderState.color;
        if (!orderedText.accept((i, style, i2) -> StyleSpriteSource.DEFAULT.equals(style.getFont()))) {
            return false;
        } else {
            Font font = Client.get().render2D().getFontRenderer().getFont(Fonts.sf_medium.getName());
            if (font == null) {
                return false;
            } else {
                font.ensureLoaded();
                if (font.getGlyphCount() != 0 && font.getTextureObject() != null) {
                    boolean[] flags = new boolean[]{false};
                    boolean[] flags2 = new boolean[]{false};
                    orderedText.accept((i3, style2, i4) -> {
                        if (font.hasGlyph(i4)) {
                            flags[0] = true;
                        } else if (!Character.isWhitespace(i4)) {
                            flags2[0] = true;
                        }

                        return true;
                    });
                    if (!flags[0]) {
                        return false;
                    } else if (color >>> 24 == 0) {
                        return !flags2[0];
                    } else {
                        float f = FONT_SIZE / font.getFontSize();
                        float f2 = snapToPixel(textGuiElementRenderState.y + CENTER_OFFSET_Y - font.getLineHeight() * f / 2.0F, textGuiElementRenderState.matrix);
                        MineeShader shader = Shaders.text();
                        Matrix4f matrix = GuiDraws.pose(textGuiElementRenderState.matrix);
                        BufferBuilder bufferBuilder = GuiDraws.beginPhase(shader);
                        float[] floats = new float[]{textGuiElementRenderState.x};
                        orderedText.accept((i5, style3, i6) -> {
                            if (!font.hasGlyph(i6)) {
                                floats[0] += textGuiElementRenderState.textRenderer.getWidth(Character.toString(i6));
                                return true;
                            } else {
                                Glyph glyph = font.getGlyph(i6);
                                TextColor color2 = style3.getColor();
                                int argb = color2 == null ? color : color & 0xFF000000 | color2.getRgb();
                                if (glyph.width > 0.0F) {
                                    float x = floats[0] + glyph.xOffset * f;
                                    float y = f2 + glyph.yOffset * f;
                                    float x2 = x + glyph.width * f;
                                    float y2 = y + glyph.height * f;
                                    bufferBuilder.vertex(matrix, x, y, 0.0F).texture(glyph.u0, glyph.v0).color(argb);
                                    bufferBuilder.vertex(matrix, x, y2, 0.0F).texture(glyph.u0, glyph.v1).color(argb);
                                    bufferBuilder.vertex(matrix, x2, y2, 0.0F).texture(glyph.u1, glyph.v1).color(argb);
                                    bufferBuilder.vertex(matrix, x2, y, 0.0F).texture(glyph.u1, glyph.v0).color(argb);
                                }

                                floats[0] += glyph.xAdvance * f;
                                return true;
                            }
                        });
                        shader.safeGetUniform("DistPerTexel").setter(EDGE_SOFTNESS / font.getDistanceRange());
                        shader.setSampler("Sampler0", distanceTexture(font));
                        GuiDraws.add(guiRenderState, textGuiElementRenderState.clipBounds, shader, BlendMode.NORMAL, bufferBuilder, null);
                        return !flags2[0];
                    }
                } else {
                    return false;
                }
            }
        }
    }

    private static TextureImage distanceTexture(Font font) {
        if (textureImage == null) {
            NativeImage image = font.getTextureObject().getImage();
            NativeImage nativeImage = new NativeImage(image.getWidth(), image.getHeight(), false);

            for (int i = 0; i < image.getHeight(); i++) {
                for (int j = 0; j < image.getWidth(); j++) {
                    int colorArgb = image.getColorArgb(j, i);
                    int i2 = median(colorArgb >> 16 & 0xFF, colorArgb >> 8 & 0xFF, colorArgb & 0xFF);
                    nativeImage.setColorArgb(j, i, 0xFF000000 | i2 << 16 | i2 << 8 | i2);
                }
            }

            textureImage = new TextureImage("menu sf medium", nativeImage).filter(true, false);
            MinecraftClient.getInstance().getTextureManager().registerTexture(TEXTURE_ID, textureImage);
        }

        return textureImage;
    }

    private static float snapToPixel(float f, Matrix3x2fc matrix3x2fc) {
        float scaleFactor = MinecraftClient.getInstance().getWindow().getScaleFactor();
        float f2 = (matrix3x2fc.m21() + f * matrix3x2fc.m11()) * scaleFactor;
        return (Math.round(f2) / scaleFactor - matrix3x2fc.m21()) / matrix3x2fc.m11();
    }

    private static int median(int i, int i2, int i3) {
        return Math.max(Math.min(i, i2), Math.min(Math.max(i, i2), i3));
    }
}
