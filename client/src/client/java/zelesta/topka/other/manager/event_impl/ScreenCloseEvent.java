package zelesta.topka.other.manager.event_impl;

import lombok.AllArgsConstructor;
import lombok.Getter;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.gui.screen.Screen;
import zelesta.topka.other.manager.events.CancellableEvent;

@Environment(EnvType.CLIENT)
@Getter
@AllArgsConstructor
public class ScreenCloseEvent extends CancellableEvent {
    private Screen screen;
    private int windowId;
}
