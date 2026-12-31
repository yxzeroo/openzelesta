package zelesta.topka.other.manager.events.orbit;

import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Supplier;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import zelesta.topka.other.manager.events.Event;
import zelesta.topka.other.manager.events.orbit.listeners.ArrayBackedImmutableList;
import zelesta.topka.other.manager.events.orbit.listeners.IListener;
import zelesta.topka.other.manager.events.orbit.listeners.LambdaListener;
import zelesta.topka.other.manager.events.orbit.listeners.ListenerUtil;

@Environment(EnvType.CLIENT)
public class EventBus implements IEventBus {
    private final Map<Object, List<IListener>> listenersBySubscriber;
    private final Map<Class<?>, List<IListener>> staticListenersByClass;
    private final Map<Class<?>, List<IListener>> listenersByEventType;
    private final Supplier<List<IListener>> listenerListSupplier;
    private final List<FactoryRegistration> lambdaFactories = new CopyOnWriteArrayList<>();

    public EventBus(
        Map<Object, List<IListener>> listenersBySubscriber,
        Map<Class<?>, List<IListener>> staticListenersByClass,
        Map<Class<?>, List<IListener>> listenersByEventType,
        Supplier<List<IListener>> listenerListSupplier
    ) {
        this.listenersBySubscriber = listenersBySubscriber;
        this.staticListenersByClass = staticListenersByClass;
        this.listenersByEventType = listenersByEventType;
        this.listenerListSupplier = listenerListSupplier;
    }

    public static EventBus threadSafe() {
        return new EventBus(
            Collections.synchronizedMap(new IdentityHashMap<>()),
            new ConcurrentHashMap<>(),
            new ConcurrentHashMap<>(),
            CopyOnWriteArrayList::new
        );
    }

    public static EventBus threadUnsafe() {
        return new EventBus(new IdentityHashMap<>(), new IdentityHashMap<>(), new IdentityHashMap<>(), CopyOnWriteArrayList::new);
    }

    @Override
    public void registerLambdaFactory(String packagePrefix, LambdaListener.Factory factory) {
        this.lambdaFactories.add(new FactoryRegistration(packagePrefix, factory));
    }

    @Override
    public boolean isListening(Class<?> classValue) {
        if (classValue == null) {
            return false;
        } else {
            List<IListener> iListeners = this.listenersByEventType.get(classValue);
            return iListeners != null && !iListeners.isEmpty();
        }
    }

    public boolean isSubscribed(IListener iListener) {
        List<IListener> iListeners = this.listenersByEventType.get(iListener.getTarget());
        return iListeners != null && ListenerUtil.contains(iListeners, iListener);
    }

    public boolean isSubscribed(Object object) {
        return this.listenersBySubscriber.containsKey(object);
    }

    public boolean isSubscribed(Class<?> classValue) {
        return this.areAllSubscribed(classValue);
    }

    public boolean areAnySubscribed(Class<?> classValue) {
        if (classValue == null) {
            return false;
        } else {
            List<IListener> iListeners = this.staticListenersByClass.get(classValue);
            if (iListeners != null && !iListeners.isEmpty()) {
                for (IListener iListener : iListeners) {
                    if (this.isSubscribed(iListener)) {
                        return true;
                    }
                }

                return false;
            } else {
                return false;
            }
        }
    }

    public boolean areAllSubscribed(Class<?> classValue) {
        if (classValue == null) {
            return false;
        } else {
            List<IListener> iListeners = this.staticListenersByClass.get(classValue);
            if (iListeners != null && !iListeners.isEmpty()) {
                for (IListener iListener : iListeners) {
                    if (!this.isSubscribed(iListener)) {
                        return false;
                    }
                }

                return true;
            } else {
                return false;
            }
        }
    }

    @Override
    public <T> T post(T value) {
        List<IListener> iListeners = this.listenersByEventType.get(value.getClass());
        if (iListeners != null) {
            for (IListener iListener : iListeners) {
                try {
                    iListener.call(value);
                } catch (Exception exception) {
                    exception.printStackTrace();
                } finally {
                    if (value instanceof Event event) {
                        event.afterListener();
                    }
                }
            }
        }

        return value;
    }

    @Override
    public <T extends ICancellable> T post(T value) {
        List<IListener> iListeners = this.listenersByEventType.get(value.getClass());
        if (iListeners != null) {
            value.setCancelled(false);

            for (IListener iListener : iListeners) {
                try {
                    iListener.call(value);
                } catch (Exception exception) {
                    exception.printStackTrace();
                } finally {
                    if (value instanceof Event event) {
                        event.afterListener();
                    }
                }

                if (value.isCancelled()) {
                    break;
                }
            }
        }

        return value;
    }

    @Override
    public void subscribe(Object object) {
        if (!this.listenersBySubscriber.containsKey(object)) {
            this.subscribeAll(this.getInstanceListeners(object), false);
        }
    }

    @Override
    public void subscribe(Class<?> classValue) {
        List<IListener> staticListeners = this.getStaticListeners(classValue);
        this.subscribeAll(staticListeners, true);
    }

    @Override
    public void subscribe(IListener iListener) {
        this.subscribe(iListener, true);
    }

    private void subscribeAll(List<IListener> iListeners, boolean flag) {
        for (IListener iListener : iListeners) {
            this.subscribe(iListener, flag);
        }
    }

    private void subscribe(IListener iListener, boolean flag) {
        List<IListener> ifAbsent = this.listenersByEventType.computeIfAbsent(iListener.getTarget(), classValue -> this.listenerListSupplier.get());
        if (!flag || !ListenerUtil.contains(ifAbsent, iListener)) {
            ListenerUtil.insert(ifAbsent, iListener);
        }
    }

    @Override
    public void unsubscribe(Object object) {
        List<IListener> iListeners = this.listenersBySubscriber.get(object);
        if (iListeners != null) {
            this.unsubscribeAll(iListeners);
            this.listenersBySubscriber.remove(object);
        }
    }

    @Override
    public void unsubscribe(Class<?> classValue) {
        List<IListener> iListeners = this.staticListenersByClass.get(classValue);
        if (iListeners != null) {
            this.unsubscribeAll(iListeners);
        }
    }

    @Override
    public void unsubscribe(IListener iListener) {
        List<IListener> iListeners = this.listenersByEventType.get(iListener.getTarget());
        if (iListeners != null) {
            ListenerUtil.remove(iListeners, iListener);
        }
    }

    private void unsubscribeAll(List<IListener> iListeners) {
        for (IListener iListener : iListeners) {
            this.unsubscribe(iListener);
        }
    }

    private List<IListener> getStaticListeners(Class<?> classValue) {
        return this.staticListenersByClass.computeIfAbsent(classValue, classValue2 -> this.createListeners((Class<?>)classValue2, null, true));
    }

    private List<IListener> getInstanceListeners(Object object) {
        return this.listenersBySubscriber.computeIfAbsent(object, object2 -> this.createListeners(object2.getClass(), object2, false));
    }

    private List<IListener> createListeners(Class<?> classValue, Object object, boolean flag) {
        List<IListener> iListeners = new ArrayList<>();
        this.collectListeners(iListeners, classValue, object, flag);
        return new ArrayBackedImmutableList<>(iListeners);
    }

    private void collectListeners(List<IListener> iListeners, Class<?> classValue, Object object, boolean flag) {
        while (classValue != null) {
            LambdaListener.Factory factory = null;

            for (Method declaredMethod : classValue.getDeclaredMethods()) {
                if (this.isValidHandler(declaredMethod, flag)) {
                    if (LambdaListener.requireLambdaFactoryRegistration() && factory == null) {
                        factory = this.findLambdaFactory(classValue);
                    }

                    iListeners.add(new LambdaListener(factory, classValue, object, declaredMethod));
                }
            }

            classValue = classValue.getSuperclass();
        }
    }

    private boolean isValidHandler(Method method, boolean flag) {
        if (flag && !Modifier.isStatic(method.getModifiers())) {
            return false;
        } else if (!method.isAnnotationPresent(EventHandler.class)) {
            return false;
        } else if (method.getReturnType() != void.class) {
            return false;
        } else {
            return method.getParameterCount() != 1 ? false : !method.getParameters()[0].getType().isPrimitive();
        }
    }

    private LambdaListener.Factory findLambdaFactory(Class<?> classValue) {
        for (FactoryRegistration data : this.lambdaFactories) {
            if (classValue.getName().startsWith(data.packagePrefix)) {
                return data.factory;
            }
        }

        throw new NoLambdaFactoryException(classValue);
    }

    @Environment(EnvType.CLIENT)
    private record FactoryRegistration(String packagePrefix, LambdaListener.Factory factory) {
    }
}
