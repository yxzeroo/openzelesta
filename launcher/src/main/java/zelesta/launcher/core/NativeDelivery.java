package zelesta.launcher.core;

import com.google.gson.JsonObject;
import com.sun.jna.platform.win32.Crypt32Util;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.PrintStream;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpResponse.BodyHandlers;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.nio.file.attribute.AclEntry;
import java.nio.file.attribute.AclEntryFlag;
import java.nio.file.attribute.AclEntryPermission;
import java.nio.file.attribute.AclEntryType;
import java.nio.file.attribute.AclFileAttributeView;
import java.nio.file.attribute.UserPrincipal;
import java.security.GeneralSecurityException;
import java.security.KeyFactory;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.PublicKey;
import java.security.SecureRandom;
import java.security.Signature;
import java.security.spec.X509EncodedKeySpec;
import java.util.Arrays;
import java.util.Base64;
import java.util.EnumSet;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import zelesta.boot.NativeGuard;

public final class NativeDelivery {
    private static final SecureRandom SECURE_RANDOM = new SecureRandom();
    private static final int NONCE_LENGTH = 12;
    private static final int TAG_BITS = 128;
    private static final long MAX_DOWNLOAD_BYTES = 268435456L;

    private NativeDelivery() {
    }

    public static DeliveredNative obtain(String secret) throws Exception {
        cleanupSessionNatives();
        JsonObject json = Api.postJson("/launcher/native", Map.of(), secret);
        String text2 = json.has("sha256") && !json.get("sha256").isJsonNull() ? json.get("sha256").getAsString() : null;
        byte[] bytes = parseSha256(text2);
        String text3 = json.has("signature") && !json.get("signature").isJsonNull() ? json.get("signature").getAsString() : null;
        verifyLibrarySignature(bytes, text3);
        String payloadKey = ModulePackage.unwrapPayloadKey(json.get("envelope").getAsString(), secret);
        byte[] cached = loadCached();
        if (cached == null || !matchesSha256(cached, bytes)) {
            byte[] retryOnIoError = Api.retryOnIoError(() -> download(json.get("url").getAsString()));
            cached = decrypt(retryOnIoError, HexFormat.of().parseHex(payloadKey));
            if (!matchesSha256(cached, bytes)) {
                throw new SecurityException("E301");
            }

            storeInCache(cached);
        }

        Path path = writeLibrary(cached);
        if (isAuthenticodeRequired() && NativeGuard.isLoaded() && !NativeGuard.verifyAuthenticode(path.toString())) {
            deleteLibrary(path);
            throw new SecurityException("E302");
        } else {
            return new DeliveredNative(path, HexFormat.of().formatHex(bytes));
        }
    }

    static boolean isAuthenticodeRequired() {
        return "true".equalsIgnoreCase(System.getProperty("zelesta.requireAuthenticode"))
            || "1".equals(System.getenv("ZELESTA_REQUIRE_AUTHENTICODE"));
    }

    static void verifyLibrarySignature(byte[] bytes, String text) throws Exception {
        if (BuildInfo.INSTALLER_PUBLIC_KEY.isEmpty()) {
            throw new SecurityException("E303");
        } else if (text != null && !text.isBlank()) {
            PublicKey publicKey = KeyFactory.getInstance("Ed25519")
                .generatePublic(new X509EncodedKeySpec(Base64.getDecoder().decode(BuildInfo.INSTALLER_PUBLIC_KEY)));
            Signature signature = Signature.getInstance("Ed25519");
            signature.initVerify(publicKey);
            signature.update("ZLS-NATIVE-DLL-V1\u0000".getBytes(StandardCharsets.US_ASCII));
            signature.update(bytes);
            if (!signature.verify(Base64.getDecoder().decode(text.trim()))) {
                throw new SecurityException("E305");
            }
        } else {
            throw new SecurityException("E304");
        }
    }

    static byte[] parseSha256(String text) {
        if (text != null && text.length() == 64) {
            try {
                return HexFormat.of().parseHex(text);
            } catch (IllegalArgumentException exception) {
                throw new SecurityException("E306", exception);
            }
        } else {
            throw new SecurityException("E306");
        }
    }

    static boolean matchesSha256(byte[] bytes, byte[] bytes2) throws NoSuchAlgorithmException {
        return MessageDigest.isEqual(MessageDigest.getInstance("SHA-256").digest(bytes), bytes2);
    }

    private static byte[] download(String text) throws IOException, InterruptedException {
        HttpRequest httpRequest = Api.requestBuilder(text).GET().build();
        HttpResponse<InputStream> httpResponse = Api.downloadClient().send(httpRequest, BodyHandlers.ofInputStream());
        if (httpResponse.statusCode() != 200) {
            throw new IOException("E307:" + httpResponse.statusCode());
        } else {
            byte[] bytes;
            try (InputStream body = httpResponse.body()) {
                ByteArrayOutputStream byteArrayOutputStream = new ByteArrayOutputStream();
                byte[] bytes2 = new byte[65536];
                long l = 0L;

                int i;
                while ((i = body.read(bytes2)) != -1) {
                    l += i;
                    if (l > MAX_DOWNLOAD_BYTES) {
                        throw new IOException("E308");
                    }

                    byteArrayOutputStream.write(bytes2, 0, i);
                }

                bytes = byteArrayOutputStream.toByteArray();
            }

            return bytes;
        }
    }

    private static byte[] decrypt(byte[] bytes, byte[] bytes2) throws IOException {
        byte[] bytes3;
        try {
            if (bytes.length <= 28) {
                throw new IOException("E309");
            }

            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(2, new SecretKeySpec(bytes2, "AES"), new GCMParameterSpec(TAG_BITS, bytes, 0, 12));
            bytes3 = cipher.doFinal(bytes, 12, bytes.length - 12);
        } catch (GeneralSecurityException exception) {
            throw new IOException("E310", exception);
        } finally {
            Arrays.fill(bytes2, (byte)0);
        }

        return bytes3;
    }

    public static void cleanupSessionNatives() {
        try (Stream<Path> stream = Files.list(Dirs.GAME.resolve("natives"))) {
            stream.filter(path -> path.getFileName().toString().startsWith("zln-")).forEach(path2 -> {
                try {
                    Files.setAttribute(path2, "dos:readonly", false);
                } catch (Exception ignored) {
                }

                try {
                    Files.deleteIfExists(path2);
                } catch (IOException ignored2) {
                }
            });
        } catch (IOException ignored3) {
        }
    }

    private static byte[] loadCached() {
        try {
            Path file = Dirs.GAME.resolve("natives").resolve("native.bin");
            if (!Files.isRegularFile(file)) {
                return null;
            }

            byte[] cryptUnprotectData = Crypt32Util.cryptUnprotectData(Files.readAllBytes(file));
            if (cryptUnprotectData == null) {
                return null;
            }

            Path manifest = Dirs.GAME.resolve("natives").resolve("native.json");
            if (!Files.isRegularFile(manifest)) {
                return null;
            }

            String json = Files.readString(manifest, StandardCharsets.UTF_8);
            int start = json.indexOf("\"sha256\":\"");
            if (start < 0) {
                return null;
            }

            String sha = json.substring(start + 10, start + 74);
            return matchesSha256(cryptUnprotectData, parseSha256(sha)) ? cryptUnprotectData : null;
        } catch (Exception exception) {
            System.err.println("[NativeDelivery] cache read failed: " + exception.getMessage());
            return null;
        }
    }

    private static void storeInCache(byte[] bytes) throws Exception {
        Path path = Dirs.GAME.resolve("natives");
        Files.createDirectories(path);
        byte[] cryptProtectData = Crypt32Util.cryptProtectData(bytes);
        Files.write(path.resolve("native.bin"), cryptProtectData);
        String text = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));
        Files.writeString(path.resolve("native.json"), "{\"sha256\":\"" + text + "\"}", StandardCharsets.UTF_8);
    }

    public static Path writeLibrary(byte[] bytes) throws IOException {
        Path path = Dirs.GAME.resolve("natives");
        Files.createDirectories(path);
        restrictDirectoryAccess(path);
        byte[] bytes2 = new byte[8];
        SECURE_RANDOM.nextBytes(bytes2);
        Path path2 = path.resolve("zln-" + HexFormat.of().formatHex(bytes2) + ".dll");
        Files.write(path2, bytes, StandardOpenOption.CREATE_NEW);
        Files.setAttribute(path2, "dos:hidden", true);
        byte[] allBytes = Files.readAllBytes(path2);
        if (!MessageDigest.isEqual(allBytes, bytes)) {
            Files.deleteIfExists(path2);
            throw new SecurityException("E311");
        } else {
            return path2;
        }
    }

    private static void restrictDirectoryAccess(Path path) {
        try {
            AclFileAttributeView fileAttributeView = Files.getFileAttributeView(path, AclFileAttributeView.class);
            if (fileAttributeView == null) {
                return;
            }

            UserPrincipal owner = Files.getOwner(path);
            UserPrincipal userPrincipal = path.getFileSystem().getUserPrincipalLookupService().lookupPrincipalByName("SYSTEM");
            EnumSet<AclEntryFlag> enumSet = EnumSet.of(AclEntryFlag.FILE_INHERIT, AclEntryFlag.DIRECTORY_INHERIT);
            fileAttributeView.setAcl(
                List.of(
                    AclEntry.newBuilder()
                        .setType(AclEntryType.ALLOW)
                        .setPrincipal(owner)
                        .setPermissions(EnumSet.allOf(AclEntryPermission.class))
                        .setFlags(enumSet)
                        .build(),
                    AclEntry.newBuilder()
                        .setType(AclEntryType.ALLOW)
                        .setPrincipal(userPrincipal)
                        .setPermissions(EnumSet.allOf(AclEntryPermission.class))
                        .setFlags(enumSet)
                        .build()
                )
            );
        } catch (IOException exception) {
            System.err.println("[NativeDelivery] natives directory ACL fallback to profile defaults: " + exception.getMessage());
        }
    }

    public static void deleteLibrary(Path path) {
        if (path != null) {
            try {
                Files.setAttribute(path, "dos:readonly", false);
            } catch (Exception ignored) {
            }

            try {
                Files.deleteIfExists(path);
            } catch (IOException ignored2) {
            }
        }
    }

    public record DeliveredNative(Path path, String sha256) {
    }
}
