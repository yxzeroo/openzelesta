package zelesta.topka.inject;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.gui.render.GuiRenderer;
import net.minecraft.client.render.GameRenderer;
import net.minecraft.client.render.fog.FogRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Environment(EnvType.CLIENT)
@Mixin({GameRenderer.class})
public interface GameRendererInvoker {
    @Accessor("guiRenderer")
    GuiRenderer zelesta$guiRenderer();

    @Accessor("fogRenderer")
    FogRenderer zelesta$fogRenderer();
}
