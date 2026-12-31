package zelesta.topka.features.module.impl.render.cars;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.util.Identifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@Environment(EnvType.CLIENT)
public final class GarageIds {
    public static final Logger LOGGER = LoggerFactory.getLogger("zelesta/cars");

    private GarageIds() {
    }

    public static Identifier id(String path) {
        return Identifier.of("client", path);
    }
}
