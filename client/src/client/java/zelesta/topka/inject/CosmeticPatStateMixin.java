package zelesta.topka.inject;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.render.entity.state.LivingEntityRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import zelesta.topka.features.cosmetic.patpat.PatPatHandState;

@Environment(EnvType.CLIENT)
@Mixin({LivingEntityRenderState.class})
public class CosmeticPatStateMixin implements PatPatHandState {
    @Unique
    private int zelesta$patEntityId = -1;

    @Override
    public int zelesta$getPatEntityId() {
        return this.zelesta$patEntityId;
    }

    @Override
    public void zelesta$setPatEntityId(int zelestapatEntityId) {
        this.zelesta$patEntityId = zelestapatEntityId;
    }
}
