package zelesta.topka.features.cosmetic.model;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;

@Environment(EnvType.CLIENT)
public final class GeoModel {
    public final List<GeoBone> roots = new ArrayList<>();
    private final List<GeoBone> allBones = new ArrayList<>();
    private final Map<String, GeoBone> bonesByName = new HashMap<>();
    private Map<GeoBone, float[]> restTransforms = Map.of();

    void add(GeoBone geoBone) {
        this.allBones.add(geoBone);
        this.bonesByName.putIfAbsent(geoBone.name, geoBone);
    }

    public List<GeoBone> bones() {
        return Collections.unmodifiableList(this.allBones);
    }

    public GeoBone bone(String text) {
        return this.bonesByName.get(text);
    }

    public void captureBasePose() {
        Map<GeoBone, float[]> restTransforms = new HashMap<>(this.allBones.size());

        for (GeoBone geoBone : this.allBones) {
            restTransforms.put(geoBone, geoBone.capture());
        }

        this.restTransforms = restTransforms;
    }

    public float[] basePose(GeoBone geoBone) {
        return this.restTransforms.get(geoBone);
    }

    public void resetToBasePose() {
        for (Entry<GeoBone, float[]> entry : this.restTransforms.entrySet()) {
            entry.getKey().restore(entry.getValue());
        }
    }
}
