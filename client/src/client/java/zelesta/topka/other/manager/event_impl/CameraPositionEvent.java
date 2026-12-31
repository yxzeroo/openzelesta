package zelesta.topka.other.manager.event_impl;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.Setter;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.util.math.Vec3d;
import zelesta.topka.other.manager.events.Event;

@Environment(EnvType.CLIENT)
@Getter
@Setter
@AllArgsConstructor
public class CameraPositionEvent extends Event {
    private Vec3d pos;
}
