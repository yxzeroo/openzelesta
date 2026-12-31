package zelesta.launcher.core;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.security.KeyFactory;
import java.security.PublicKey;
import java.security.Signature;
import java.security.spec.X509EncodedKeySpec;
import java.util.Base64;
import java.util.UUID;

public final class InstallerStamp {
    private static final int MAX_METADATA_BYTES = 8192;

    private InstallerStamp() {
    }

    public static boolean isPackaged() {
        return System.getProperty("jpackage.app-path") != null;
    }

    private static Path metadataPath() {
        if (!isPackaged()) {
            String property = System.getProperty("zelesta.installer");
            if (property != null) {
                return Path.of(property);
            }
        }

        String appPath = System.getProperty("jpackage.app-path");
        return appPath == null ? null : Path.of(appPath).resolveSibling("build-metadata.json");
    }

    public static Stamp readStamp() {
        Path metadataPath2 = metadataPath();
        if (metadataPath2 != null && Files.isRegularFile(metadataPath2)) {
            try {
                if (Files.size(metadataPath2) > 8192L) {
                    return null;
                } else {
                    JsonObject json = JsonParser.parseString(Files.readString(metadataPath2)).getAsJsonObject();
                    byte[] bytes = Base64.getDecoder().decode(json.get("payload").getAsString());
                    byte[] bytes2 = Base64.getDecoder().decode(json.get("signature").getAsString());
                    if (!verifySignature(bytes, bytes2)) {
                        return null;
                    } else {
                        JsonObject json2 = JsonParser.parseString(new String(bytes, StandardCharsets.UTF_8)).getAsJsonObject();
                        String toString = UUID.fromString(json2.get("buildSignatureId").getAsString()).toString();
                        return new Stamp(toString);
                    }
                }
            } catch (Exception exception) {
                return null;
            }
        } else {
            return null;
        }
    }

    private static boolean verifySignature(byte[] bytes, byte[] bytes2) throws Exception {
        if (BuildInfo.INSTALLER_PUBLIC_KEY.isEmpty()) {
            return false;
        } else {
            PublicKey publicKey = KeyFactory.getInstance("Ed25519")
                .generatePublic(new X509EncodedKeySpec(Base64.getDecoder().decode(BuildInfo.INSTALLER_PUBLIC_KEY)));
            Signature signature = Signature.getInstance("Ed25519");
            signature.initVerify(publicKey);
            signature.update("ZLS-INSTALLER-V2\u0000".getBytes(StandardCharsets.US_ASCII));
            signature.update(bytes);
            return signature.verify(bytes2);
        }
    }

    public static boolean isBlocked(String text) {
        try {
            if (Files.exists(Dirs.BLOCKED) && Files.readAllLines(Dirs.BLOCKED).contains(text)) {
                return true;
            }
        } catch (Exception exception) {
            return false;
        }

        return false;
    }

    public static void block(String text) {
        try {
            Files.writeString(Dirs.BLOCKED, text + System.lineSeparator(), StandardOpenOption.CREATE, StandardOpenOption.APPEND);
        } catch (Exception ignored) {
        }
    }

    public static boolean isUuid(String text) {
        if (text != null) {
            try {
                if (UUID.fromString(text.trim()).toString().equalsIgnoreCase(text.trim())) {
                    return true;
                }
            } catch (Exception exception) {
                return false;
            }
        }

        return false;
    }

    public record Stamp(String buildSignatureId) {
    }
}
