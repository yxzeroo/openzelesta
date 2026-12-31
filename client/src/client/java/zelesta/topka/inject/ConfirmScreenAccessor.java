package zelesta.topka.inject;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.gui.screen.ConfirmScreen;
import net.minecraft.text.Text;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Environment(EnvType.CLIENT)
@Mixin({ConfirmScreen.class})
public interface ConfirmScreenAccessor {
    @Accessor("message")
    Text zelesta$getMessage();
}
