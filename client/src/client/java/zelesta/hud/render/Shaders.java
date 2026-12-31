package zelesta.hud.render;

import com.mojang.blaze3d.vertex.VertexFormat.DrawMode;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.render.VertexFormats;
import zelesta.hud.render.gpu.MineeShader;

@Environment(EnvType.CLIENT)
public final class Shaders {
    private static final DrawMode QUADS = DrawMode.QUADS;
    private static final MineeShader surface = MineeShader.create("surface", VertexFormats.POSITION_TEXTURE_COLOR, QUADS);
    private static final MineeShader liquidGlass = MineeShader.create("liquid_glass", VertexFormats.POSITION_TEXTURE_COLOR, QUADS);
    private static final MineeShader TEXT = MineeShader.create("sdf_text", VertexFormats.POSITION_TEXTURE_COLOR, QUADS);
    private static final MineeShader kawaseDown = MineeShader.create("kawase_down", VertexFormats.POSITION, QUADS);
    private static final MineeShader kawaseUp = MineeShader.create("kawase_up", VertexFormats.POSITION, QUADS);
    private static final MineeShader roundedImage = MineeShader.create("rounded_image", VertexFormats.POSITION_TEXTURE_COLOR, QUADS);

    private Shaders() {
    }

    public static void register() {
    }

    public static MineeShader surface() {
        return surface;
    }

    public static MineeShader liquidGlass() {
        return liquidGlass;
    }

    public static MineeShader text() {
        return TEXT;
    }

    public static MineeShader kawaseDown() {
        return kawaseDown;
    }

    public static MineeShader roundedImage() {
        return roundedImage;
    }

    public static MineeShader kawaseUp() {
        return kawaseUp;
    }
}
