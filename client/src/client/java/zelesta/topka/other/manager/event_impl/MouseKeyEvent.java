package zelesta.topka.other.manager.event_impl;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.gui.screen.Screen;
import zelesta.topka.other.manager.events.Event;

@Environment(EnvType.CLIENT)
public class MouseKeyEvent extends Event {
    private final int key;
    private final int action;
    private final int modifiers;
    private final Screen screen;
    private double mouseX;
    private double mouseY;

    public MouseKeyEvent(int key2, int action2, int modifiers, Screen screen, double mouseX, double mouseY) {
        this.key = key2;
        this.action = action2;
        this.modifiers = modifiers;
        this.screen = screen;
        this.mouseX = mouseX;
        this.mouseY = mouseY;
    }

    public int getKey() {
        return this.key;
    }

    public double getMouseX() {
        return this.mouseX;
    }

    public double getMouseY() {
        return this.mouseY;
    }

    public int getButton() {
        return this.key;
    }

    public int getAction() {
        return this.action;
    }

    public int getModifiers() {
        return this.modifiers;
    }

    public Screen getScreen() {
        return this.screen;
    }
}
