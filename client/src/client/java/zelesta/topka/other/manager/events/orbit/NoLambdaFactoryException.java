package zelesta.topka.other.manager.events.orbit;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;

@Environment(EnvType.CLIENT)
public class NoLambdaFactoryException extends RuntimeException {
    public NoLambdaFactoryException(Class<?> classValue) {
        super("No registered lambda listener for '" + classValue.getName() + "'.");
    }
}
