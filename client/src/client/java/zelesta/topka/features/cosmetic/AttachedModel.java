package zelesta.topka.features.cosmetic;

import java.util.function.BiConsumer;
import java.util.function.Supplier;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.util.Identifier;
import zelesta.topka.features.cosmetic.model.GeoAnimation;
import zelesta.topka.features.cosmetic.model.GeoModel;
import zelesta.topka.features.cosmetic.model.GeoParser;

@Environment(EnvType.CLIENT)
public final class AttachedModel {
    public final Identifier texture;
    public final AnimatedStrip strip;
    public final float scale;
    public final float offsetX;
    public final float offsetY;
    public final float offsetZ;
    public final float rotationY;
    private final String modelPath;
    private final Supplier<String> animationSource;
    private final BiConsumer<GeoModel, AbstractClientPlayerEntity> biConsumer;
    private GeoModel geoModel;
    private GeoAnimation geoAnimation;
    private boolean loadFailed;
    private long animationStartTime = -1L;

    public AttachedModel(
        String modelPath,
        Supplier<String> animationSource,
        BiConsumer<GeoModel, AbstractClientPlayerEntity> biConsumer,
        Identifier texture,
        AnimatedStrip animatedTexture,
        float scale,
        float offsetX,
        float offsetY,
        float offsetZ,
        float rotationY
    ) {
        this.modelPath = modelPath;
        this.animationSource = animationSource;
        this.biConsumer = biConsumer;
        this.texture = texture;
        this.strip = animatedTexture == null ? AnimatedStrip.STATIC : animatedTexture;
        this.scale = scale;
        this.offsetX = offsetX;
        this.offsetY = offsetY;
        this.offsetZ = offsetZ;
        this.rotationY = rotationY;
    }

    public GeoModel model() {
        if (this.geoModel == null && !this.loadFailed) {
            try {
                this.geoModel = GeoParser.parse(CosmeticResources.read(this.modelPath));
                this.geoAnimation = this.animationSource == null ? null : GeoAnimation.parse(this.animationSource.get());
            } catch (RuntimeException exception) {
                this.loadFailed = true;
                CosmeticResources.LOGGER.warn("Failed to load cosmetic model {}", this.modelPath, exception);
            }
        }

        return this.geoModel;
    }

    public GeoModel pose(AbstractClientPlayerEntity player) {
        GeoModel model = this.model();
        if (model == null) {
            return null;
        } else {
            if (this.biConsumer != null) {
                this.biConsumer.accept(model, player);
            } else if (this.geoAnimation != null) {
                if (this.animationStartTime < 0L) {
                    this.animationStartTime = System.currentTimeMillis();
                }

                this.geoAnimation.apply(model, (float)(System.currentTimeMillis() - this.animationStartTime) / 1000.0F);
            }

            return model;
        }
    }
}
