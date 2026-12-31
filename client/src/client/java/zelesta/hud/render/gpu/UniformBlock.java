package zelesta.hud.render.gpu;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import org.joml.Matrix4fc;

@Environment(EnvType.CLIENT)
public final class UniformBlock {
    public static final String NAME_KEY = "MineeParams";
    private static final Pattern BLOCK_PATTERN = Pattern.compile("layout\\s*\\(\\s*std140\\s*\\)\\s*uniform\\s+MineeParams\\s*\\{([^}]*)}");
    private static final Pattern FIELD_PATTERN = Pattern.compile(
        "^\\s*(float|int|bool|vec2|vec3|vec4|ivec2|ivec3|ivec4|mat4)\\s+([A-Za-z_][A-Za-z0-9_]*)\\s*(?:\\[\\s*(\\d+)\\s*])?\\s*;"
    );
    private final List<Entry> extract1;
    private final Map<String, Entry> entriesByName = new HashMap<>();
    private final int size;

    private UniformBlock(List<Entry> extract, int size2) {
        this.extract1 = extract;
        this.size = size2;

        for (Entry entry : extract) {
            this.entriesByName.put(entry.name(), entry);
        }
    }

    public static UniformBlock empty() {
        return new UniformBlock(List.of(), 0);
    }

    public static UniformBlock parse(String text) {
        Matcher matcher = BLOCK_PATTERN.matcher(stripComments(text));
        if (!matcher.find()) {
            return empty();
        } else {
            List<Entry> entries = new ArrayList<>();
            int offset = 0;

            for (String text2 : matcher.group(1).split(";")) {
                if (!text2.isBlank()) {
                    Matcher matcher2 = FIELD_PATTERN.matcher(text2 + ";");
                    if (!matcher2.find()) {
                        throw new IllegalArgumentException("Unknown uniform block field: : '" + text2.trim() + "'");
                    }

                    String type = matcher2.group(1);
                    boolean flag = matcher2.group(3) != null;
                    int count = flag ? Integer.parseInt(matcher2.group(3)) : 1;
                    int i3 = sizeOf(type);
                    int i4 = flag ? 16 : alignmentOf(type);
                    int stride = flag ? roundUp(i3, 16) : i3;
                    offset = roundUp(offset, i4);
                    entries.add(new Entry(matcher2.group(2), type, count, offset, stride));
                    offset += flag ? stride * count : i3;
                }
            }

            return new UniformBlock(List.copyOf(entries), roundUp(offset, 16));
        }
    }

    private static String stripComments(String text) {
        return text.replaceAll("(?s)/\\*.*?\\*/", "").replaceAll("//[^\\n]*", "");
    }

    private static int sizeOf(String text) {
        switch (text) {
            case "mat4":
                return 64;
            case "vec2":
            case "ivec2":
                return 8;
            case "vec3":
            case "ivec3":
                return 12;
            case "vec4":
            case "ivec4":
                return 16;
        }

        return 4;
    }

    private static int alignmentOf(String text) {
        switch (text) {
            case "mat4":
            case "vec3":
            case "vec4":
            case "ivec3":
            case "ivec4":
                return 16;
            case "vec2":
            case "ivec2":
                return 8;
        }

        return 4;
    }

    private static int roundUp(int i, int i2) {
        return (i + i2 - 1) / i2 * i2;
    }

    public int size() {
        return this.size;
    }

    public Entry field(String text) {
        return this.entriesByName.get(text);
    }

    public List<Entry> extract1() {
        return this.extract1;
    }

    public ByteBuffer newValues() {
        return ByteBuffer.allocate(Math.max(this.size, 16)).order(ByteOrder.nativeOrder());
    }

    static void write(ByteBuffer byteBuffer, Entry entry, float[] floats) {
        for (int i = 0; i < floats.length; i++) {
            put(byteBuffer, entry, i, floats[i]);
        }
    }

    static void put(ByteBuffer byteBuffer, Entry entry, int i, float f) {
        int i2 = entry.at(i);
        if (i2 >= 0) {
            if (entry.integer()) {
                byteBuffer.putInt(i2, Math.round(f));
            } else {
                byteBuffer.putFloat(i2, f);
            }
        }
    }

    static void put(ByteBuffer byteBuffer, Entry entry, int i, int i2) {
        int i3 = entry.at(i);
        if (i3 >= 0) {
            if (entry.integer()) {
                byteBuffer.putInt(i3, i2);
            } else {
                byteBuffer.putFloat(i3, i2);
            }
        }
    }

    static void write(ByteBuffer byteBuffer, Entry entry, Matrix4fc matrix4fc) {
        if (entry.type().equals("mat4")) {
            matrix4fc.get(entry.offset(), byteBuffer);
        }
    }

    @Environment(EnvType.CLIENT)
    public record Entry(String name, String type, int count, int offset, int stride, int channels, boolean integer) {
        Entry(String name, String type, int count, int offset, int stride) {
            this(name, type, count, offset, stride, componentCount(type), type.equals("int") || type.equals("bool") || type.startsWith("ivec"));
        }

        int at(int i) {
            int i2 = i / this.channels;
            return i2 >= this.count ? -1 : this.offset + i2 * this.stride + i % this.channels * 4;
        }

        private static int componentCount(String text) {
            switch (text) {
                case "mat4":
                    return 16;
                case "vec2":
                case "ivec2":
                    return 2;
                case "vec3":
                case "ivec3":
                    return 3;
                case "vec4":
                case "ivec4":
                    return 4;
            }

            return 1;
        }
    }
}
