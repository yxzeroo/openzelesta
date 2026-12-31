package zelesta.launcher;

import java.nio.charset.StandardCharsets;

public final class StringVeil {
    private StringVeil() {
    }

    public static String decrypt(byte[] bytes, int i) {
        byte[] bytes2 = new byte[bytes.length];
        int i2 = i;

        for (int j = 0; j < bytes.length; j++) {
            i2 = i2 * 1664525 + 1013904223;
            byte b = (byte)((bytes[j] & 255) >>> 3 | bytes[j] << 5 & 0xFF);
            bytes2[j] = (byte)(b ^ i2 & 0xFF);
        }

        return new String(bytes2, StandardCharsets.UTF_8);
    }

    public static byte[] encrypt(String text, int i) {
        byte[] bytes = text.getBytes(StandardCharsets.UTF_8);
        byte[] bytes2 = new byte[bytes.length];
        int i2 = i;

        for (int j = 0; j < bytes.length; j++) {
            i2 = i2 * 1664525 + 1013904223;
            byte b = (byte)(bytes[j] ^ i2 & 0xFF);
            bytes2[j] = (byte)(b << 3 & 0xFF | (b & 255) >>> 5);
        }

        return bytes2;
    }
}
