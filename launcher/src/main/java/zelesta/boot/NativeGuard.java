package zelesta.boot;

public final class NativeGuard {
    private static volatile boolean loaded = false;

    private NativeGuard() {
    }

    public static synchronized void loadAndInit(String text) {
        if (!loaded) {
            System.load(text);
            if (!initGuard()) {
                throw new IllegalStateException("Launcher native guard initialization failed");
            } else {
                loaded = true;
            }
        }
    }

    public static boolean isLoaded() {
        return loaded;
    }

    public static native boolean initGuard();

    public static native boolean checkRuntime();

    public static native String getOrCreateDeviceKeyPublic();

    public static native String getDeviceKeyProvider();

    public static native byte[] signDeviceChallenge(byte[] bytes);

    public static native String registerAttestedChild(long l, byte[] bytes);

    public static native boolean verifyAuthenticode(String text);

    public static native int foldSeed(int i);
}
