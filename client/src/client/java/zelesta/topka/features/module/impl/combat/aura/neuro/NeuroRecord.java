package zelesta.topka.features.module.impl.combat.aura.neuro;

import java.util.List;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;

@Environment(EnvType.CLIENT)
public record NeuroRecord(String name, float sensitivity, List<NeuroFrame> frames) {
}
