package zelesta.topka.other.manager.event_impl;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.Setter;
import lombok.experimental.Accessors;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import zelesta.topka.other.manager.events.CancellableEvent;

@Environment(EnvType.CLIENT)
@Getter
@Setter
@AllArgsConstructor
@Accessors(fluent = true)
public class MotionEvent extends CancellableEvent {
    private double x;
    private double y;
    private double z;
    private double yaw;
    private double pitch;
    private boolean ground;
}
