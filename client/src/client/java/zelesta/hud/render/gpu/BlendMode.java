package zelesta.hud.render.gpu;

import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.platform.DestFactor;
import com.mojang.blaze3d.platform.SourceFactor;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import org.jetbrains.annotations.Nullable;

@Environment(EnvType.CLIENT)
public enum BlendMode {
    NORMAL(BlendFunction.TRANSLUCENT),
    PREMULTIPLIED(BlendFunction.TRANSLUCENT_PREMULTIPLIED_ALPHA),
    ADDITIVE(new BlendFunction(SourceFactor.SRC_ALPHA, DestFactor.ONE, SourceFactor.ZERO, DestFactor.ONE)),
    ADDITIVE_PREMULTIPLIED(new BlendFunction(SourceFactor.ONE, DestFactor.ONE, SourceFactor.ZERO, DestFactor.ONE)),
    LIGHTNING(BlendFunction.LIGHTNING),
    OVERLAY(BlendFunction.OVERLAY),
    REPLACE(null);

    @Nullable
    private final BlendFunction function;

    private BlendMode(@Nullable BlendFunction function2) {
        this.function = function2;
    }

    @Nullable
    public BlendFunction function() {
        return this.function;
    }
}
