package zelesta.topka.other.manager.event_impl;

import lombok.Getter;
import lombok.Setter;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import zelesta.topka.other.manager.events.CancellableEvent;

@Environment(EnvType.CLIENT)
@Getter
@Setter
public class SwingDurationEvent extends CancellableEvent {
    private float animation;
}
