package zelesta.topka.features.module.impl.render.cars;

import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.zip.DataFormatException;
import java.util.zip.Inflater;
import javax.imageio.ImageIO;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import org.lwjgl.system.MemoryUtil;

@Environment(EnvType.CLIENT)
public final class MountModel {
    public static final int BODY = 0;
    public static final int WHEEL_FL = 1;
    public static final int WHEEL_FR = 2;
    public static final int WHEEL_RL = 3;
    public static final int WHEEL_RR = 4;
    public static final int HUB_FL = 5;
    public static final int HUB_FR = 6;
    public static final int HUB_RL = 7;
    public static final int HUB_RR = 8;
    public static final int STEER = 9;
    public static final int FORK = 10;
    public static final int SWING = 11;
    public static final int CRANK = 12;
    public static final int PEDAL_L = 13;
    public static final int PEDAL_R = 14;
    public static final int TRAINER = 15;
    public static final int NEEDLE_0 = 16;
    public static final int PARTS = 24;
    public static final int GENERIC = 0;
    public static final int PAINT = 1;
    public static final int GLASS = 2;
    public static final int LENS = 3;
    public static final int CHROME = 4;
    public static final int RUBBER = 5;
    public static final int CARBON = 6;
    public static final int LEATHER = 7;
    public static final int EMISSIVE = 8;
    public static final int DISPLAY = 9;
    public static final int OPAQUE = 0;
    public static final int MASK = 1;
    public static final int BLEND = 2;
    public static final int STRIDE = 28;
    public final String id;
    public final float[] lo;
    public final float[] hi;
    public final int groundTexture;
    public final float[] groundLo;
    public final float[] groundHi;
    public final List<Entry> materials;
    public final List<DrawRange> draws;
    public final List<Texture> images;
    public ByteBuffer vertices;
    public ByteBuffer indices;
    public final int vertexCount;
    public final int indexCount;

    private MountModel(
        String id,
        float[] lo,
        float[] hi,
        List<Entry> materials,
        List<DrawRange> draws,
        List<Texture> images,
        ByteBuffer vertices,
        ByteBuffer indices,
        int vertexCount,
        int indexCount,
        int groundTexture,
        float[] groundLo,
        float[] groundHi
    ) {
        this.id = id;
        this.lo = lo;
        this.hi = hi;
        this.materials = materials;
        this.draws = draws;
        this.images = images;
        this.vertices = vertices;
        this.indices = indices;
        this.vertexCount = vertexCount;
        this.indexCount = indexCount;
        this.groundTexture = groundTexture;
        this.groundLo = groundLo;
        this.groundHi = groundHi;
    }

    public static CompletableFuture<MountModel> load(String text) {
        return CompletableFuture.supplyAsync(() -> {
            try {
                return readVehicleModel(text);
            } catch (Exception exception) {
                throw new IllegalStateException("Could not load vehicle " + text, exception);
            }
        });
    }

    public void releaseCpu() {
        if (this.vertices != null) {
            MemoryUtil.memFree(this.vertices);
        }

        if (this.indices != null) {
            MemoryUtil.memFree(this.indices);
        }

        this.vertices = null;
        this.indices = null;

        for (Texture image : this.images) {
            if (image.levels != null) {
                for (ByteBuffer level : image.levels) {
                    MemoryUtil.memFree(level);
                }

                image.levels = null;
            }
        }
    }

    private static MountModel readVehicleModel(String text) throws IOException, DataFormatException {
        byte[] bytes;
        try (InputStream resourceAsStream = MountModel.class.getResourceAsStream("/assets/client/garage/" + text + ".pgv")) {
            if (resourceAsStream == null) {
                throw new IOException("missing " + text);
            }

            bytes = resourceAsStream.readAllBytes();
        }

        ByteBuffer byteBuffer = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN);
        byte[] bytes2 = new byte[4];
        byteBuffer.get(bytes2);
        if (bytes2[0] == 80 && bytes2[1] == 71 && bytes2[2] == 86 && bytes2[3] == 49) {
            byte[] bytes3 = new byte[byteBuffer.getInt()];
            byteBuffer.get(bytes3);
            JsonObject json = new Gson().fromJson(new String(bytes3, StandardCharsets.UTF_8), JsonObject.class);
            int intValue = byteBuffer.getInt();
            int intValue2 = byteBuffer.getInt();
            byte[] input = new byte[intValue2];
            byteBuffer.get(input);
            byte[] bytes5 = new byte[intValue];
            Inflater inflater = new Inflater();
            inflater.setInput(input);
            int i = 0;

            while (i < intValue && !inflater.finished()) {
                i += inflater.inflate(bytes5, i, intValue - i);
            }

            inflater.end();
            if (i != intValue) {
                throw new IOException("short mesh data");
            } else {
                float[] floatArray = toFloatArray(json.getAsJsonArray("lo"));
                float[] floatArray2 = toFloatArray(json.getAsJsonArray("hi"));
                int verts = json.get("verts").getAsInt();
                int indices = json.get("indices").getAsInt();
                ArrayList<Entry> entries = new ArrayList<>();

                for (JsonElement jsonElement : json.getAsJsonArray("materials")) {
                    entries.add(parseMaterial(jsonElement.getAsJsonObject()));
                }

                ArrayList<DrawRange> datas = new ArrayList<>();
                float[][] floats3 = new float[json.getAsJsonArray("draws").size()][];
                int i4 = 0;

                for (JsonElement draw : json.getAsJsonArray("draws")) {
                    JsonObject json2 = draw.getAsJsonObject();
                    datas.add(
                        new DrawRange(
                            json2.get("mat").getAsInt(),
                            json2.get("part").getAsInt(),
                            json2.get("base").getAsInt(),
                            json2.get("verts").getAsInt(),
                            json2.get("first").getAsInt(),
                            json2.get("count").getAsInt()
                        )
                    );
                    floats3[i4++] = toFloatArray(json2.getAsJsonArray("uv"));
                }

                ByteBuffer byteBuffer2 = ByteBuffer.wrap(bytes5).order(ByteOrder.LITTLE_ENDIAN);
                short[][] s = new short[7][verts];

                for (int j = 0; j < 7; j++) {
                    short s2 = 0;

                    for (int k = 0; k < verts; k++) {
                        s2 += byteBuffer2.getShort();
                        s[j][k] = s2;
                    }
                }

                byte[] bytes6 = new byte[verts];
                byte[] bytes7 = new byte[verts];
                byte[] bytes8 = new byte[verts];
                byteBuffer2.get(bytes6);
                byteBuffer2.get(bytes7);
                byteBuffer2.get(bytes8);
                ByteBuffer vertices = MemoryUtil.memAlloc(verts * STRIDE).order(ByteOrder.nativeOrder());
                float f = (floatArray2[0] - floatArray[0]) / 65535.0F;
                float f2 = (floatArray2[1] - floatArray[1]) / 65535.0F;
                float f3 = (floatArray2[2] - floatArray[2]) / 65535.0F;

                for (int l = 0; l < datas.size(); l++) {
                    DrawRange data = datas.get(l);
                    float[] floats4 = floats3[l];
                    float f4 = floats4[2] / 65535.0F;
                    float f5 = floats4[3] / 65535.0F;

                    for (int m = data.baseVertex; m < data.baseVertex + data.vertexCount; m++) {
                        vertices.putFloat(floatArray[0] + (s[0][m] & '\uffff') * f);
                        vertices.putFloat(floatArray[1] + (s[1][m] & '\uffff') * f2);
                        vertices.putFloat(floatArray[2] + (s[2][m] & '\uffff') * f3);
                        vertices.putFloat(floats4[0] + (s[3][m] & '\uffff') * f4);
                        vertices.putFloat(floats4[1] + (s[4][m] & '\uffff') * f5);
                        int i5 = s[5][m] & '\uffff';
                        int i6 = s[6][m] & '\uffff';
                        vertices.put((byte)(i5 >>> 8)).put((byte)i5).put((byte)(i6 >>> 8)).put((byte)i6);
                        vertices.put(bytes6[m]).put(bytes7[m]).put(bytes8[m]).put((byte)0);
                    }
                }

                vertices.flip();
                ByteBuffer byteBuffer4 = MemoryUtil.memAlloc(indices * 4).order(ByteOrder.nativeOrder());
                int i7 = 0;

                for (int n = 0; n < indices; n++) {
                    i7 += byteBuffer2.getInt();
                    byteBuffer4.putInt(i7);
                }

                byteBuffer4.flip();
                ArrayList<Texture> helpers = new ArrayList<>();

                for (JsonElement texture : json.getAsJsonArray("textures")) {
                    JsonObject json3 = texture.getAsJsonObject();
                    byte[] bytes9 = new byte[json3.get("size").getAsInt()];
                    byteBuffer.get(bytes9);
                    helpers.add(decodeTexture(bytes9, json3.get("kind").getAsString()));
                }

                JsonObject ground = json.getAsJsonObject("meta").getAsJsonObject("ground");
                return new MountModel(
                    text,
                    floatArray,
                    floatArray2,
                    entries,
                    datas,
                    helpers,
                    vertices,
                    byteBuffer4,
                    verts,
                    indices,
                    ground.get("tex").getAsInt(),
                    toFloatArray(ground.getAsJsonArray("lo")),
                    toFloatArray(ground.getAsJsonArray("hi"))
                );
            }
        } else {
            throw new IOException("not a vehicle file");
        }
    }

    private static Entry parseMaterial(JsonObject json) {
        String alpha = json.get("alpha").getAsString();
        return new Entry(
            json.get("name").getAsString(),
            json.get("cls").getAsInt(),
            toFloatArray(json.getAsJsonArray("base")),
            json.get("metal").getAsFloat(),
            json.get("rough").getAsFloat(),
            json.get("coat").getAsFloat(),
            toFloatArray(json.getAsJsonArray("emissive")),
            json.get("emissive_gain").getAsFloat(),
            alpha.equals("BLEND") ? 2 : (alpha.equals("MASK") ? 1 : 0),
            json.get("cutoff").getAsFloat(),
            json.get("normal_scale").getAsFloat(),
            json.get("tint").getAsFloat(),
            json.get("tex_base").getAsInt(),
            json.get("tex_mr").getAsInt(),
            json.get("tex_normal").getAsInt(),
            json.get("tex_emissive").getAsInt()
        );
    }

    private static float[] toFloatArray(JsonArray jsonArray) {
        float[] floats = new float[jsonArray.size()];

        for (int i = 0; i < floats.length; i++) {
            floats[i] = jsonArray.get(i).getAsFloat();
        }

        return floats;
    }

    private static Texture decodeTexture(byte[] bytes, String kind) throws IOException {
        BufferedImage bufferedImage = ImageIO.read(new ByteArrayInputStream(bytes));
        if (bufferedImage == null) {
            throw new IOException("undecodable texture");
        } else {
            int width = bufferedImage.getWidth();
            int height = bufferedImage.getHeight();
            int[] rgb = bufferedImage.getRGB(0, 0, width, height, null, 0, width);
            int i = 32 - Integer.numberOfLeadingZeros(Math.min(width, height));
            ByteBuffer[] byteBuffers = new ByteBuffer[i];
            boolean flag = kind.equals("normal");
            int i2 = width;
            int i3 = height;

            for (int j = 0; j < i; j++) {
                ByteBuffer byteBuffer = MemoryUtil.memAlloc(i2 * i3 * 4);

                for (int i4 : rgb) {
                    byteBuffer.put((byte)(i4 >> 16)).put((byte)(i4 >> 8)).put((byte)i4).put((byte)(i4 >>> 24));
                }

                byteBuffer.flip();
                byteBuffers[j] = byteBuffer;
                if (j + 1 < i) {
                    rgb = downsample(rgb, i2, i3, flag);
                    i2 = Math.max(1, i2 >> 1);
                    i3 = Math.max(1, i3 >> 1);
                }
            }

            return new Texture(width, height, kind, byteBuffers);
        }
    }

    private static int[] downsample(int[] ints, int i, int i2, boolean flag) {
        int i3 = Math.max(1, i >> 1);
        int i4 = Math.max(1, i2 >> 1);
        int[] ints2 = new int[i3 * i4];

        for (int j = 0; j < i4; j++) {
            int i5 = Math.min(i2 - 1, j * 2);
            int i6 = Math.min(i2 - 1, j * 2 + 1);

            for (int k = 0; k < i3; k++) {
                int i7 = Math.min(i - 1, k * 2);
                int i8 = Math.min(i - 1, k * 2 + 1);
                int i9 = ints[i5 * i + i7];
                int i10 = ints[i5 * i + i8];
                int i11 = ints[i6 * i + i7];
                int i12 = ints[i6 * i + i8];
                int i13 = (i9 >>> 24) + (i10 >>> 24) + (i11 >>> 24) + (i12 >>> 24) + 2 >> 2;
                int i14 = (i9 >> 16 & 0xFF) + (i10 >> 16 & 0xFF) + (i11 >> 16 & 0xFF) + (i12 >> 16 & 0xFF) + 2 >> 2;
                int i15 = (i9 >> 8 & 0xFF) + (i10 >> 8 & 0xFF) + (i11 >> 8 & 0xFF) + (i12 >> 8 & 0xFF) + 2 >> 2;
                int i16 = (i9 & 0xFF) + (i10 & 0xFF) + (i11 & 0xFF) + (i12 & 0xFF) + 2 >> 2;
                if (flag) {
                    float f = i14 / 127.5F - 1.0F;
                    float f2 = i15 / 127.5F - 1.0F;
                    float f3 = i16 / 127.5F - 1.0F;
                    float f4 = (float)Math.sqrt(f * f + f2 * f2 + f3 * f3);
                    if (f4 > 1.0E-4F) {
                        i14 = Math.clamp((long)Math.round((f / f4 + 1.0F) * 127.5F), 0, 255);
                        i15 = Math.clamp((long)Math.round((f2 / f4 + 1.0F) * 127.5F), 0, 255);
                        i16 = Math.clamp((long)Math.round((f3 / f4 + 1.0F) * 127.5F), 0, 255);
                    }
                }

                ints2[j * i3 + k] = i13 << 24 | i14 << 16 | i15 << 8 | i16;
            }
        }

        return ints2;
    }

    @Environment(EnvType.CLIENT)
    public record DrawRange(int material, int part, int baseVertex, int vertexCount, int firstIndex, int indexCount) {
    }

    @Environment(EnvType.CLIENT)
    public record Entry(
        String name,
        int cls,
        float[] base,
        float metal,
        float rough,
        float coat,
        float[] emissive,
        float gain,
        int alpha,
        float cutoff,
        float normalScale,
        float tint,
        int texBase,
        int texMr,
        int texNormal,
        int texEmissive
    ) {
    }

    @Environment(EnvType.CLIENT)
    public static final class Texture {
        public final int width;
        public final int height;
        public final String kind;
        public ByteBuffer[] levels;

        Texture(int width, int height, String kind, ByteBuffer[] levels) {
            this.width = width;
            this.height = height;
            this.kind = kind;
            this.levels = levels;
        }
    }
}
