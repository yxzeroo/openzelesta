package zelesta.topka.other.manager.event_impl;

import lombok.AllArgsConstructor;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.Setter;
import lombok.ToString;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.entity.MovementType;
import net.minecraft.util.math.Vec3d;
import zelesta.topka.other.manager.events.Event;

@Environment(EnvType.CLIENT)
@Getter
@Setter
@EqualsAndHashCode
@ToString
@AllArgsConstructor
public class MoveEvent extends Event {
    private final MovementType movementType;
    private Vec3d movement;
}
