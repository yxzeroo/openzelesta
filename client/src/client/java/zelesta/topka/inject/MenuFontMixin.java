package zelesta.topka.inject;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.text.StyleSpriteSource;
import net.minecraft.text.StyleSpriteSource.Font;
import net.minecraft.util.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import zelesta.topka.other.screen.MenuFrame;

@Environment(EnvType.CLIENT)
@Mixin({TextRenderer.class})
public abstract class MenuFontMixin {
    @Unique
    private static final StyleSpriteSource MENU_FONT = new Font(Identifier.of("zelesta", "sf_menu"));

    @ModifyVariable(
        method = {"getGlyphs(Lnet/minecraft/text/StyleSpriteSource;)Lnet/minecraft/client/font/GlyphProvider;"},
        at = @At("HEAD"),
        argsOnly = true,
        require = 1
    )
    private StyleSpriteSource zelesta$menuFont(StyleSpriteSource styleSpriteSource) {
        return StyleSpriteSource.DEFAULT.equals(styleSpriteSource) && MenuFrame.menuText() ? MENU_FONT : styleSpriteSource;
    }
}
