package zelesta.topka.features.cosmetic.model;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;

@Environment(EnvType.CLIENT)
public final class GeoCube {
    public final float sizeX;
    public final float sizeY;
    public final float sizeZ;
    public final float pivotX;
    public final float pivotY;
    public final float pivotZ;
    public final float rotX;
    public final float rotY;
    public final float rotZ;
    public final GeoQuad[] quads;

    GeoCube(float[] floats, float[] floats2, float[] floats3, GeoQuad[] quads) {
        this.sizeX = floats[0];
        this.sizeY = floats[1];
        this.sizeZ = floats[2];
        this.pivotX = floats2[0];
        this.pivotY = floats2[1];
        this.pivotZ = floats2[2];
        this.rotX = floats3[0];
        this.rotY = floats3[1];
        this.rotZ = floats3[2];
        this.quads = quads;
    }

    public float faceNormalX(GeoQuad geoQuad) {
        return this.sizeY != 0.0F && this.sizeZ != 0.0F ? geoQuad.normalX : Math.abs(geoQuad.normalX);
    }

    public float faceNormalY(GeoQuad geoQuad) {
        return this.sizeX != 0.0F && this.sizeZ != 0.0F ? geoQuad.normalY : Math.abs(geoQuad.normalY);
    }

    public float faceNormalZ(GeoQuad geoQuad) {
        return this.sizeX != 0.0F && this.sizeY != 0.0F ? geoQuad.normalZ : Math.abs(geoQuad.normalZ);
    }
}
