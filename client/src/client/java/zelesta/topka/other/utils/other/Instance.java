package zelesta.topka.other.utils.other;

import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import lombok.experimental.UtilityClass;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import zelesta.engine.Client;
import zelesta.topka.features.module.api.Module;

@Environment(EnvType.CLIENT)
@UtilityClass
public class Instance {
    private static final ConcurrentMap<Class<? extends Module>, Module> MODULES = new ConcurrentHashMap<>();

    public static <T extends Module> T get(Class<T> classValue) {
        Module module = MODULES.get(classValue);
        if (module == null) {
            module = MODULES.computeIfAbsent(classValue, classValue2 -> Client.get().moduleManager().get((Class<? extends Module>)classValue2));
        }

        return classValue.cast(module);
    }

    public static <T extends Module> T get(String text) {
        return Client.get().moduleManager().get(text);
    }
}
