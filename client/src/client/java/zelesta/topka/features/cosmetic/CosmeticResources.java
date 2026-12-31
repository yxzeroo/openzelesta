package zelesta.topka.features.cosmetic;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.util.Identifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@Environment(EnvType.CLIENT)
public final class CosmeticResources {
    public static final Logger LOGGER = LoggerFactory.getLogger("client/Cosmetics");
    public static final String NAMESPACE = "zelesta";

    private CosmeticResources() {
    }

    public static Identifier id(String path) {
        return Identifier.of(NAMESPACE, path);
    }

    public static String read(String text) {
        String text2 = "/assets/zelesta/" + text;

        try (InputStream resourceAsStream = CosmeticResources.class.getResourceAsStream(text2)) {
            if (resourceAsStream == null) {
                LOGGER.warn("Missing resource {}", text2);
                return "{}";
            }

            byte[] allBytes = resourceAsStream.readAllBytes();
            if (allBytes.length > 16777216) {
                LOGGER.warn("Resource {} exceeds size limit: {} bytes", text2, allBytes.length);
                return "{}";
            }

            if (allBytes.length >= 4 && allBytes[0] == 90 && allBytes[1] == 71 && allBytes[2] == 69 && allBytes[3] == 79) {
                byte[] bytes = new byte[allBytes.length - 4];

                for (int i = 0; i < bytes.length; i++) {
                    bytes[i] = (byte)(allBytes[i + 4] ^ 92 ^ i * 37 & 0xFF);
                }

                return new String(bytes, StandardCharsets.UTF_8);
            } else {
                return new String(allBytes, StandardCharsets.UTF_8);
            }
        } catch (Exception exception) {
            LOGGER.warn("Failed to read cosmetic resource {}: {}", text2, exception.getMessage());
            return "{}";
        }
    }

    public static boolean exists(String text) {
        return CosmeticResources.class.getResource("/assets/zelesta/" + text) != null;
    }
}
