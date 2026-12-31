package zelesta.topka.features.module.impl.render.pet;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.util.math.MathHelper;

@Environment(EnvType.CLIENT)
public final class PetChannels {
    private final boolean angular;
    private float snap;
    private float current;

    PetChannels(boolean angular) {
        this.angular = angular;
    }

    void begin() {
        this.snap = this.current;
    }

    public float get() {
        return this.current;
    }

    public float get(float delta) {
        return this.angular ? this.snap + MathHelper.wrapDegrees(this.current - this.snap) * delta : MathHelper.lerp(delta, this.snap, this.current);
    }

    public void set(float current) {
        this.current = current;
    }

    public void snap(float snap) {
        this.snap = snap;
        this.current = snap;
    }

    public void approach(float f, float f2) {
        this.current = this.current + (f - this.current) * f2;
    }

    public void approachAngle(float f, float f2) {
        this.current = this.current + MathHelper.wrapDegrees(f - this.current) * f2;
    }
}
