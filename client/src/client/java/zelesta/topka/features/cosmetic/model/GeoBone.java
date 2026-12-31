package zelesta.topka.features.cosmetic.model;

import java.util.ArrayList;
import java.util.List;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;

@Environment(EnvType.CLIENT)
public final class GeoBone {
    public final String name;
    public final float pivotX;
    public final float pivotY;
    public final float pivotZ;
    public final List<GeoCube> cubes = new ArrayList<>();
    public final List<GeoBone> children = new ArrayList<>();
    public GeoBone parent;
    public boolean hidden;
    public float rotX;
    public float rotY;
    public float rotZ;
    public float offsetX;
    public float offsetY;
    public float offsetZ;
    public float scaleX = 1.0F;
    public float scaleY = 1.0F;
    public float scaleZ = 1.0F;

    GeoBone(String name, float pivotX, float pivotY, float pivotZ) {
        this.name = name;
        this.pivotX = pivotX;
        this.pivotY = pivotY;
        this.pivotZ = pivotZ;
    }

    public float[] capture() {
        return new float[]{
            this.rotX, this.rotY, this.rotZ, this.offsetX, this.offsetY, this.offsetZ, this.scaleX, this.scaleY, this.scaleZ
        };
    }

    public void restore(float[] floats) {
        this.rotX = floats[0];
        this.rotY = floats[1];
        this.rotZ = floats[2];
        this.offsetX = floats[3];
        this.offsetY = floats[4];
        this.offsetZ = floats[5];
        this.scaleX = floats[6];
        this.scaleY = floats[7];
        this.scaleZ = floats[8];
    }
}
