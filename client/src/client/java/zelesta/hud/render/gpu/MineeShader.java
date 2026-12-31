package zelesta.hud.render.gpu;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.pipeline.RenderPipeline.Builder;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.GpuTextureView;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.blaze3d.vertex.VertexFormat.DrawMode;
import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.gl.DynamicUniformStorage;
import net.minecraft.client.gl.DynamicUniformStorage.Uploadable;
import net.minecraft.client.gl.GpuSampler;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gl.UniformType;
import net.minecraft.client.texture.AbstractTexture;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.util.Identifier;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4fc;
import zelesta.hud.Minee;

@Environment(EnvType.CLIENT)
public final class MineeShader {
    private static final List<MineeShader> INSTANCES = new ArrayList<>();
    private final String name;
    private final Identifier vertexShaderId;
    private final Identifier fragmentShaderId;
    private final VertexFormat vertexFormat;
    private final DrawMode mode;
    private final List<String> samplers;
    private final boolean screenSpace;
    private final UniformBlock uniformBlock;
    private final ByteBuffer uniformValues;
    private final Map<String, TextureBinding> currentTextures = new LinkedHashMap<>();
    private final RenderPipeline[] pipelineCache = new RenderPipeline[BlendMode.values().length * State.values().length];
    @Nullable
    private DynamicUniformStorage<UniformData> dynamicUniformStorage;
    private boolean uniformsUploaded;
    private final Map<String, Values> uniformsByName = new HashMap<>();
    @Nullable
    private Map<String, TextureBinding> textureSnapshot;

    private MineeShader(String namespace, String name, String text, String text2, VertexFormat vertexFormat, DrawMode mode, List<String> texts) {
        this.name = name;
        this.vertexShaderId = Identifier.of(namespace, "core/" + text);
        this.fragmentShaderId = Identifier.of(namespace, "core/" + text2);
        this.vertexFormat = vertexFormat;
        this.mode = mode;
        this.samplers = List.copyOf(texts);
        this.screenSpace = text.equals("blit");
        UniformBlock uniformBlock = UniformBlock.parse(readSource("core/" + text2 + ".fsh"));
        if (uniformBlock.size() == 0) {
            uniformBlock = UniformBlock.parse(readSource("core/" + text + ".vsh"));
        }

        this.uniformBlock = uniformBlock;
        this.uniformValues = this.uniformBlock.newValues();
    }

    public static MineeShader create(String name, String text2, String text3, VertexFormat vertexFormat, DrawMode drawMode, String... strings) {
        return register(new MineeShader("zelesta", name, text2, text3, vertexFormat, drawMode, List.of(strings)));
    }

    public static MineeShader vanilla(String name, String text2, VertexFormat vertexFormat, DrawMode drawMode, String... strings) {
        return register(new MineeShader("minecraft", name, text2, text2, vertexFormat, drawMode, List.of(strings)));
    }

    private static MineeShader register(MineeShader shader) {
        synchronized (INSTANCES) {
            INSTANCES.add(shader);
            return shader;
        }
    }

    public static MineeShader create(String text, VertexFormat vertexFormat, DrawMode drawMode) {
        JsonObject json = JsonParser.parseString(readSource("core/" + text + ".json")).getAsJsonObject();
        List<String> texts = new ArrayList<>();
        if (json.has("samplers")) {
            for (JsonElement jsonElement : json.getAsJsonArray("samplers")) {
                texts.add(jsonElement.getAsJsonObject().get("name").getAsString());
            }
        }

        MineeShader shader = create(
            text,
            stripNamespace(json.get("vertex").getAsString()),
            stripNamespace(json.get("fragment").getAsString()),
            vertexFormat,
            drawMode,
            texts.toArray(String[]::new)
        );
        if (json.has("uniforms")) {
            for (JsonElement uniform : json.getAsJsonArray("uniforms")) {
                JsonObject json2 = uniform.getAsJsonObject();
                JsonArray jsonArray = json2.getAsJsonArray("values");
                float[] floats = new float[jsonArray.size()];

                for (int i = 0; i < floats.length; i++) {
                    floats[i] = jsonArray.get(i).getAsFloat();
                }

                shader.safeGetUniform(json2.get("name").getAsString()).setter(floats);
            }
        }

        return shader;
    }

    private static String stripNamespace(String text) {
        int i = text.indexOf(58);
        return i < 0 ? text : text.substring(i + 1);
    }

    private static Identifier id(String path) {
        return Identifier.of("zelesta", path);
    }

    private static String readSource(String text) {
        try (InputStream resourceAsStream = MineeShader.class.getResourceAsStream("/assets/zelesta/shaders/" + text)) {
            return resourceAsStream == null ? "" : new String(resourceAsStream.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException exception) {
            Minee.LOGGER.error("[zelesta] cannot read shader {}", text, exception);
            return "";
        }
    }

    public String name() {
        return this.name;
    }

    public VertexFormat vertexFormat() {
        return this.vertexFormat;
    }

    public DrawMode mode() {
        return this.mode;
    }

    public boolean screenSpace() {
        return this.screenSpace;
    }

    public List<String> getSamplers() {
        return this.samplers;
    }

    public boolean ready(BlendMode blendMode) {
        return this.ready(blendMode, State.NONE);
    }

    public boolean ready(BlendMode blendMode, State state) {
        return RenderSystem.getDevice().precompilePipeline(this.pipeline(blendMode, state)).isValid();
    }

    public RenderPipeline pipeline(BlendMode blendMode) {
        return this.pipeline(blendMode, State.NONE);
    }

    public RenderPipeline pipeline(BlendMode blendMode, State state) {
        int i = blendMode.ordinal() * State.values().length + state.ordinal();
        RenderPipeline renderPipeline = this.pipelineCache[i];
        if (renderPipeline == null) {
            this.pipelineCache[i] = renderPipeline = this.buildPipeline(blendMode, state);
        }

        return renderPipeline;
    }

    private RenderPipeline buildPipeline(BlendMode blendMode, State state) {
        Builder builder = this.screenSpace
            ? RenderPipeline.builder()
            : RenderPipeline.builder(RenderPipelines.TRANSFORMS_AND_PROJECTION_SNIPPET);
        builder.withLocation(
                id(
                    "pipeline/"
                        + this.name
                        + "/"
                        + blendMode.name().toLowerCase(Locale.ROOT)
                        + (state == State.NONE ? "" : "_" + state.name().toLowerCase(Locale.ROOT))
                )
            )
            .withVertexShader(this.vertexShaderId)
            .withFragmentShader(this.fragmentShaderId)
            .withVertexFormat(this.vertexFormat, this.mode)
            .withDepthTestFunction(state == State.NONE ? DepthTestFunction.NO_DEPTH_TEST : DepthTestFunction.LEQUAL_DEPTH_TEST)
            .withDepthWrite(state == State.TEST_AND_WRITE)
            .withCull(false);
        if (this.uniformBlock.size() > 0) {
            builder.withUniform("MineeParams", UniformType.UNIFORM_BUFFER);
        }

        for (String sampler : this.samplers) {
            builder.withSampler(sampler);
        }

        if (blendMode.function() != null) {
            builder.withBlend(blendMode.function());
        } else {
            builder.withoutBlend();
        }

        return builder.build();
    }

    public Values safeGetUniform(String text) {
        Values helper = this.uniformsByName.get(text);
        if (helper == null) {
            UniformBlock.Entry field = this.uniformBlock.field(text);
            helper = field == null ? Values.SNOWMAN : new Values(this.uniformValues, field);
            this.uniformsByName.put(text, helper);
        }

        return helper;
    }

    public void setSampler(String text, GpuTextureView view, GpuSampler sampler) {
        TextureBinding currentTexture = this.currentTextures.get(text);
        if (currentTexture == null || currentTexture.view() != view || currentTexture.sampler() != sampler) {
            this.currentTextures.put(text, new TextureBinding(view, sampler));
            this.textureSnapshot = null;
        }
    }

    public void setSampler(String text, AbstractTexture abstractTexture) {
        GpuTextureView glTextureView = abstractTexture.getGlTextureView();
        if (glTextureView == null && abstractTexture instanceof NativeImageBackedTexture nativeImageBackedTexture && nativeImageBackedTexture.getImage() != null) {
            nativeImageBackedTexture.upload();
            glTextureView = abstractTexture.getGlTextureView();
        }

        this.setSampler(text, glTextureView, abstractTexture.getSampler());
    }

    public void clearSamplers() {
        this.currentTextures.clear();
        this.textureSnapshot = null;
    }

    public ByteBuffer snapshotValues() {
        ByteBuffer newValues = this.uniformBlock.newValues();
        newValues.put(0, this.uniformValues, 0, this.uniformValues.capacity());
        return newValues;
    }

    public Map<String, TextureBinding> snapshotTextures() {
        if (this.textureSnapshot == null) {
            this.textureSnapshot = Map.copyOf(this.currentTextures);
        }

        return this.textureSnapshot;
    }

    Map<String, TextureBinding> currentTextures() {
        return this.currentTextures;
    }

    public int blockSize() {
        return this.uniformBlock.size();
    }

    int storeValues(ByteBuffer byteBuffer, int i) {
        int i2 = this.uniformBlock.size();
        byteBuffer.put(i, this.uniformValues, 0, i2);
        return i2;
    }

    @Nullable
    GpuBufferSlice upload(ByteBuffer byteBuffer, int i) {
        return this.upload(byteBuffer.slice(i, this.uniformBlock.size()));
    }

    @Nullable
    GpuBufferSlice upload(ByteBuffer data) {
        if (this.uniformBlock.size() == 0) {
            return null;
        } else {
            if (this.dynamicUniformStorage == null) {
                this.dynamicUniformStorage = new DynamicUniformStorage<>("zelesta " + this.name, this.uniformBlock.size(), 32);
            }

            this.uniformsUploaded = true;
            return this.dynamicUniformStorage.write(new UniformData(data));
        }
    }

    public static void endFrame() {
        synchronized (INSTANCES) {
            for (MineeShader shader : INSTANCES) {
                if (shader.uniformsUploaded) {
                    shader.uniformsUploaded = false;
                    shader.dynamicUniformStorage.clear();
                }
            }
        }
    }

    @Environment(EnvType.CLIENT)
    record UniformData(ByteBuffer data) implements Uploadable {
        @Override
        public void write(ByteBuffer buffer) {
            ByteBuffer duplicate = this.data.duplicate();
            duplicate.position(0).limit(Math.min(duplicate.capacity(), buffer.remaining()));
            buffer.put(duplicate);
        }
    }

    @Environment(EnvType.CLIENT)
    public record TextureBinding(GpuTextureView view, GpuSampler sampler) {
    }

    @Environment(EnvType.CLIENT)
    public static class Values {
        static final Values SNOWMAN = new Values(null, null);
        @Nullable
        private final ByteBuffer uniformValues;
        @Nullable
        private final UniformBlock.Entry entry;

        Values(@Nullable ByteBuffer byteBuffer, @Nullable UniformBlock.Entry entry2) {
            this.uniformValues = byteBuffer;
            this.entry = entry2;
        }

        public void setter(float f) {
            if (this.entry != null) {
                UniformBlock.put(this.uniformValues, this.entry, 0, f);
            }
        }

        public void setter(float f, float f2) {
            if (this.entry != null) {
                this.put(f, f2);
            }
        }

        private void put(float f, float f2) {
            UniformBlock.put(this.uniformValues, this.entry, 0, f);
            UniformBlock.put(this.uniformValues, this.entry, 1, f2);
        }

        public void setter(float f, float f2, float f3) {
            if (this.entry != null) {
                this.put(f, f2);
                UniformBlock.put(this.uniformValues, this.entry, 2, f3);
            }
        }

        public void setter(float f, float f2, float f3, float f4) {
            if (this.entry != null) {
                this.put(f, f2);
                UniformBlock.put(this.uniformValues, this.entry, 2, f3);
                UniformBlock.put(this.uniformValues, this.entry, 3, f4);
            }
        }

        public void setter(float[] floats) {
            if (this.entry != null) {
                UniformBlock.write(this.uniformValues, this.entry, floats);
            }
        }

        public void setter(int i) {
            if (this.entry != null) {
                UniformBlock.put(this.uniformValues, this.entry, 0, i);
            }
        }

        public void setter(int i, int i2) {
            if (this.entry != null) {
                UniformBlock.put(this.uniformValues, this.entry, 0, i);
                UniformBlock.put(this.uniformValues, this.entry, 1, i2);
            }
        }

        public void setter(int i, int i2, int i3, int i4) {
            if (this.entry != null) {
                UniformBlock.put(this.uniformValues, this.entry, 0, i);
                UniformBlock.put(this.uniformValues, this.entry, 1, i2);
                UniformBlock.put(this.uniformValues, this.entry, 2, i3);
                UniformBlock.put(this.uniformValues, this.entry, 3, i4);
            }
        }

        public void setter(Matrix4fc matrix4fc) {
            if (this.entry != null) {
                UniformBlock.write(this.uniformValues, this.entry, matrix4fc);
            }
        }
    }

    @Environment(EnvType.CLIENT)
    public static enum State {
        NONE,
        TEST,
        TEST_AND_WRITE;
    }
}
