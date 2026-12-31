package zelesta.topka.other.manager.event_impl;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.gui.DrawContext;

@Environment(EnvType.CLIENT)
public class EventDisplayOverlay extends EventDisplay {
    public EventDisplayOverlay(DrawContext context, float partialTicks) {
        super(context, partialTicks);
    }
}
