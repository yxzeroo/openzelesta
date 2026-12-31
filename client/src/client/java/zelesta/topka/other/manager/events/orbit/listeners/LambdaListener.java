package zelesta.topka.other.manager.events.orbit.listeners;

import java.lang.invoke.LambdaMetafactory;
import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodHandles.Lookup;
import java.lang.invoke.MethodType;
import java.lang.reflect.Constructor;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import zelesta.topka.other.manager.events.orbit.EventHandler;

@Environment(EnvType.CLIENT)
public class LambdaListener implements IListener {
    private static final LookupStrategy LOOKUP_STRATEGY;
    private static final Map<Method, MethodHandle> FACTORY_CACHE = new ConcurrentHashMap<>();
    private final Class<?> target;
    private final boolean staticValue;
    private final int priority;
    private final Consumer<Object> invoker;
    public final Class<?> owner;

    public LambdaListener(Factory factory, Class<?> owner, Object object, Method method) {
        this.target = method.getParameters()[0].getType();
        this.staticValue = Modifier.isStatic(method.getModifiers());
        this.priority = method.getAnnotation(EventHandler.class).priority();
        this.owner = owner;

        try {
            this.invoker = this.staticValue
                ? (Consumer)createStaticFactory(factory, owner, method).invoke()
                : (Consumer)getInstanceFactory(factory, owner, method).invoke(object);
        } catch (Throwable throwable) {
            throw new RuntimeException(throwable);
        }
    }

    private static MethodHandle createStaticFactory(Factory factory, Class<?> classValue, Method method) throws Throwable {
        String name = method.getName();
        Lookup lookup = LOOKUP_STRATEGY.of(factory, classValue);
        MethodType methodType = MethodType.methodType(void.class, method.getParameters()[0].getType());
        MethodHandle staticValue = lookup.findStatic(classValue, name, methodType);
        MethodType methodType2 = MethodType.methodType(Consumer.class);
        return LambdaMetafactory.metafactory(lookup, "accept", methodType2, MethodType.methodType(void.class, Object.class), staticValue, methodType).getTarget();
    }

    private static MethodHandle getInstanceFactory(Factory factory, Class<?> classValue, Method method) throws Throwable {
        MethodHandle methodHandle = FACTORY_CACHE.get(method);
        if (methodHandle != null) {
            return methodHandle;
        } else {
            String name = method.getName();
            Lookup lookup = LOOKUP_STRATEGY.of(factory, classValue);
            MethodType methodType = MethodType.methodType(void.class, method.getParameters()[0].getType());
            MethodHandle virtual = lookup.findVirtual(classValue, name, methodType);
            MethodType methodType2 = MethodType.methodType(Consumer.class, classValue);
            methodHandle = LambdaMetafactory.metafactory(lookup, "accept", methodType2, MethodType.methodType(void.class, Object.class), virtual, methodType)
                .getTarget();
            FACTORY_CACHE.put(method, methodHandle);
            return methodHandle;
        }
    }

    @Override
    public void call(Object object) {
        this.invoker.accept(object);
    }

    @Override
    public Class<?> getTarget() {
        return this.target;
    }

    @Override
    public int getPriority() {
        return this.priority;
    }

    @Override
    public boolean isStatic() {
        return this.staticValue;
    }

    public static boolean requireLambdaFactoryRegistration() {
        return LOOKUP_STRATEGY.requireLambdaFactory;
    }

    static {
        LookupStrategy helper;
        try {
            try {
                final Method declaredMethod = MethodHandles.class.getDeclaredMethod("privateLookupIn", Class.class, Lookup.class);
                helper = new LookupStrategy(true) {
                    @Override
                    public Lookup of(Factory factory, Class<?> classValue) throws ReflectiveOperationException {
                        return factory.create(declaredMethod, classValue);
                    }
                };
            } catch (NoSuchMethodException exception) {
                final Constructor<Lookup> declaredConstructor = Lookup.class.getDeclaredConstructor(Class.class);
                declaredConstructor.setAccessible(true);
                helper = new LookupStrategy(false) {
                    @Override
                    public Lookup of(Factory factory2, Class<?> classValue2) throws ReflectiveOperationException {
                        return declaredConstructor.newInstance(classValue2);
                    }
                };
            }
        } catch (SecurityException | ReflectiveOperationException exception2) {
            helper = new LookupStrategy(false) {
                @Override
                public Lookup of(Factory factory3, Class<?> classValue3) {
                    return MethodHandles.publicLookup().in(classValue3);
                }
            };
        }

        LOOKUP_STRATEGY = helper;
    }

    @Environment(EnvType.CLIENT)
    public interface Factory {
        Lookup create(Method method, Class<?> classValue) throws ReflectiveOperationException;
    }

    @Environment(EnvType.CLIENT)
    private abstract static class LookupStrategy {
        public final boolean requireLambdaFactory;

        public LookupStrategy(boolean requireLambdaFactory) {
            this.requireLambdaFactory = requireLambdaFactory;
        }

        public abstract Lookup of(Factory factory, Class<?> classValue) throws ReflectiveOperationException;
    }
}
