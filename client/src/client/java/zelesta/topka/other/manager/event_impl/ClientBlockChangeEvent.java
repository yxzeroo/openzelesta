package zelesta.topka.other.manager.event_impl;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.block.BlockState;
import net.minecraft.util.math.BlockPos;
import zelesta.topka.other.manager.events.Event;

@Environment(EnvType.CLIENT)
public final class ClientBlockChangeEvent extends Event {
    public final BlockPos pos;
    public final BlockState before;
    public final BlockState after;

    public ClientBlockChangeEvent(BlockPos pos, BlockState before, BlockState after) {
        this.pos = pos;
        this.before = before;
        this.after = after;
    }
}
