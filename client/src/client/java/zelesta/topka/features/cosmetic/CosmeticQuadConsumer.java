package zelesta.topka.features.cosmetic;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.util.DefaultSkinHelper;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.player.PlayerSkinType;
import net.minecraft.entity.player.SkinTextures;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.RotationAxis;
import org.joml.Matrix3f;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import zelesta.topka.features.cosmetic.backpack.BackpackCosmetic;
import zelesta.topka.features.cosmetic.cape.CapeCosmetic;
import zelesta.topka.features.cosmetic.hat.HatCosmetic;
import zelesta.topka.features.cosmetic.melee.MeleeModels;
import zelesta.topka.features.cosmetic.melee.MeleeSkin;
import zelesta.topka.features.cosmetic.model.GeoBone;
import zelesta.topka.features.cosmetic.model.GeoModel;
import zelesta.topka.features.cosmetic.model.GeoRenderer;
import zelesta.topka.features.cosmetic.preview.CapePreviewPipeline;
import zelesta.topka.features.cosmetic.skin.SkinAddon;
import zelesta.topka.features.cosmetic.skin.SkinAnimator;
import zelesta.topka.features.cosmetic.wings.Wing;

@Environment(EnvType.CLIENT)
public final class CosmeticQuadConsumer implements VertexConsumer {
    public static final CosmeticQuadConsumer INSTANCE = new CosmeticQuadConsumer();
    private static final int FLOATS_PER_QUAD = 20;
    private static final float MODEL_UNIT = 0.0625F;
    private static final float FLOAT_NEG_500_0 = -500.0F;
    private static final float SKIN_TEXTURE_SIZE = 64.0F;
    private static final float OVERLAY_INFLATE = 0.25F;
    private static final float FLOAT_0_5 = 0.5F;
    private static final float FILL_FRACTION = 0.9F;
    private static final float MIN_SHADE = 0.6F;
    private static final float FLOAT_5_0 = 5.0F;
    private static final float FLOAT_20_0 = 20.0F;
    private static final float FLOAT_2_4 = 2.4F;
    private static final float FLOAT_0_52 = 0.5F;
    private static final String THIRDPERSON_HAND = "thirdperson_hand";
    private static final List<String> HAND_MARKER_BONES = List.of("righthand_pos", "lefthand_pos");
    private static final int POWER_ITERATIONS = 24;
    private final GeoRenderer geoRenderer = new GeoRenderer();
    private final SkinAnimator skinAnimator = new SkinAnimator();
    private final MatrixStack matrixStack = new MatrixStack();
    private final List<DrawCall> drawCalls = new ArrayList<>();
    private final float[] quadVertices = new float[20];
    private float[] vertices = new float[10240];
    private int vertexCount;
    private RenderPipeline renderPipeline;
    private Identifier currentTexture;
    private static final Map<String, MeleeMesh> MELEE_CACHE = new ConcurrentHashMap<>();

    public static void clearCache() {
        MELEE_CACHE.clear();
    }

    private CosmeticQuadConsumer() {
    }

    public boolean draw(Cosmetic cosmetic, float f, float f2, float f3, float f4, float f5, float f6) {
        if (cosmetic instanceof MeleeSkin meleeSkin && Math.abs(f5) < 0.001F) {
            String text = meleeSkin.geometryKey + ":" + meleeSkin.texture;
            MeleeMesh helper = MELEE_CACHE.get(text);
            if (helper != null) {
                this.drawMeleeMesh(helper, f, f2, f3, f4, f6);
                return true;
            } else {
                helper = this.buildCachedMelee(meleeSkin);
                if (helper != null) {
                    MELEE_CACHE.put(text, helper);
                    this.drawMeleeMesh(helper, f, f2, f3, f4, f6);
                    return true;
                } else {
                    return false;
                }
            }
        } else {
            this.drawCalls.clear();
            this.vertexCount = 0;
            switch (cosmetic) {
                case SkinAddon skinAddon:
                    this.emitSkinAddon(skinAddon);
                    break;
                case MeleeSkin meleeSkin2:
                    this.emitMelee(meleeSkin2);
                    break;
                default:
                    this.emitPlayerModel();
            }

            switch (cosmetic) {
                case CapeCosmetic capeCosmetic:
                    this.emitCape(capeCosmetic);
                    break;
                case Wing wingCosmetic:
                    this.emitAttached(wingCosmetic.model, -0.3F);
                    break;
                case BackpackCosmetic backpackCosmetic:
                    this.emitAttached(backpackCosmetic.model, -0.3F);
                    break;
                case HatCosmetic hatCosmetic:
                    this.emitAttached(hatCosmetic.model, 0.0F);
                    break;
                default:
            }

            if (this.drawCalls.isEmpty()) {
                return false;
            } else {
                this.project(f, f2, f3, f4, f5, f6);
                return true;
            }
        }
    }

    private void project(float f, float f2, float f3, float f4, float f5, float f6) {
        float maxValue = Float.MAX_VALUE;
        float f7 = -Float.MAX_VALUE;
        float f8 = 0.0F;

        for (DrawCall drawCall : this.drawCalls) {
            for (int i = 0; i < 4; i++) {
                int i2 = drawCall.offset() + i * 5;
                maxValue = Math.min(maxValue, this.vertices[i2 + 1]);
                f7 = Math.max(f7, this.vertices[i2 + 1]);
                f8 = Math.max(f8, (float)Math.hypot(this.vertices[i2], this.vertices[i2 + 2]));
            }
        }

        float f9 = Math.min(f4 * 0.9F / Math.max(f7 - maxValue, 0.0625F), f3 * 0.9F / Math.max(f8 * 2.0F, 0.0625F));
        float f10 = (maxValue + f7) * 0.5F;
        float f11 = (float)Math.sin(f5);
        float f12 = (float)Math.cos(f5);
        List<DrawCall> drawCalls = new ArrayList<>(this.drawCalls.size());

        for (DrawCall drawCall2 : this.drawCalls) {
            float depth = 0.0F;

            for (int j = 0; j < 4; j++) {
                int i3 = drawCall2.offset() + j * 5;
                depth += -this.vertices[i3] * f11 + this.vertices[i3 + 2] * f12;
            }

            drawCalls.add(
                new DrawCall(
                    drawCall2.offset(), drawCall2.pipeline(), drawCall2.texture(), depth, this.faceShade(drawCall2.offset(), f11, f12)
                )
            );
        }

        drawCalls.sort((drawCall3, drawCall4) -> Float.compare(drawCall4.depth(), drawCall3.depth()));
        int i4 = Math.round(Math.max(0.0F, Math.min(1.0F, f6)) * 255.0F);
        CapePreviewPipeline capePreviewPipeline = CapePreviewPipeline.INSTANCE;

        for (DrawCall drawCall5 : drawCalls) {
            int i5 = Math.round(drawCall5.shade() * 255.0F);
            int i6 = i4 << 24 | i5 << 16 | i5 << 8 | i5;

            for (int k = 0; k < 4; k++) {
                int i7 = drawCall5.offset() + k * 5;
                float f13 = this.vertices[i7] * f12 + this.vertices[i7 + 2] * f11;
                this.quadVertices[k * 5] = f + f13 * f9;
                this.quadVertices[k * 5 + 1] = f2 + (this.vertices[i7 + 1] - f10) * f9;
                this.quadVertices[k * 5 + 2] = -500.0F
                    - (-this.vertices[i7] * f11 + this.vertices[i7 + 2] * f12) * f9;
                this.quadVertices[k * 5 + 3] = this.vertices[i7 + 3];
                this.quadVertices[k * 5 + 4] = this.vertices[i7 + 4];
            }

            capePreviewPipeline.quad(drawCall5.pipeline(), drawCall5.texture(), this.quadVertices, i6);
        }

        capePreviewPipeline.submit();
    }

    private MeleeMesh buildCachedMelee(MeleeSkin meleeSkin) {
        this.drawCalls.clear();
        this.vertexCount = 0;
        this.emitMelee(meleeSkin);
        if (this.drawCalls.isEmpty()) {
            return null;
        } else {
            float f = 0.0F;
            float f2 = 0.0F;

            for (DrawCall drawCall : this.drawCalls) {
                for (int i = 0; i < 4; i++) {
                    int i2 = drawCall.offset() + i * 5;
                    f += this.vertices[i2] * this.vertices[i2];
                    f2 += this.vertices[i2 + 2] * this.vertices[i2 + 2];
                }
            }

            if (f2 > f) {
                for (DrawCall drawCall2 : this.drawCalls) {
                    for (int j = 0; j < 4; j++) {
                        int i3 = drawCall2.offset() + j * 5;
                        float f3 = this.vertices[i3];
                        float f4 = this.vertices[i3 + 2];
                        this.vertices[i3] = -f4;
                        this.vertices[i3 + 2] = f3;
                    }
                }
            }

            float maxValue = Float.MAX_VALUE;
            float maxY = -Float.MAX_VALUE;
            float radius = 0.0F;

            for (DrawCall drawCall3 : this.drawCalls) {
                for (int k = 0; k < 4; k++) {
                    int i4 = drawCall3.offset() + k * 5;
                    maxValue = Math.min(maxValue, this.vertices[i4 + 1]);
                    maxY = Math.max(maxY, this.vertices[i4 + 1]);
                    radius = Math.max(radius, (float)Math.hypot(this.vertices[i4], this.vertices[i4 + 2]));
                }
            }

            float midY = (maxValue + maxY) * 0.5F;
            List<DrawCall> drawCalls = new ArrayList<>(this.drawCalls.size());

            for (DrawCall drawCall4 : this.drawCalls) {
                float depth = 0.0F;

                for (int l = 0; l < 4; l++) {
                    int i5 = drawCall4.offset() + l * 5;
                    depth += this.vertices[i5 + 2];
                }

                drawCalls.add(
                    new DrawCall(
                        drawCall4.offset(), drawCall4.pipeline(), drawCall4.texture(), depth, this.faceShade(drawCall4.offset(), 0.0F, 1.0F)
                    )
                );
            }

            drawCalls.sort((drawCall5, drawCall6) -> Float.compare(drawCall6.depth(), drawCall5.depth()));
            float[] data = Arrays.copyOf(this.vertices, this.vertexCount * 5);
            return new MeleeMesh(data, drawCalls, maxValue, maxY, midY, radius);
        }
    }

    private void drawMeleeMesh(MeleeMesh helper, float f, float f2, float f3, float f4, float f5) {
        float f6 = Math.min(f4 * 0.9F / Math.max(helper.maxY - helper.minY, 0.0625F), f3 * 0.9F / Math.max(helper.radius * 2.0F, 0.0625F));
        int i = Math.round(Math.max(0.0F, Math.min(1.0F, f5)) * 255.0F);
        CapePreviewPipeline capePreviewPipeline = CapePreviewPipeline.INSTANCE;

        for (DrawCall sortedFace : helper.sortedFaces) {
            int i2 = Math.round(sortedFace.shade() * 255.0F);
            int i3 = i << 24 | i2 << 16 | i2 << 8 | i2;

            for (int j = 0; j < 4; j++) {
                int i4 = sortedFace.offset() + j * 5;
                this.quadVertices[j * 5] = f + helper.data[i4] * f6;
                this.quadVertices[j * 5 + 1] = f2 + (helper.data[i4 + 1] - helper.midY) * f6;
                this.quadVertices[j * 5 + 2] = -500.0F - helper.data[i4 + 2] * f6;
                this.quadVertices[j * 5 + 3] = helper.data[i4 + 3];
                this.quadVertices[j * 5 + 4] = helper.data[i4 + 4];
            }

            capePreviewPipeline.quad(sortedFace.pipeline(), sortedFace.texture(), this.quadVertices, i3);
        }

        capePreviewPipeline.submit();
    }

    private float faceShade(int i, float f, float f2) {
        float f3 = this.vertices[i + 5] - this.vertices[i];
        float f4 = this.vertices[i + 6] - this.vertices[i + 1];
        float f5 = this.vertices[i + 7] - this.vertices[i + 2];
        float f6 = this.vertices[i + 15] - this.vertices[i];
        float f7 = this.vertices[i + 16] - this.vertices[i + 1];
        float f8 = this.vertices[i + 17] - this.vertices[i + 2];
        float f9 = f4 * f8 - f5 * f7;
        float f10 = f5 * f6 - f3 * f8;
        float f11 = f3 * f7 - f4 * f6;
        float f12 = (float)Math.sqrt(f9 * f9 + f10 * f10 + f11 * f11);
        if (f12 == 0.0F) {
            return 1.0F;
        } else {
            float f13 = Math.abs(-f9 * f + f11 * f2) / f12;
            return MIN_SHADE + 0.39999998F * f13;
        }
    }

    private void emitPlayerModel() {
        MinecraftClient client = MinecraftClient.getInstance();
        SkinTextures skinTextures = client.player != null ? client.player.getSkin() : DefaultSkinHelper.getSteve();
        Identifier texturePath = skinTextures.body().texturePath();
        boolean flag = skinTextures.model() == PlayerSkinType.SLIM;
        float f = flag ? 3.0F : 4.0F;
        float f2 = -4.0F - f;
        this.emitSkinBox(texturePath, -4.0F, -8.0F, -4.0F, 8.0F, 8.0F, 8.0F, 0.0F, 0.0F, 0.0F);
        this.emitSkinBox(texturePath, -4.0F, 0.0F, -2.0F, 8.0F, 12.0F, 4.0F, 16.0F, 16.0F, 0.0F);
        this.emitSkinBox(texturePath, f2, 0.0F, -2.0F, f, 12.0F, 4.0F, 40.0F, 16.0F, 0.0F);
        this.emitSkinBox(texturePath, 4.0F, 0.0F, -2.0F, f, 12.0F, 4.0F, 32.0F, 48.0F, 0.0F);
        this.emitSkinBox(texturePath, -3.9F, 12.0F, -2.0F, 4.0F, 12.0F, 4.0F, 0.0F, 16.0F, 0.0F);
        this.emitSkinBox(texturePath, -0.1F, 12.0F, -2.0F, 4.0F, 12.0F, 4.0F, 16.0F, 48.0F, 0.0F);
        this.emitSkinBox(texturePath, -4.0F, -8.0F, -4.0F, 8.0F, 8.0F, 8.0F, 32.0F, 0.0F, 0.5F);
        this.emitSkinBox(texturePath, -4.0F, 0.0F, -2.0F, 8.0F, 12.0F, 4.0F, 16.0F, 32.0F, 0.25F);
        this.emitSkinBox(texturePath, f2, 0.0F, -2.0F, f, 12.0F, 4.0F, 40.0F, 32.0F, 0.25F);
        this.emitSkinBox(texturePath, 4.0F, 0.0F, -2.0F, f, 12.0F, 4.0F, 48.0F, 48.0F, 0.25F);
        this.emitSkinBox(texturePath, -3.9F, 12.0F, -2.0F, 4.0F, 12.0F, 4.0F, 0.0F, 32.0F, 0.25F);
        this.emitSkinBox(texturePath, -0.1F, 12.0F, -2.0F, 4.0F, 12.0F, 4.0F, 0.0F, 48.0F, 0.25F);
    }

    private void emitSkinBox(
        Identifier identifier, float f, float f2, float f3, float f4, float f5, float f6, float f7, float f8, float f9
    ) {
        float f10 = (f - f9) * 0.0625F;
        float f11 = (f2 - f9) * 0.0625F;
        float f12 = (f3 - f9) * 0.0625F;
        float f13 = (f + f4 + f9) * 0.0625F;
        float f14 = (f2 + f5 + f9) * 0.0625F;
        float f15 = (f3 + f6 + f9) * 0.0625F;
        float f16 = f7 / 64.0F;
        float f17 = (f7 + f6) / 64.0F;
        float f18 = (f7 + f6 + f4) / 64.0F;
        float f19 = (f7 + f6 + f4 + f4) / 64.0F;
        float f20 = (f7 + f6 + f4 + f6) / 64.0F;
        float f21 = (f7 + f6 + f4 + f6 + f4) / 64.0F;
        float f22 = f8 / 64.0F;
        float f23 = (f8 + f6) / 64.0F;
        float f24 = (f8 + f6 + f5) / 64.0F;
        this.emitSkinQuad(identifier, f13, f11, f15, f10, f11, f15, f10, f11, f12, f13, f11, f12, f17, f22, f18, f23);
        this.emitSkinQuad(identifier, f13, f14, f12, f10, f14, f12, f10, f14, f15, f13, f14, f15, f18, f23, f19, f22);
        this.emitSkinQuad(identifier, f10, f11, f12, f10, f11, f15, f10, f14, f15, f10, f14, f12, f16, f23, f17, f24);
        this.emitSkinQuad(identifier, f13, f11, f12, f10, f11, f12, f10, f14, f12, f13, f14, f12, f17, f23, f18, f24);
        this.emitSkinQuad(identifier, f13, f11, f15, f13, f11, f12, f13, f14, f12, f13, f14, f15, f18, f23, f20, f24);
        this.emitSkinQuad(identifier, f10, f11, f15, f13, f11, f15, f13, f14, f15, f10, f14, f15, f20, f23, f21, f24);
    }

    private void emitSkinQuad(
        Identifier currentTexture,
        float f,
        float f2,
        float f3,
        float f4,
        float f5,
        float f6,
        float f7,
        float f8,
        float f9,
        float f10,
        float f11,
        float f12,
        float u,
        float v,
        float u2,
        float v2
    ) {
        this.renderPipeline = CapePreviewPipeline.TEXTURED;
        this.currentTexture = currentTexture;
        this.vertex(f, f2, f3).texture(u2, v);
        this.vertex(f4, f5, f6).texture(u, v);
        this.vertex(f7, f8, f9).texture(u, v2);
        this.vertex(f10, f11, f12).texture(u2, v2);
    }

    private void emitCape(CapeCosmetic capeCosmetic) {
        this.renderPipeline = capeCosmetic.shader == null
            ? CapePreviewPipeline.TEXTURED
            : ("cape_holy".equals(capeCosmetic.shader) ? CapePreviewPipeline.HOLY : CapePreviewPipeline.STARFIELD);
        this.currentTexture = capeCosmetic.shader == null ? capeCosmetic.texture : null;
        float vScale = capeCosmetic.strip.vScale();
        float vOffset = capeCosmetic.strip.vOffset();
        float f = -0.3125F;
        float f2 = 0.3125F;
        float f3 = 1.25F;
        float f4 = 0.15F;
        float f5 = 0.18125F;
        float f6 = 0.03125F * vScale + vOffset;
        float f7 = 0.53125F * vScale + vOffset;
        this.emitCapeQuad(f2, f5, f, f5, f3, 0.015625F, 0.171875F, f6, f7);
        this.emitCapeQuad(f, f4, f2, f4, f3, 0.1875F, 0.34375F, f6, f7);
        this.emitCapeQuad(f2, f4, f2, f5, f3, 0.171875F, 0.1875F, f6, f7);
        this.emitCapeQuad(f, f5, f, f4, f3, 0.0F, 0.015625F, f6, f7);
    }

    private void emitCapeQuad(float f, float f2, float f3, float f4, float f5, float u, float u2, float v, float v2) {
        this.vertex(f, 0.0F, f2).texture(u, v);
        this.vertex(f, f5, f2).texture(u, v2);
        this.vertex(f3, f5, f4).texture(u2, v2);
        this.vertex(f3, 0.0F, f4).texture(u2, v);
    }

    private void emitAttached(AttachedModel attachedModel, float f) {
        GeoModel geoModel = attachedModel.pose(null);
        if (geoModel != null) {
            this.matrixStack.loadIdentity();
            this.matrixStack.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(180.0F));
            this.matrixStack.translate(attachedModel.offsetX, attachedModel.offsetY + f, attachedModel.offsetZ);
            this.matrixStack.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(attachedModel.rotationY));
            this.matrixStack.scale(attachedModel.scale, attachedModel.scale, attachedModel.scale);
            this.renderPipeline = CapePreviewPipeline.TEXTURED;
            this.currentTexture = attachedModel.texture;
            this.geoRenderer
                .render(geoModel, this.matrixStack.peek(), this, 0, 1.0F, 1.0F, 1.0F, 1.0F, attachedModel.strip.vScale(), attachedModel.strip.vOffset());
        }
    }

    private void emitMelee(MeleeSkin meleeSkin) {
        GeoModel geoModel = MeleeModels.preview(meleeSkin);
        if (geoModel != null) {
            for (GeoBone bone : geoModel.bones()) {
                bone.hidden = false;
            }

            hideBones(geoModel, HAND_MARKER_BONES);
            hideBones(geoModel, meleeSkin.variants.getFirst().hiddenBones());
            this.matrixStack.loadIdentity();
            this.matrixStack.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(180.0F));
            this.renderPipeline = CapePreviewPipeline.TEXTURED;
            this.currentTexture = meleeSkin.texture;
            this.geoRenderer.render(geoModel, this.matrixStack.peek(), this, 0, 1.0F, 1.0F, 1.0F, 1.0F);
            this.orientUpright(this.handPosition(geoModel));
        }
    }

    private static void hideBones(GeoModel geoModel, List<String> texts) {
        for (String text : texts) {
            GeoBone geoBone = geoModel.bone(text);
            if (geoBone != null) {
                geoBone.hidden = true;
            }
        }
    }

    private Vector3f handPosition(GeoModel geoModel) {
        GeoBone geoBone = geoModel.bone(THIRDPERSON_HAND);
        if (geoBone == null) {
            return null;
        } else {
            this.matrixStack.loadIdentity();
            this.matrixStack.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(180.0F));
            this.geoRenderer.applyBoneChain(this.matrixStack, geoBone);
            return this.matrixStack
                .peek()
                .getPositionMatrix()
                .transformPosition(new Vector3f(geoBone.pivotX / 16.0F, geoBone.pivotY / 16.0F, geoBone.pivotZ / 16.0F));
        }
    }

    private void orientUpright(Vector3f vector3f) {
        Vector3f vector3f2 = new Vector3f();
        Vector3f vector3f3 = new Vector3f();

        for (DrawCall drawCall : this.drawCalls) {
            for (int i = 0; i < 4; i++) {
                vector3f2.add(
                    this.vertices[drawCall.offset() + i * 5],
                    this.vertices[drawCall.offset() + i * 5 + 1],
                    this.vertices[drawCall.offset() + i * 5 + 2]
                );
            }
        }

        vector3f2.div(this.drawCalls.size() * 4.0F);
        float f = 0.0F;
        float f2 = 0.0F;
        float f3 = 0.0F;
        float f4 = 0.0F;
        float f5 = 0.0F;
        float f6 = 0.0F;

        for (DrawCall drawCall2 : this.drawCalls) {
            for (int j = 0; j < 4; j++) {
                int i2 = drawCall2.offset() + j * 5;
                vector3f3.set(this.vertices[i2], this.vertices[i2 + 1], this.vertices[i2 + 2]).sub(vector3f2);
                f += vector3f3.x * vector3f3.x;
                f2 += vector3f3.x * vector3f3.y;
                f3 += vector3f3.x * vector3f3.z;
                f4 += vector3f3.y * vector3f3.y;
                f5 += vector3f3.y * vector3f3.z;
                f6 += vector3f3.z * vector3f3.z;
            }
        }

        Matrix3f matrix3f = new Matrix3f(f, f2, f3, f2, f4, f5, f3, f5, f6);
        Vector3f vector3f4 = new Vector3f(0.3F, 1.0F, 0.2F);

        for (int k = 0; k < 24; k++) {
            vector3f4.mul(matrix3f).normalize();
        }

        Vector3f vector3f5 = new Vector3f(vector3f2);
        if (vector3f != null) {
            vector3f5.sub(vector3f);
        }

        if (vector3f4.dot(vector3f5) < 0.0F) {
            vector3f4.negate();
        }

        Quaternionf quaternionf = new Quaternionf().rotationTo(vector3f4, new Vector3f(0.0F, -1.0F, 0.0F));

        for (DrawCall drawCall3 : this.drawCalls) {
            for (int l = 0; l < 4; l++) {
                int i3 = drawCall3.offset() + l * 5;
                quaternionf.transform(vector3f3.set(this.vertices[i3], this.vertices[i3 + 1], this.vertices[i3 + 2]).sub(vector3f2));
                this.vertices[i3] = vector3f3.x;
                this.vertices[i3 + 1] = vector3f3.y;
                this.vertices[i3 + 2] = vector3f3.z;
            }
        }
    }

    private void emitSkinAddon(SkinAddon skinAddon) {
        GeoModel model = skinAddon.model();
        if (model != null) {
            skinAddon.pose(model, null, this.skinAnimator, null);
            this.matrixStack.loadIdentity();
            this.matrixStack.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(180.0F));
            this.matrixStack.translate(0.0F, -1.375F, 0.0F);
            this.renderPipeline = CapePreviewPipeline.TEXTURED;
            this.currentTexture = skinAddon.texture;
            this.geoRenderer.render(model, this.matrixStack.peek(), this, 0, 1.0F, 1.0F, 1.0F, 1.0F);
        }
    }

    @Override
    public VertexConsumer vertex(float x, float y, float z) {
        int i = this.vertexCount & 3;
        if (i == 0) {
            int offset = this.drawCalls.size() * 20;
            if (offset + 20 > this.vertices.length) {
                this.vertices = Arrays.copyOf(this.vertices, this.vertices.length * 2);
            }

            this.drawCalls.add(new DrawCall(offset, this.renderPipeline, this.currentTexture, 0.0F, 1.0F));
        }

        int i2 = this.drawCalls.getLast().offset() + i * 5;
        this.vertices[i2] = x;
        this.vertices[i2 + 1] = y;
        this.vertices[i2 + 2] = z;
        this.vertexCount++;
        return this;
    }

    @Override
    public VertexConsumer texture(float u, float v) {
        int i = this.drawCalls.getLast().offset() + (this.vertexCount - 1 & 3) * 5;
        this.vertices[i + 3] = u;
        this.vertices[i + 4] = v;
        return this;
    }

    @Override
    public VertexConsumer color(int red, int green, int blue, int alpha) {
        return this;
    }

    @Override
    public VertexConsumer color(int argb) {
        return this;
    }

    @Override
    public VertexConsumer overlay(int u, int v) {
        return this;
    }

    @Override
    public VertexConsumer light(int u, int v) {
        return this;
    }

    @Override
    public VertexConsumer normal(float x, float y, float z) {
        return this;
    }

    @Override
    public VertexConsumer lineWidth(float width) {
        return this;
    }

    @Environment(EnvType.CLIENT)
    private record DrawCall(int offset, RenderPipeline pipeline, Identifier texture, float depth, float shade) {
    }

    @Environment(EnvType.CLIENT)
    private static final class MeleeMesh {
        final float[] data;
        final List<DrawCall> sortedFaces;
        final float minY;
        final float maxY;
        final float midY;
        final float radius;

        MeleeMesh(float[] data, List<DrawCall> sortedFaces, float minY, float maxY, float midY, float radius) {
            this.data = data;
            this.sortedFaces = sortedFaces;
            this.minY = minY;
            this.maxY = maxY;
            this.midY = midY;
            this.radius = radius;
        }
    }
}
