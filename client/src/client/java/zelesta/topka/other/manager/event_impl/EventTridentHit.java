package zelesta.topka.other.manager.event_impl;

import lombok.Getter;
import lombok.RequiredArgsConstructor;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.projectile.TridentEntity;
import zelesta.topka.other.manager.events.Event;

@Environment(EnvType.CLIENT)
@Getter
@RequiredArgsConstructor
public class EventTridentHit extends Event {
    private final TridentEntity trident;
    private final LivingEntity target;
}
