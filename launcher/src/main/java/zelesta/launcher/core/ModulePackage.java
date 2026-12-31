package zelesta.launcher.core;

import java.io.ByteArrayOutputStream;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.util.Arrays;
import java.util.Base64;
import javax.crypto.Cipher;
import javax.crypto.Mac;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;

public final class ModulePackage {
    private static final int KEY_LENGTH = 32;
    private static final int NONCE_LENGTH = 12;
    private static final int TAG_BITS = 128;
    private static final byte[] PACKAGE_MAGIC = new byte[]{90, 80, 75, 71, 51};
    private static final byte[] PACKAGE_AAD = "ZLS-ZPKG-V3".getBytes(StandardCharsets.UTF_8);
    private static final int HEADER_LENGTH = PACKAGE_MAGIC.length + 4;
    private static final byte[] ENVELOPE_INFO = "zelesta-payload-envelope-v1".getBytes(StandardCharsets.UTF_8);

    private ModulePackage() {
    }

    public static String unwrapPayloadKey(String envelope, String secret) {
        byte[] bytes = Base64.getDecoder().decode(envelope);
        if (bytes.length <= 28) {
            throw new SecurityException("invalid payload key envelope");
        }

        byte[] nonce = Arrays.copyOfRange(bytes, 0, 12);
        byte[] key = hkdf(secret.getBytes(StandardCharsets.UTF_8), nonce, ENVELOPE_INFO, 32);

        try {
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.DECRYPT_MODE, new SecretKeySpec(key, "AES"), new GCMParameterSpec(128, nonce));
            byte[] plain = cipher.doFinal(bytes, 12, bytes.length - 12);
            String payloadKey = new String(plain, StandardCharsets.UTF_8);
            Arrays.fill(plain, (byte)0);
            if (payloadKey.length() != 64 || !isLowerHex(payloadKey)) {
                throw new SecurityException("invalid payload key envelope");
            }

            return payloadKey;
        } catch (GeneralSecurityException exception) {
            throw new SecurityException("payload key envelope failed", exception);
        } finally {
            Arrays.fill(key, (byte)0);
        }
    }

    public static byte[] decryptPackage(byte[] bytes, String text) {
        byte[] bytes2 = parseKey(text);
        byte[] bytes3 = null;

        byte[] bytes4;
        try {
            if (bytes.length <= 28) {
                throw new SecurityException("invalid package encryption");
            }

            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(2, new SecretKeySpec(bytes2, "AES"), new GCMParameterSpec(128, bytes, 0, 12));
            cipher.updateAAD(PACKAGE_AAD);
            bytes3 = cipher.doFinal(bytes, 12, bytes.length - 12);
            if (bytes3.length <= HEADER_LENGTH || Arrays.mismatch(bytes3, 0, PACKAGE_MAGIC.length, PACKAGE_MAGIC, 0, PACKAGE_MAGIC.length) >= 0) {
                throw new SecurityException("invalid package encryption");
            }

            int intValue = ByteBuffer.wrap(bytes3, PACKAGE_MAGIC.length, 4).getInt();
            if (intValue != bytes3.length - HEADER_LENGTH) {
                throw new SecurityException("invalid package encryption");
            }

            bytes4 = Arrays.copyOfRange(bytes3, HEADER_LENGTH, bytes3.length);
        } catch (GeneralSecurityException exception) {
            throw new SecurityException("package decryption failed", exception);
        } finally {
            if (bytes3 != null) {
                Arrays.fill(bytes3, (byte)0);
            }

            Arrays.fill(bytes2, (byte)0);
        }

        return bytes4;
    }

    static byte[] parseKey(String text) {
        if (text != null && text.length() == 64 && isLowerHex(text)) {
            byte[] bytes = new byte[32];

            for (int i = 0; i < 32; i++) {
                bytes[i] = (byte)Integer.parseInt(text.substring(i * 2, i * 2 + 2), 16);
            }

            return bytes;
        } else {
            throw new SecurityException("invalid package encryption");
        }
    }

    private static boolean isLowerHex(String text) {
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if ((c < '0' || c > '9') && (c < 'a' || c > 'f')) {
                return false;
            }
        }

        return true;
    }

    static byte[] hkdf(byte[] bytes, byte[] bytes2, byte[] bytes3, int i) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(bytes2.length == 0 ? new byte[32] : bytes2, "HmacSHA256"));
            byte[] bytes4 = mac.doFinal(bytes);
            mac.init(new SecretKeySpec(bytes4, "HmacSHA256"));
            ByteArrayOutputStream byteArrayOutputStream = new ByteArrayOutputStream();
            byte[] bytes5 = new byte[0];

            for (int j = 1; byteArrayOutputStream.size() < i; j++) {
                mac.update(bytes5);
                mac.update(bytes3);
                mac.update((byte)j);
                bytes5 = mac.doFinal();
                byteArrayOutputStream.writeBytes(bytes5);
            }

            return Arrays.copyOf(byteArrayOutputStream.toByteArray(), i);
        } catch (GeneralSecurityException exception) {
            throw new IllegalStateException("hkdf unavailable", exception);
        }
    }
}
