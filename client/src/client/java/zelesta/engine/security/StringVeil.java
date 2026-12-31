package zelesta.engine.security;

import java.nio.charset.StandardCharsets;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;

@Environment(EnvType.CLIENT)
public final class StringVeil {
    private StringVeil() {
    }

    public static int foldSeed(int i) {
        int h = i ^ 0xA17C3F59;
        h *= 0x85EBCA6B;
        h ^= h >>> 13;
        h *= 0xC2B2AE35;
        h ^= h >>> 16;
        return h;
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
