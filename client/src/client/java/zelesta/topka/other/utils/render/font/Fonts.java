package zelesta.topka.other.utils.render.font;

import java.util.LinkedHashMap;
import java.util.Map;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;

@Environment(EnvType.CLIENT)
public class Fonts {
    private static final Map<String, String> registry = new LinkedHashMap<>();
    public static final ClientFont sf_bold = register("sf_bold", "sf_bold");
    public static final ClientFont sf_medium = register("sf_medium", "sf_medium");
    public static final ClientFont sf_regular = register("sf_regular", "sf_regular");
    public static final ClientFont icon = register("zelesta", "zelesta");
    public static final ClientFont category = register("category", "category");
    public static final ClientFont gui = register("icongui", "icongui");
    public static final ClientFont zelesta_2 = register("zelesta_2", "zelesta_2");
    public static final ClientFont lucide = register("lucide", "lucide");

    private static ClientFont register(String name, String text2) {
        registry.put(name, text2);
        return new ClientFont(name);
    }

    public static Map<String, String> getRegistry() {
        return registry;
    }

    private Fonts() {
    }
}
