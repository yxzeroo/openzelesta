package zelesta.topka.other.manager.event_impl;

import lombok.AllArgsConstructor;
import lombok.Getter;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.gui.DrawContext;
import zelesta.topka.other.manager.events.Event;

@Environment(EnvType.CLIENT)
@Getter
@AllArgsConstructor
public class EventDisplay extends Event {
    private DrawContext drawContext;
    private float partialTicks;
}
