package zelesta.topka.other.manager.event_impl;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import zelesta.topka.other.manager.events.Event;

@Environment(EnvType.CLIENT)
public class EventKey extends Event {
    private int key;

    public EventKey(int key2) {
        this.key = key2;
    }

    public int getKey() {
        return this.key;
    }

    public void setKey(int key2) {
        this.key = key2;
    }
}
