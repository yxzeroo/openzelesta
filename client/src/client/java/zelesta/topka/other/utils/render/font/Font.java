package zelesta.topka.other.utils.render.font;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.textures.GpuTextureView;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Map.Entry;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicBoolean;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.resource.Resource;
import net.minecraft.util.Identifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@Environment(EnvType.CLIENT)
public class Font {
    private static final Logger LOGGER = LoggerFactory.getLogger("client/Font");
    private final Identifier jsonId;
    private final Identifier textureId;
    private final Map<Integer, Glyph> glyphs;
    private float atlasWidth = 512.0F;
    private float atlasHeight = 512.0F;
    private float fontSize = 32.0F;
    private float lineHeight = 40.0F;
    private float distanceRange = 4.0F;
    private boolean yOriginBottom = false;
    private final AtomicBoolean loaded = new AtomicBoolean(false);
    private NativeImageBackedTexture textureObject;
    private GpuTextureView glTextureView;
    final Map<String, Float> widthCache = new LinkedHashMap<String, Float>(512, 0.75F, true) {
        @Override
        protected boolean removeEldestEntry(Entry<String, Float> entry) {
            return this.size() > 2048;
        }
    };

    public Font(Identifier jsonId, Identifier textureId) {
        this.jsonId = jsonId;
        this.textureId = textureId;
        this.glyphs = new HashMap<>();
    }

    public void forceLoad() {
        if (!this.loaded.get()) {
            synchronized (this) {
                if (!this.loaded.get()) {
                    this.load();
                }
            }
        }
    }

    public void ensureLoaded() {
        if (!this.loaded.get()) {
            synchronized (this) {
                if (!this.loaded.get()) {
                    this.load();
                }
            }
        }
    }

    private void load() {
        try {
            this.loadMetadata();
            this.loadTexture();
            this.loaded.set(true);
            LOGGER.info("Loaded font: {} with {} glyphs", this.jsonId, this.glyphs.size());
        } catch (Exception exception) {
            LOGGER.error("Failed to load font: {}", this.jsonId, exception);
            this.loaded.set(true);
        }
    }

    private void loadMetadata() throws Exception {
        InputStream inputStream = null;

        try {
            Optional<Resource> resource = MinecraftClient.getInstance().getResourceManager().getResource(this.jsonId);
            if (resource.isPresent()) {
                inputStream = resource.get().getInputStream();
            }
        } catch (Exception ignored) {
        }

        if (inputStream == null) {
            inputStream = Font.class.getResourceAsStream("/assets/" + this.jsonId.getNamespace() + "/" + this.jsonId.getPath());
        }

        if (inputStream == null) {
            LOGGER.warn("Font JSON not found: {}", this.jsonId);
        } else {
            try (
                InputStream inputStream2 = inputStream;
                InputStreamReader inputStreamReader = new InputStreamReader(inputStream2, StandardCharsets.UTF_8);
            ) {
                JsonObject json = JsonParser.parseReader(inputStreamReader).getAsJsonObject();
                this.parseMetadata(json);
            }
        }
    }

    private void loadTexture() {
        InputStream inputStream = null;

        try {
            Optional<Resource> resource = MinecraftClient.getInstance().getResourceManager().getResource(this.textureId);
            if (resource.isPresent()) {
                inputStream = resource.get().getInputStream();
            }
        } catch (Exception ignored) {
        }

        if (inputStream == null) {
            inputStream = Font.class.getResourceAsStream("/assets/" + this.textureId.getNamespace() + "/" + this.textureId.getPath());
        }

        if (inputStream == null) {
            LOGGER.warn("Font PNG not found: {}", this.textureId);
        } else {
            try (InputStream stream = inputStream) {
                NativeImage image = NativeImage.read(stream);
                if (this.textureObject != null) {
                    this.textureObject.close();
                }

                this.textureObject = new NativeImageBackedTexture(() -> "font " + this.textureId, image);
                this.textureObject.upload();
                MinecraftClient.getInstance().getTextureManager().registerTexture(this.textureId, this.textureObject);
                this.glTextureView = this.textureObject.getGlTextureView();
                LOGGER.info("Loaded font texture: {}", this.textureId);
            } catch (Exception exception) {
                LOGGER.error("Failed to load font texture: {}", this.textureId, exception);
            }
        }
    }

    private void parseMetadata(JsonObject json) {
        float f = 1.0F;
        if (json.has("atlas")) {
            JsonObject atlas = json.getAsJsonObject("atlas");
            this.atlasWidth = this.getFloat(atlas, "width", 512.0F);
            this.atlasHeight = this.getFloat(atlas, "height", 512.0F);
            this.fontSize = this.getFloat(atlas, "size", 32.0F);
            this.distanceRange = this.getFloat(atlas, "distanceRange", 4.0F);
            if (atlas.has("yOrigin")) {
                String yOrigin = atlas.get("yOrigin").getAsString();
                this.yOriginBottom = yOrigin.equalsIgnoreCase("bottom");
            }

            LOGGER.info(
                "Atlas: {}x{}, size={}, distanceRange={}, yOrigin={}",
                new Object[]{this.atlasWidth, this.atlasHeight, this.fontSize, this.distanceRange, this.yOriginBottom ? "bottom" : "top"}
            );
        }

        if (json.has("metrics")) {
            JsonObject metrics = json.getAsJsonObject("metrics");
            f = this.getFloat(metrics, "emSize", 1.0F);
            float f2 = this.getFloat(metrics, "lineHeight", 1.2F);
            this.lineHeight = f2 * this.fontSize;
        }

        if (json.has("glyphs")) {
            for (JsonElement jsonElement : json.getAsJsonArray("glyphs")) {
                JsonObject json4 = jsonElement.getAsJsonObject();
                this.parseGlyph(json4, f);
            }
        }
    }

    private void parseGlyph(JsonObject json, float f) {
        int unicode = -1;
        if (json.has("unicode")) {
            unicode = json.get("unicode").getAsInt();
        } else if (json.has("char")) {
            String text = json.get("char").getAsString();
            if (!text.isEmpty()) {
                unicode = text.codePointAt(0);
            }
        } else if (json.has("id")) {
            unicode = json.get("id").getAsInt();
        }

        if (unicode >= 0) {
            float xAdvance = this.getFloat(json, "advance", 0.0F) * this.fontSize;
            if (xAdvance == 0.0F) {
                xAdvance = this.getFloat(json, "xadvance", 0.0F);
            }

            float f3 = 0.0F;
            float f4 = 0.0F;
            float width = 0.0F;
            float height = 0.0F;
            float xOffset = 0.0F;
            float yOffset = 0.0F;
            if (json.has("atlasBounds")) {
                JsonObject atlasBounds = json.getAsJsonObject("atlasBounds");
                float f9 = this.getFloat(atlasBounds, "left", 0.0F);
                float f10 = this.getFloat(atlasBounds, "bottom", 0.0F);
                float f11 = this.getFloat(atlasBounds, "right", 0.0F);
                float f12 = this.getFloat(atlasBounds, "top", 0.0F);
                f3 = f9;
                width = f11 - f9;
                height = f12 - f10;
                if (this.yOriginBottom) {
                    f4 = this.atlasHeight - f12;
                } else {
                    f4 = f10;
                }
            } else if (json.has("x") && json.has("y") && json.has("width") && json.has("height")) {
                f3 = this.getFloat(json, "x", 0.0F);
                f4 = this.getFloat(json, "y", 0.0F);
                width = this.getFloat(json, "width", 0.0F);
                height = this.getFloat(json, "height", 0.0F);
            }

            if (json.has("planeBounds")) {
                JsonObject planeBounds = json.getAsJsonObject("planeBounds");
                float f13 = this.getFloat(planeBounds, "left", 0.0F);
                float f14 = this.getFloat(planeBounds, "bottom", 0.0F);
                float f15 = this.getFloat(planeBounds, "right", 0.0F);
                float f16 = this.getFloat(planeBounds, "top", 0.0F);
                xOffset = f13 * this.fontSize;
                float f17 = 0.95F;
                yOffset = (f17 - f16) * this.fontSize;
            } else if (json.has("xoffset") && json.has("yoffset")) {
                xOffset = this.getFloat(json, "xoffset", 0.0F);
                yOffset = this.getFloat(json, "yoffset", 0.0F);
            }

            this.glyphs.put(unicode, new Glyph(unicode, f3, f4, width, height, xOffset, yOffset, xAdvance, this.atlasWidth, this.atlasHeight));
        }
    }

    private float getFloat(JsonObject json, String text, float f) {
        return json.has(text) ? json.get(text).getAsFloat() : f;
    }

    public Glyph getGlyph(int i) {
        Glyph glyph = this.glyphs.get(i);
        if (glyph != null) {
            return glyph;
        } else {
            int fallbackCodePoint = getFallbackCodePoint(i);
            return fallbackCodePoint != i ? this.glyphs.get(fallbackCodePoint) : null;
        }
    }

    public boolean hasGlyph(int i) {
        return this.glyphs.containsKey(i) || getFallbackCodePoint(i) != i && this.glyphs.containsKey(getFallbackCodePoint(i));
    }

    public static int getFallbackCodePoint(int i) {
        return switch (i) {
            case 211 -> 79;
            case 243 -> 111;
            case 260 -> 65;
            case 261 -> 97;
            case 262 -> 67;
            case 263 -> 99;
            case 280 -> 69;
            case 281 -> 101;
            case 321 -> 76;
            case 322 -> 108;
            case 323 -> 78;
            case 324 -> 110;
            case 346 -> 83;
            case 347 -> 115;
            case 377, 379 -> 90;
            case 378, 380 -> 122;
            default -> i;
        };
    }

    public Identifier getTextureId() {
        return this.textureId;
    }

    public float getFontSize() {
        return this.fontSize;
    }

    public float getLineHeight() {
        return this.lineHeight;
    }

    public float getAtlasWidth() {
        return this.atlasWidth;
    }

    public float getAtlasHeight() {
        return this.atlasHeight;
    }

    public float getDistanceRange() {
        return this.distanceRange;
    }

    public boolean isLoaded() {
        return this.loaded.get();
    }

    public int getGlyphCount() {
        return this.glyphs.size();
    }

    public GpuTextureView getTextureView() {
        if (this.glTextureView == null || this.glTextureView.isClosed()) {
            this.ensureLoaded();
            if (this.textureObject != null && !this.textureObject.getGlTextureView().isClosed()) {
                this.glTextureView = this.textureObject.getGlTextureView();
            }
        }

        return this.glTextureView;
    }

    public NativeImageBackedTexture getTextureObject() {
        return this.textureObject;
    }

    public void close() {
        if (this.textureObject != null) {
            this.textureObject.close();
            this.textureObject = null;
        }

        this.glTextureView = null;
        this.glyphs.clear();
        this.widthCache.clear();
        this.loaded.set(false);
    }
}
