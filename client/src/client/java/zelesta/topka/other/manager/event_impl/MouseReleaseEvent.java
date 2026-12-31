package zelesta.topka.other.manager.event_impl;

import lombok.Getter;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.gui.screen.Screen;
import zelesta.topka.other.manager.events.Event;

@Environment(EnvType.CLIENT)
@Getter
public class MouseReleaseEvent extends Event {
    private final double mouseX;
    private final double mouseY;
    private final int button;
    private final Screen screen;

    public MouseReleaseEvent(double mouseX, double mouseY, int button, Screen screen) {
        this.mouseX = mouseX;
        this.mouseY = mouseY;
        this.button = button;
        this.screen = screen;
    }
}
