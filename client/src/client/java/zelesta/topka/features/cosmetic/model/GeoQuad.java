package zelesta.topka.features.cosmetic.model;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;

@Environment(EnvType.CLIENT)
public final class GeoQuad {
    public final float[] positions;
    public final float[] u;
    public final float[] v;
    public final float normalX;
    public final float normalY;
    public final float normalZ;

    GeoQuad(float[] positions, float[] u2, float[] v2, float normalX, float normalY, float normalZ) {
        this.positions = positions;
        this.u = u2;
        this.v = v2;
        this.normalX = normalX;
        this.normalY = normalY;
        this.normalZ = normalZ;
    }
}
