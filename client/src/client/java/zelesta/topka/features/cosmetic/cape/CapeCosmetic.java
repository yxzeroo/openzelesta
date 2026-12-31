package zelesta.topka.features.cosmetic.cape;

import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.vertex.VertexFormat.DrawMode;
import java.util.List;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.RenderLayers;
import net.minecraft.client.render.RenderSetup;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.util.Identifier;
import zelesta.topka.features.cosmetic.AnimatedStrip;
import zelesta.topka.features.cosmetic.Cosmetic;
import zelesta.topka.features.cosmetic.CosmeticResources;
import zelesta.topka.features.cosmetic.CosmeticSlot;

@Environment(EnvType.CLIENT)
public final class CapeCosmetic implements Cosmetic {
    private static final String CAPE_STARFIELD = "cape_starfield";
    private static final String CAPE_HOLY = "cape_holy";
    private static final Identifier WHITE_TEXTURE = Identifier.ofVanilla("textures/block/white_concrete.png");
    public static final List<CapeCosmetic> ALL = List.of(
        new CapeCosmetic("black_smile", "Black Smile", AnimatedStrip.STATIC, null),
        new CapeCosmetic("sunset", "Sunset", AnimatedStrip.STATIC, null),
        new CapeCosmetic("nebula", "Nebula", AnimatedStrip.STATIC, null),
        new CapeCosmetic("phantom", "Phantom", AnimatedStrip.STATIC, null),
        new CapeCosmetic("cosmos", "Cosmos", AnimatedStrip.STATIC, CAPE_STARFIELD),
        new CapeCosmetic("holy", "Holy", AnimatedStrip.STATIC, CAPE_HOLY),
        new CapeCosmetic("dancing_cat", "Dancing Cat", new AnimatedStrip(19, 100L), null)
    );
    private final String key;
    private final String displayName;
    public final Identifier texture;
    public final AnimatedStrip strip;
    public final String shader;
    public final RenderLayer shaderLayer;

    private CapeCosmetic(String key2, String displayName, AnimatedStrip strip2, String shader) {
        this.key = key2;
        this.displayName = displayName;
        this.texture = CosmeticResources.id("textures/cosmetic/capes/" + key2 + ".png");
        this.strip = strip2;
        this.shader = shader;
        this.shaderLayer = shader == null ? null : createShaderLayer(shader);
    }

    public RenderLayer layer() {
        return this.shaderLayer != null ? this.shaderLayer : RenderLayers.entityTranslucent(this.texture);
    }

    public RenderLayer outlineLayer() {
        return RenderLayers.entityTranslucent(this.shaderLayer != null ? WHITE_TEXTURE : this.texture);
    }

    private static RenderLayer createShaderLayer(String text) {
        RenderPipeline renderPipeline = RenderPipelines.register(
            RenderPipeline.builder(RenderPipelines.TRANSFORMS_AND_PROJECTION_SNIPPET, RenderPipelines.GLOBALS_SNIPPET)
                .withLocation(CosmeticResources.id("pipeline/" + text))
                .withVertexShader(CosmeticResources.id("core/cape_shader"))
                .withFragmentShader(CosmeticResources.id("core/" + text))
                .withVertexFormat(VertexFormats.POSITION_COLOR, DrawMode.QUADS)
                .withBlend(BlendFunction.TRANSLUCENT)
                .withCull(false)
                .build()
        );
        return RenderLayer.of("zelesta_" + text, RenderSetup.builder(renderPipeline).translucent().build());
    }

    @Override
    public String key() {
        return this.key;
    }

    @Override
    public String displayName() {
        return this.displayName;
    }

    @Override
    public CosmeticSlot slot() {
        return CosmeticSlot.CAPES;
    }
}
