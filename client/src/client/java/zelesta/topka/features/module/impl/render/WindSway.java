package zelesta.topka.features.module.impl.render;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gl.UniformType;
import net.minecraft.util.Identifier;
import zelesta.topka.features.module.api.Category;
import zelesta.topka.features.module.api.Module;
import zelesta.topka.features.module.api.ModuleInfo;
import zelesta.topka.features.module.api.settings.impl.BooleanSetting;
import zelesta.topka.features.module.api.settings.impl.SliderSetting;
import zelesta.topka.other.utils.other.Instance;
import zelesta.topka.other.utils.render.WindParams;

@ModuleInfo(
    name = "Wind Sway",
    desc = "Windy foliage sway",
    category = Category.RENDER
)
@Environment(EnvType.CLIENT)
public class WindSway extends Module {
    public static final RenderPipeline SOLID_PIPELINE = RenderPipelines.register(
        RenderPipeline.builder(RenderPipelines.TERRAIN_SNIPPET)
            .withLocation(Identifier.of("client", "pipeline/wind_solid_terrain"))
            .withVertexShader(Identifier.of("client", "core/terrain_wind"))
            .withUniform("WindParams", UniformType.UNIFORM_BUFFER)
            .build()
    );
    public static final RenderPipeline CUTOUT_PIPELINE = RenderPipelines.register(
        RenderPipeline.builder(RenderPipelines.TERRAIN_SNIPPET)
            .withLocation(Identifier.of("client", "pipeline/wind_cutout_terrain"))
            .withVertexShader(Identifier.of("client", "core/terrain_wind"))
            .withUniform("WindParams", UniformType.UNIFORM_BUFFER)
            .withShaderDefine("ALPHA_CUTOUT", 0.5F)
            .build()
    );
    private static volatile boolean tagging;
    public final SliderSetting grass = new SliderSetting(this, "Grass strength", 1.0F, 0.0F, 3.0F, 0.05F);
    public final SliderSetting leaves = new SliderSetting(this, "Leaves strength", 0.6F, 0.0F, 3.0F, 0.05F);
    public final SliderSetting speed = new SliderSetting(this, "Wind speed", 1.0F, 0.1F, 3.0F, 0.05F);
    public final BooleanSetting gusts = new BooleanSetting(this, "Gusts", true);

    public static WindSway get() {
        return Instance.get(WindSway.class);
    }

    public static boolean tagging() {
        return tagging;
    }

    @Override
    protected void onEnable() {
        tagging = true;
        this.reloadChunks();
    }

    @Override
    protected void onDisable() {
        tagging = false;
        WindParams.reset();
        this.reloadChunks();
    }

    private void reloadChunks() {
        if (mc.worldRenderer != null && mc.world != null) {
            mc.worldRenderer.reload();
        }
    }
}
