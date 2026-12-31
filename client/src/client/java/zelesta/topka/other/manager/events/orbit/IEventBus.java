package zelesta.topka.other.manager.events.orbit;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import zelesta.topka.other.manager.events.orbit.listeners.IListener;
import zelesta.topka.other.manager.events.orbit.listeners.LambdaListener;

@Environment(EnvType.CLIENT)
public interface IEventBus {
    void registerLambdaFactory(String text, LambdaListener.Factory factory);

    boolean isListening(Class<?> classValue);

    <T> T post(T value);

    <T extends ICancellable> T post(T value);

    void subscribe(Object object);

    void subscribe(Class<?> classValue);

    void subscribe(IListener iListener);

    void unsubscribe(Object object);

    void unsubscribe(Class<?> classValue);

    void unsubscribe(IListener iListener);
}
