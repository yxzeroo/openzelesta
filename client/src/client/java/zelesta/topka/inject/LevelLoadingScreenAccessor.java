package zelesta.topka.inject;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.gui.screen.world.LevelLoadingScreen;
import net.minecraft.client.gui.screen.world.LevelLoadingScreen.WorldEntryReason;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Environment(EnvType.CLIENT)
@Mixin({LevelLoadingScreen.class})
public interface LevelLoadingScreenAccessor {
    @Accessor("loadProgress")
    float zelesta$getLoadProgress();

    @Accessor("reason")
    WorldEntryReason zelesta$getReason();
}
