package zelesta.topka.features.module.impl.render.cars;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import zelesta.topka.features.module.impl.render.RealisticCars;

@Environment(EnvType.CLIENT)
final class Headlights {
    private static float headlights;

    private Headlights() {
    }

    static void apply(
        PipelineHelper.Frame helper, RealisticCars realisticCars, NamesHelper.Spec spec, float f, float f2, float f3, float f4
    ) {
        boolean flag = realisticCars.lights() && SpecHelper.mounted();
        boolean flag2 = spec.kind() == NamesHelper.CarKind.BICYCLE;
        float f5 = flag ? SpecHelper.startup(f4) : 0.0F;
        float f6 = 1.0F - Math.clamp(Math.max(f * f2, f3 * 0.8F) * 1.6F - 0.25F, 0.0F, 1.0F);
        headlights = headlights + ((flag && f6 > 0.35F ? 1 : 0) - headlights) * 0.08F;
        helper.drl = flag2 ? 0.0F : f5;
        helper.head = flag2 ? 0.0F : headlights * f5;
        helper.tail = flag2 ? 0.0F : f5 * Math.max(0.55F, headlights);
        helper.brake = flag2 ? 0.0F : (flag ? SpecHelper.brake(f4) * f5 : 0.0F);
        float steering = SpecHelper.steering(f4);
        boolean flag3 = (SpecHelper.indicatorClock() + f4 * 0.05F) % 0.8F < 0.42F;
        helper.indicatorL = flag && steering > 0.22F && flag3 ? 1.0F : 0.0F;
        helper.indicatorR = flag && steering < -0.22F && flag3 ? 1.0F : 0.0F;
        helper.reverse = flag && SpecHelper.dashboardGear() == -1 ? 1.0F : 0.0F;
        helper.interior = flag ? f6 : 0.0F;
    }

    static float headlights() {
        return headlights;
    }
}
