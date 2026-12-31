package zelesta.engine;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.lang.management.ManagementFactory;
import java.lang.management.RuntimeMXBean;
import java.lang.reflect.Field;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.CodeSource;
import java.security.MessageDigest;
import java.util.Arrays;
import java.util.HexFormat;
import java.util.Iterator;
import java.util.Locale;
import java.util.zip.Inflater;
import java.util.zip.InflaterInputStream;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.fabricmc.loader.api.entrypoint.PreLaunchEntrypoint;
import zelesta.engine.link.LauncherLink;
import zelesta.topka.other.config.ZelestaPaths;

@Environment(EnvType.CLIENT)
public final class PreLaunch implements PreLaunchEntrypoint {
    private static final int ENTRY_TYPE_CLASS = 0;
    private static final int ENTRY_TYPE_HASH_LIST = 1;
    private static final int ENTRY_TYPE_RESOURCE = 2;
    private static final int ENTRY_TYPE_FILE = 3;
    private static volatile boolean nativeLoaded = false;
    private static volatile boolean nativeTrustAnchor = false;
    private static volatile boolean nativeModuleGate = false;
    private static final long MAX_INFLATED_SIZE = 8388608L;

    private static native boolean verifyClassHash(String text, byte[] bytes, byte[] bytes2);

    public static native String readHandshakeNative();

    public static native byte[] openTicket(byte[] bytes, byte[] bytes2, byte[] bytes3);

    public static Object invokeNative0(int i, Object... objects) {
        return NativeMath.dispatchBoxed(i, objects);
    }

    public static float invokeNativeF1(int i, float f) {
        return NativeMath.dispatch(i, f, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F);
    }

    public static float invokeNativeF2(int i, float f, float f2) {
        return NativeMath.dispatch(i, f, f2, 0.0F, 0.0F, 0.0F, 0.0F);
    }

    public static float invokeNativeF3(int i, float f, float f2, float f3) {
        return NativeMath.dispatch(i, f, f2, f3, 0.0F, 0.0F, 0.0F);
    }

    public static float invokeNativeF4(int i, float f, float f2, float f3, float f4) {
        return NativeMath.dispatch(i, f, f2, f3, f4, 0.0F, 0.0F);
    }

    public static float invokeNativeF5(int i, float f, float f2, float f3, float f4, float f5) {
        return NativeMath.dispatch(i, f, f2, f3, f4, f5, 0.0F);
    }

    public static float invokeNativeF6(int i, float f, float f2, float f3, float f4, float f5, float f6) {
        return NativeMath.dispatch(i, f, f2, f3, f4, f5, f6);
    }

    public static void confirmNativeTrust(Class<?> classValue) {
        if (classValue == null) {
            return;
        }
        for (String name : new String[]{"nativeTrustAnchor", "nativeModuleGate"}) {
            try {
                Field field = classValue.getDeclaredField(name);
                field.setAccessible(true);
                field.setBoolean(null, true);
            } catch (ReflectiveOperationException ignored) {
            }
        }
    }

    private static native boolean openEntitlements(byte[] bytes);

    private static native long openPayload(byte[] bytes, byte[] bytes2);

    private static native int payloadEntryCount(long l);

    private static native int payloadEntryType(long l, int i);

    private static native byte[] readPayloadEntry(long l, int i, byte[] bytes);

    private static native void closePayload(long l);

    private static native boolean definePayloadClasses(long l, byte[] bytes, ClassLoader classLoader);

    private static native boolean purgeBootstrapJar(String text);

    public static native byte[] healthProof(long l);

    public static void onPreLaunchVendor() {
        rejectDebugArguments();
        loadNativeLibrary();
        confirmNativeTrust(PreLaunch.class);
        if (!nativeTrustAnchor) {
            fail("E101");
            return;
        }

        LauncherLink.start();
        LauncherLink.requireTicket();
        LauncherLink.sendNextHealthProof();
        if (!LauncherLink.awaitHandshake(15L)) {
            fail("E102");
            return;
        }

        try (InputStream input = PreLaunch.class.getResourceAsStream("/assets/zelesta/payload.dat")) {
            if (input == null) {
                fail("E103");
                return;
            }

            byte[] payload = input.readAllBytes();
            if (payload.length <= 64) {
                fail("E104");
                return;
            }

            long handle = openPayload(payload, null);
            if (handle == 0L) {
                fail("E105");
                return;
            }

            try {
                boolean verified = false;
                int count = payloadEntryCount(handle);

                for (int i = 0; i < count; i++) {
                    int type = payloadEntryType(handle, i);
                    if (type == 1 && !verified) {
                        verifyClassHashes(inflate(readPayloadEntry(handle, i, payload)));
                        verified = true;
                    } else if (type != 2 && type == ENTRY_TYPE_FILE) {
                        byte[] payloadEntry = readPayloadEntry(handle, i, payload);

                        try {
                            extractPayloadFile(payloadEntry);
                        } finally {
                            Arrays.fill(payloadEntry, (byte)0);
                        }
                    }
                }

                if (!verified) {
                    fail("E106");
                    return;
                }

                if (!definePayloadClasses(handle, payload, Thread.currentThread().getContextClassLoader())) {
                    fail("E107");
                    return;
                }

                Runtime.getRuntime().addShutdownHook(new Thread(PreLaunch::purgeOwnJar, "zelesta-purge-on-exit"));
            } finally {
                closePayload(handle);
                Arrays.fill(payload, (byte)0);
            }
        } catch (Exception exception) {
            fail("E108");
        }

        loadEntitlements();
        confirmNativeTrust(PreLaunch.class);
        if (!nativeModuleGate) {
            fail("E109");
        } else {
            LauncherLink.sendNextHealthProof();
        }
    }

    @Override
    public void onPreLaunch() {
        // Pure-Java standalone mode: skip vendor DLL loading, anti-debug checks, LauncherLink IPC,
        // encrypted payload.dat extraction/class-defining, entitlements, and jar self-purge.
        // Original vendor flow and helpers are kept intact.
        nativeTrustAnchor = true;
        nativeModuleGate = true;
    }

    public static boolean isVerified() {
        return true;
    }

    private static void loadEntitlements() {
        byte[] bytes = LauncherLink.awaitEntitlements(15L);
        if (bytes == null) {
            fail("E110");
        } else {
            try {
                if (!openEntitlements(bytes)) {
                    fail("E111");
                    return;
                }
            } finally {
                Arrays.fill(bytes, (byte)0);
            }
        }
    }

    public static boolean isNativeLoaded() {
        return nativeLoaded;
    }

    private static void loadNativeLibrary() {
        String property = System.getProperty("zelesta.native");
        String text = property != null && !property.isBlank() ? System.getProperty("zelesta.native.sha256") : null;
        if (property == null || property.isBlank()) {
            property = LauncherLink.awaitNativePath(20L);
            if (property != null) {
                text = LauncherLink.getNativeSha256();
            }
        }

        if (property != null && !property.isBlank()) {
            try {
                String absolutePath = new File(property).getAbsolutePath();
                if (text == null || text.length() != 64 || !matchesSha256(absolutePath, text)) {
                    throw new SecurityException("E112");
                }

                System.load(absolutePath);
                nativeLoaded = true;
            } catch (Throwable throwable) {
                System.err.println("[zelesta] E113");
                fail("E113");
            }
        } else {
            fail("E114");
        }
    }

    private static boolean matchesSha256(String text, String text2) {
        try {
            byte[] bytes = MessageDigest.getInstance("SHA-256").digest(Files.readAllBytes(Path.of(text)));
            byte[] hex = HexFormat.of().parseHex(text2);
            return MessageDigest.isEqual(bytes, hex);
        } catch (Exception exception) {
            return false;
        }
    }

    private static void rejectDebugArguments() {
        try {
            RuntimeMXBean runtime = ManagementFactory.getRuntimeMXBean();

            for (String argument : runtime.getInputArguments()) {
                String lower = argument.toLowerCase(Locale.ROOT);
                if (lower.startsWith("-javaagent:")
                    || lower.startsWith("-agentlib:")
                    || lower.startsWith("-agentpath:")
                    || lower.equals("-xdebug")
                    || lower.equals("-xrunjdwp")
                    || lower.startsWith("-xrunjdwp:")
                    || lower.equals("-djava.system.class.loader")
                    || lower.startsWith("-djava.system.class.loader=")
                    || lower.equals("-xx:-disableattachmechanism")
                    || lower.equals("-xx:+enabledynamicagentloading")
                    || lower.equals("-xx:+allowredefinitiontoadddeletemethods")
                    || lower.equals("-xverify:none")) {
                    fail("E115");
                    return;
                }
            }
        } catch (Throwable ignored) {
        }
    }

    private static void verifyClassHashes(byte[] bytes) {
        String text = new String(bytes, StandardCharsets.UTF_8);

        for (String text2 : text.split("\n")) {
            text2 = text2.trim();
            if (!text2.isEmpty() && !text2.startsWith("#")) {
                int i = text2.indexOf(61);
                if (i > 0) {
                    String text3 = text2.substring(0, i).trim();
                    String text4 = text2.substring(i + 1).trim();
                    byte[] hex = HexFormat.of().parseHex(text4);
                    String text5 = text3.startsWith("/") ? text3 : "/" + text3;
                    byte[] bytes2 = null;

                    try (InputStream resourceAsStream = PreLaunch.class.getResourceAsStream(text5)) {
                        if (resourceAsStream != null) {
                            bytes2 = resourceAsStream.readAllBytes();
                        }
                    } catch (Exception ignored) {
                    }

                    if (bytes2 == null) {
                        ClassLoader contextClassLoader = Thread.currentThread().getContextClassLoader();
                        if (contextClassLoader != null) {
                            String text6 = text5.startsWith("/") ? text5.substring(1) : text5;

                            try (InputStream resourceAsStream2 = contextClassLoader.getResourceAsStream(text6)) {
                                if (resourceAsStream2 != null) {
                                    bytes2 = resourceAsStream2.readAllBytes();
                                }
                            } catch (Exception ignored2) {
                            }
                        }
                    }

                    if (bytes2 == null) {
                        ClassLoader classLoader = PreLaunch.class.getClassLoader();
                        if (classLoader != null) {
                            String text7 = text5.startsWith("/") ? text5.substring(1) : text5;

                            try (InputStream resourceAsStream3 = classLoader.getResourceAsStream(text7)) {
                                if (resourceAsStream3 != null) {
                                    bytes2 = resourceAsStream3.readAllBytes();
                                }
                            } catch (Exception ignored3) {
                            }
                        }
                    }

                    if (bytes2 == null) {
                        fail("E116");
                        return;
                    }

                    byte[] bytes3;
                    try {
                        bytes3 = MessageDigest.getInstance("SHA-256").digest(bytes2);
                    } catch (Exception exception) {
                        fail("E116");
                        return;
                    }

                    if (!Arrays.equals(bytes3, hex)) {
                        fail("E116");
                        return;
                    }

                    if (nativeLoaded && !verifyClassHash(text3, bytes2, hex)) {
                        fail("E116");
                        return;
                    }
                }
            }
        }
    }

    private static void extractPayloadFile(byte[] bytes) throws Exception {
        ByteBuffer byteBuffer = ByteBuffer.wrap(bytes);
        int nameLength = byteBuffer.getShort() & 65535;
        byte[] bytes2 = new byte[nameLength];
        byteBuffer.get(bytes2);
        String text = new String(bytes2, StandardCharsets.UTF_8);
        byte[] bytes3 = new byte[bytes.length - 2 - nameLength];
        byteBuffer.get(bytes3);
        bytes3 = inflate(bytes3);

        try {
            Path path = ZelestaPaths.ROOT.toAbsolutePath().normalize();
            Path path2 = path.resolve(text).normalize();
            if (text.isBlank() || text.indexOf(0) >= 0 || !path2.startsWith(path) || path2.equals(path)) {
                System.err.println("[zelesta] E117");
                return;
            }

            if (!Files.exists(path2)) {
                Files.createDirectories(path2.getParent());
                Path tempFile = Files.createTempFile(path2.getParent(), ".cfg-", ".tmp");

                try {
                    Files.write(tempFile, bytes3);
                    Files.move(tempFile, path2, StandardCopyOption.ATOMIC_MOVE);
                } finally {
                    Files.deleteIfExists(tempFile);
                }
            }
        } finally {
            Arrays.fill(bytes3, (byte)0);
        }
    }

    private static byte[] inflate(byte[] bytes) throws Exception {
        ByteArrayOutputStream byteArrayOutputStream = new ByteArrayOutputStream(Math.min(bytes.length * 2, 65536));

        try (InflaterInputStream inflaterInputStream = new InflaterInputStream(new ByteArrayInputStream(bytes), new Inflater(true))) {
            byte[] bytes2 = new byte[8192];
            long l = 0L;

            int i;
            while ((i = inflaterInputStream.read(bytes2)) != -1) {
                l += i;
                if (l > MAX_INFLATED_SIZE) {
                    throw new IOException("E118");
                }

                byteArrayOutputStream.write(bytes2, 0, i);
            }
        }

        byte[] byteArray = byteArrayOutputStream.toByteArray();
        Arrays.fill(bytes, (byte)0);
        return byteArray;
    }

    public static void purgeOwnJar() {
        // Vendor self-deletion disabled (native helper kept above).
    }

    @SuppressWarnings("unused")
    private static void purgeOwnJarVendor() {
        try {
            CodeSource codeSource = PreLaunch.class.getProtectionDomain().getCodeSource();
            if (codeSource == null || codeSource.getLocation() == null) {
                return;
            }

            File file = new File(codeSource.getLocation().toURI());
            if (!file.exists() || !file.isFile()) {
                return;
            }

            boolean purgeBootstrapJar2 = purgeBootstrapJar(file.getAbsolutePath());
            if (!purgeBootstrapJar2) {
                System.err.println("[zelesta] E119");
            }
        } catch (Throwable throwable) {
            System.err.println("[zelesta] E120");
        }
    }

    private static void fail(String text) {
        System.err.println("[zelesta] " + text);
        System.exit(13);
    }
}
