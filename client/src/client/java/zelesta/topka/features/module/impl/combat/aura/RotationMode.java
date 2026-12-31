package zelesta.topka.features.module.impl.combat.aura;

import java.util.Arrays;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import zelesta.topka.features.module.impl.combat.aura.neuro.NeuroRotation;
import zelesta.topka.features.module.impl.combat.aura.rotation.FuntimeRotation;
import zelesta.topka.features.module.impl.combat.aura.rotation.GrimRotation;
import zelesta.topka.features.module.impl.combat.aura.rotation.GrimSilentRotation;
import zelesta.topka.features.module.impl.combat.aura.rotation.HvHRotation;
import zelesta.topka.features.module.impl.combat.aura.rotation.PolarRotation;
import zelesta.topka.features.module.impl.combat.aura.rotation.ReallyworldRotation;
import zelesta.topka.features.module.impl.combat.aura.rotation.ShardRotation;
import zelesta.topka.features.module.impl.combat.aura.rotation.SmoothRotation;
import zelesta.topka.features.module.impl.combat.aura.rotation.SnapRotation;
import zelesta.topka.features.module.impl.combat.aura.rotation.SpookyTimeRotation;

@Environment(EnvType.CLIENT)
@Getter
@RequiredArgsConstructor
public enum RotationMode {
    HVH("HvH", new HvHRotation()),
    FUNTIME("FunTime", new FuntimeRotation()),
    SPOOKYTIME("SpookyTime", new SpookyTimeRotation()),
    GRIM("Grim", new GrimRotation()),
    SNAP("Snap", new SnapRotation()),
    REALLYWORLD("ReallyWorld", new ReallyworldRotation()),
    SMOOTH("Smooth", new SmoothRotation()),
    POLAR("Polar", new PolarRotation()),
    GRIM_SILENT("Grim Silent", new GrimSilentRotation()),
    SHARD("Shard", new ShardRotation()),
    NEURO("Neuro", new NeuroRotation());

    private final String name;
    private final AuraRotation rotation;

    public static String[] names() {
        return Arrays.stream(values()).map(RotationMode::getName).toArray(String[]::new);
    }
}
