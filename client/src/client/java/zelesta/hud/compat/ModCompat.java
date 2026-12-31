package zelesta.hud.compat;

import java.lang.reflect.Method;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.fabricmc.loader.api.FabricLoader;
import zelesta.hud.Minee;

@Environment(EnvType.CLIENT)
public final class ModCompat {
    private static final boolean sodium = isLoaded("sodium");
    private static final boolean iris = isLoaded("iris");
    private static final boolean immediatelyFast = isLoaded("immediatelyfast");
    private static final boolean modMenu = isLoaded("modmenu");
    private static Method method;
    private static Method isShaderPackInUse;
    private static boolean irisResolved;

    private ModCompat() {
    }

    private static boolean isLoaded(String text) {
        return FabricLoader.getInstance().isModLoaded(text);
    }

    public static boolean sodium() {
        return sodium;
    }

    public static boolean iris() {
        return iris;
    }

    public static boolean immediatelyFast() {
        return immediatelyFast;
    }

    public static boolean modMenu() {
        return modMenu;
    }

    public static boolean shaderPackActive() {
        if (iris && !irisResolved) {
            try {
                if (method == null) {
                    Class<?> classValue = Class.forName("net.irisshaders.iris.api.v0.IrisApi");
                    method = classValue.getMethod("getInstance");
                    isShaderPackInUse = classValue.getMethod("isShaderPackInUse");
                }

                return (Boolean)isShaderPackInUse.invoke(method.invoke(null));
            } catch (RuntimeException | ReflectiveOperationException exception) {
                irisResolved = true;
                Minee.LOGGER.warn("[zelesta] cannot ask Iris about shader packs", exception);
                return false;
            }
        } else {
            return false;
        }
    }
}
