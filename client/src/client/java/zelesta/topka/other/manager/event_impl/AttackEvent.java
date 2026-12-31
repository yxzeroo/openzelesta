package zelesta.topka.other.manager.event_impl;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.Setter;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.entity.Entity;
import zelesta.topka.other.manager.events.CancellableEvent;

@Environment(EnvType.CLIENT)
@Getter
@Setter
@AllArgsConstructor
public class AttackEvent extends CancellableEvent {
    private Entity target;
}
