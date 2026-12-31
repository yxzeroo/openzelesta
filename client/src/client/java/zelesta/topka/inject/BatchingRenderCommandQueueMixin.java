package zelesta.topka.inject;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.render.command.BatchingRenderCommandQueue;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.render.command.RenderCommandQueue;
import org.spongepowered.asm.mixin.Mixin;

@Environment(EnvType.CLIENT)
@Mixin({BatchingRenderCommandQueue.class})
public abstract class BatchingRenderCommandQueueMixin implements OrderedRenderCommandQueue {
    @Override
    public RenderCommandQueue getBatchingQueue(int order) {
        return this;
    }
}
