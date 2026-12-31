package zelesta.topka.features.module.impl.utils.cave;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@Environment(EnvType.CLIENT)
final class CaveLog {
    static final Logger LOGGER = LoggerFactory.getLogger("client/CaveAnalyzer");

    private CaveLog() {
    }
}
