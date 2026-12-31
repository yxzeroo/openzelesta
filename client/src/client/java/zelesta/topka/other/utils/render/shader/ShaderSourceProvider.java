package zelesta.topka.other.utils.render.shader;

import com.mojang.blaze3d.shaders.ShaderType;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.HashSet;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.MinecraftClient;
import net.minecraft.resource.Resource;
import net.minecraft.resource.ResourceManager;
import net.minecraft.util.Identifier;

@Environment(EnvType.CLIENT)
public final class ShaderSourceProvider {
    private static final byte[] XOR_KEY = "Nightix//shader-veil//2026".getBytes(StandardCharsets.UTF_8);
    private static final String CLIENT = "client";
    private static final String SHADERS_INCLUDE_ = "shaders/include/";
    private static final Pattern NON_ASCII = Pattern.compile("[^\\x00-\\x7F]");

    private ShaderSourceProvider() {
    }

    public static String getSource(Identifier identifier, ShaderType shaderType) {
        if (identifier != null && CLIENT.equals(identifier.getNamespace())) {
            String text = shaderType == ShaderType.VERTEX ? "vsh" : "fsh";
            String text2 = identifier.getPath() + "|" + text;
            String text3 = ShaderSourceList.SOURCES.get(text2);
            if (text3 == null) {
                return null;
            } else {
                String text4 = decrypt(text3);
                Identifier identifier2 = Identifier.of(identifier.getNamespace(), "shaders/" + identifier.getPath() + "." + text);
                String imports = resolveImports(text4, identifier2, new HashSet<>());
                return NON_ASCII.matcher(removeDuplicateVersions(imports)).replaceAll("");
            }
        } else {
            return null;
        }
    }

    private static String removeDuplicateVersions(String text) {
        StringBuilder builder = new StringBuilder(text.length());
        boolean flag = false;

        for (String text2 : text.split("\n", -1)) {
            if (text2.trim().startsWith("#version")) {
                if (flag) {
                    continue;
                }

                flag = true;
            }

            builder.append(text2).append('\n');
        }

        return builder.toString();
    }

    private static String decrypt(String text) {
        byte[] bytes = Base64.getDecoder().decode(text);
        byte[] bytes2 = new byte[bytes.length];

        for (int i = 0; i < bytes.length; i++) {
            bytes2[i] = (byte)(bytes[i] ^ XOR_KEY[i % XOR_KEY.length]);
        }

        return new String(bytes2, StandardCharsets.UTF_8);
    }

    private static String resolveImports(String text, Identifier identifier, Set<String> set) {
        StringBuilder builder = new StringBuilder(text.length() + 256);

        for (String text2 : text.split("\n", -1)) {
            String text3 = text2.trim();
            if (text3.startsWith("#moj_import")) {
                Identifier identifier2 = parseImportId(text3, identifier);
                if (identifier2 != null) {
                    if (set.add(identifier2.toString())) {
                        String resource = readResource(identifier2);
                        if (resource != null) {
                            builder.append(resolveImports(resource, identifier2, set));
                            if (builder.length() > 0 && builder.charAt(builder.length() - 1) != '\n') {
                                builder.append('\n');
                            }
                        }
                    }
                    continue;
                }
            }

            builder.append(text2).append('\n');
        }

        return builder.toString();
    }

    private static Identifier parseImportId(String text, Identifier identifier) {
        int i = text.indexOf(60);
        int i2 = text.indexOf(62);
        if (i >= 0 && i2 > i) {
            String id = text.substring(i + 1, i2).trim();
            Identifier identifier2 = Identifier.of(id);
            return Identifier.of(identifier2.getNamespace(), SHADERS_INCLUDE_ + identifier2.getPath());
        } else {
            int i3 = text.indexOf(34);
            int i4 = text.lastIndexOf(34);
            if (i3 >= 0 && i4 > i3) {
                String text2 = text.substring(i3 + 1, i4).trim();
                String path = identifier.getPath();
                int i5 = path.lastIndexOf(47);
                String text3 = i5 >= 0 ? path.substring(0, i5 + 1) : "";
                return Identifier.of(identifier.getNamespace(), text3 + text2);
            } else {
                return null;
            }
        }
    }

    private static String readResource(Identifier id) {
        try {
            MinecraftClient client = MinecraftClient.getInstance();
            if (client == null) {
                return null;
            } else {
                ResourceManager resourceManager = client.getResourceManager();
                if (resourceManager == null) {
                    return null;
                } else {
                    Optional<Resource> resource = resourceManager.getResource(id);
                    if (resource.isEmpty()) {
                        return null;
                    } else {
                        String text;
                        try (InputStream inputStream = resource.get().getInputStream()) {
                            text = new String(inputStream.readAllBytes(), StandardCharsets.UTF_8);
                        }

                        return text;
                    }
                }
            }
        } catch (Exception exception) {
            return null;
        }
    }
}
