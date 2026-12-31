package zelesta.topka.features.module.impl.render;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.RenderLayers;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider.Immediate;
import net.minecraft.client.texture.Sprite;
import net.minecraft.client.util.DefaultSkinHelper;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.client.util.math.MatrixStack.Entry;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.DyedColorComponent;
import net.minecraft.component.type.EquippableComponent;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerSkinType;
import net.minecraft.entity.player.SkinTextures;
import net.minecraft.item.ItemStack;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.RotationAxis;
import org.joml.Matrix4f;
import zelesta.topka.other.utils.annotation.IMinecraft;
import zelesta.topka.other.utils.render.ItemRender;

@Environment(EnvType.CLIENT)
final class SkinnedFigure implements IMinecraft {
    static final float PX = 0.0625F;
    static final int RIGHT_ARM = 0;
    static final int LEFT_ARM = 1;
    static final int RIGHT_LEG = 2;
    static final int LEFT_LEG = 3;
    static final int LIFT = 0;
    static final int LEAN = 1;
    static final int TWIST = 2;
    static final int HEAD_PITCH = 3;
    static final int HEAD_YAW = 4;
    static final int POSE_SIZE = 17;
    private static final float SKIN_TEXTURE_SIZE = 64.0F;
    private static final float ARMOR_TEXTURE_HEIGHT = 32.0F;
    private static final int INT_NEG_7465964 = -7465964;
    private static final int INT_NEG_10876406 = -10876406;
    private static final int INT_NEG_1450037 = -1450037;

    private SkinnedFigure() {
    }

    static float[] lerpPose(float[] floats, float[] floats2, float f) {
        float[] floats3 = new float[17];

        for (int i = 0; i < 17; i++) {
            floats3[i] = floats[i] + (floats2[i] - floats[i]) * f;
        }

        return floats3;
    }

    static void applyLimbTransform(MatrixStack matrices, float[] floats, Limb limb, boolean flag) {
        matrices.translate(0.0F, 12.0F + floats[0], 0.0F);
        if (limb.isLeg()) {
            matrices.translate(limb.isLeft() ? 2.0F : -2.0F, 0.0F, 0.0F);
            applyLimbRotation(matrices, floats, limb.limbIndex());
            matrices.translate(0.0F, -6.0F, 0.0F);
        } else {
            matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(floats[2]));
            matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(floats[1]));
            switch (limb) {
                case HEAD:
                    matrices.translate(0.0F, 12.0F, 0.0F);
                    matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(floats[4]));
                    matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(floats[3]));
                    matrices.translate(0.0F, 4.0F, 0.0F);
                    break;
                case BODY:
                    matrices.translate(0.0F, 6.0F, 0.0F);
                    break;
                default:
                    float f = limb.isLeft() ? 1.0F : -1.0F;
                    matrices.translate(f * 5.0F, 10.0F, 0.0F);
                    applyLimbRotation(matrices, floats, limb.limbIndex());
                    matrices.translate(f * (flag ? 0.5F : 1.0F), -4.0F, 0.0F);
            }
        }
    }

    private static void applyLimbRotation(MatrixStack matrices, float[] floats, int i) {
        int i2 = 5 + i * 3;
        matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(floats[i2 + 2]));
        matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(floats[i2 + 1]));
        matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(floats[i2]));
    }

    static void drawFragment(
        MatrixStack matrices, Immediate immediate, Appearance data, Limb limb, float f, float f2, int i, int i2
    ) {
        Entry entry = matrices.peek();
        int width = limb.width(data.slim());
        VertexConsumer buffer = immediate.getBuffer(translucentLayer(data.skin()));
        drawCuboid(buffer, entry, width, limb.height, limb.depth, 0.0F, limb.skinU, limb.skinV, 64.0F, 64.0F, f, f2, i2, i);
        drawCuboid(
            buffer,
            entry,
            width,
            limb.height,
            limb.depth,
            limb.overlayInflate,
            limb.overlayU,
            limb.overlayV,
            64.0F,
            64.0F,
            f,
            f2,
            i2,
            i
        );

        for (ArmorLayer data2 : data.armor().getOrDefault(limb, List.of())) {
            VertexConsumer vertexConsumer = immediate.getBuffer(translucentLayer(data2.texture()));
            int i4 = multiply(data2.color(), i2);
            if (limb.isLeft()) {
                matrices.push();
                matrices.scale(-1.0F, 1.0F, 1.0F);
                drawCuboid(
                    vertexConsumer,
                    matrices.peek(),
                    limb.width,
                    limb.height,
                    limb.depth,
                    data2.inflate(),
                    limb.armorU,
                    limb.armorV,
                    64.0F,
                    32.0F,
                    f,
                    f2,
                    i4,
                    i
                );
                matrices.pop();
            } else {
                drawCuboid(
                    vertexConsumer,
                    entry,
                    limb.width,
                    limb.height,
                    limb.depth,
                    data2.inflate(),
                    limb.armorU,
                    limb.armorV,
                    64.0F,
                    32.0F,
                    f,
                    f2,
                    i4,
                    i
                );
            }
        }
    }

    static void drawHeldItem(MatrixStack matrices, Immediate immediate, ItemStack stack, float f, int i, int argb) {
        if (!stack.isEmpty()) {
            Sprite spriteForStack = ItemRender.getSpriteForStack(stack);
            if (spriteForStack != null) {
                matrices.push();
                matrices.translate(0.0F, f - 1.0F, 1.0F);
                matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(45.0F));
                Entry matrix = matrices.peek();
                VertexConsumer buffer = immediate.getBuffer(RenderLayers.entityTranslucent(spriteForStack.getAtlasId()));
                float f2 = -3.0F;
                float f3 = 11.0F;
                addVertex(buffer, matrix, 0.0F, f2, f2, spriteForStack.getMinU(), spriteForStack.getMaxV(), argb, i, 1.0F, 0.0F, 0.0F);
                addVertex(buffer, matrix, 0.0F, f2, f3, spriteForStack.getMaxU(), spriteForStack.getMaxV(), argb, i, 1.0F, 0.0F, 0.0F);
                addVertex(buffer, matrix, 0.0F, f3, f3, spriteForStack.getMaxU(), spriteForStack.getMinV(), argb, i, 1.0F, 0.0F, 0.0F);
                addVertex(buffer, matrix, 0.0F, f3, f2, spriteForStack.getMinU(), spriteForStack.getMinV(), argb, i, 1.0F, 0.0F, 0.0F);
                matrices.pop();
            }
        }
    }

    static void drawCutCaps(VertexConsumer vertexConsumer, Matrix4f matrix4f, Limb limb, boolean flag, float f, float f2, int i) {
        float f3 = (f2 - f) * limb.height * 0.5F;
        if (f > 0.0F) {
            drawStump(vertexConsumer, matrix4f, limb, flag, -f3 - 0.01F, i);
        }

        if (f2 < 1.0F) {
            drawStump(vertexConsumer, matrix4f, limb, flag, f3 + 0.01F, i);
        }
    }

    private static void drawStump(VertexConsumer vertexConsumer, Matrix4f matrix4f, Limb limb, boolean flag, float f, int i) {
        float f2 = limb.width(flag) * 0.5F;
        float f3 = limb.depth * 0.5F;
        drawFlatQuad(vertexConsumer, matrix4f, -f2, f, -f3, f2, f3, withAlpha(-10876406, i));
        drawFlatQuad(
            vertexConsumer, matrix4f, -f2 * 0.8F, f + Math.signum(f) * 0.02F, -f3 * 0.8F, f2 * 0.8F, f3 * 0.8F, withAlpha(-7465964, i)
        );
        float f4 = limb == Limb.BODY ? 0.9F : 0.75F;
        float f5 = limb == Limb.BODY ? -f3 * 0.55F : 0.0F;
        drawFlatQuad(vertexConsumer, matrix4f, -f4, f + Math.signum(f) * 0.04F, f5 - f4, f4, f5 + f4, withAlpha(-1450037, i));
    }

    private static void drawFlatQuad(VertexConsumer vertexConsumer, Matrix4f matrix, float x, float y, float z, float x2, float z2, int argb) {
        vertexConsumer.vertex(matrix, x, y, z).color(argb);
        vertexConsumer.vertex(matrix, x2, y, z).color(argb);
        vertexConsumer.vertex(matrix, x2, y, z2).color(argb);
        vertexConsumer.vertex(matrix, x, y, z2).color(argb);
    }

    static float verticalHalfExtent(Limb limb, boolean flag, float f, float f2, Matrix4f matrix4f) {
        float f3 = (limb.width(flag) * 0.5F + 1.0F) * PX;
        float f4 = (f2 - f) * limb.height * 0.5F * PX;
        float f5 = (limb.depth * 0.5F + 1.0F) * PX;
        return f3 * Math.abs(matrix4f.m01()) + f4 * Math.abs(matrix4f.m11()) + f5 * Math.abs(matrix4f.m21());
    }

    private static RenderLayer translucentLayer(Identifier texture) {
        return RenderLayers.entityTranslucent(texture);
    }

    private static void drawCuboid(
        VertexConsumer vertexConsumer,
        Entry matrix,
        int i,
        int i2,
        int i3,
        float f,
        int i4,
        int i5,
        float f2,
        float f3,
        float f4,
        float f5,
        int argb,
        int i7
    ) {
        float f6 = i * 0.5F + f;
        float f7 = i3 * 0.5F + f;
        float f8 = (f5 - f4) * i2 * 0.5F;
        float f9 = f8 + (f5 >= 1.0F ? f : 0.0F);
        float f10 = -f8 - (f4 <= 0.0F ? f : 0.0F);
        float f11 = 1.0F / f2;
        float f12 = 1.0F / f3;
        float f13 = (i5 + i3 + (1.0F - f5) * i2) * f12;
        float f14 = (i5 + i3 + (1.0F - f4) * i2) * f12;
        float f15 = i4 * f11;
        float f16 = (i4 + i3) * f11;
        float f17 = (i4 + i3 + i) * f11;
        float f18 = (i4 + i3 * 2 + i) * f11;
        float f19 = (i4 + i3 * 2 + i * 2) * f11;
        drawFace(
            vertexConsumer,
            matrix,
            -f6,
            f9,
            f7,
            f6,
            f9,
            f7,
            f6,
            f10,
            f7,
            -f6,
            f10,
            f7,
            f16,
            f13,
            f17,
            f14,
            argb,
            i7,
            0.0F,
            0.0F,
            1.0F
        );
        drawFace(
            vertexConsumer,
            matrix,
            -f6,
            f9,
            -f7,
            -f6,
            f9,
            f7,
            -f6,
            f10,
            f7,
            -f6,
            f10,
            -f7,
            f15,
            f13,
            f16,
            f14,
            argb,
            i7,
            -1.0F,
            0.0F,
            0.0F
        );
        drawFace(
            vertexConsumer,
            matrix,
            f6,
            f9,
            f7,
            f6,
            f9,
            -f7,
            f6,
            f10,
            -f7,
            f6,
            f10,
            f7,
            f17,
            f13,
            f18,
            f14,
            argb,
            i7,
            1.0F,
            0.0F,
            0.0F
        );
        drawFace(
            vertexConsumer,
            matrix,
            f6,
            f9,
            -f7,
            -f6,
            f9,
            -f7,
            -f6,
            f10,
            -f7,
            f6,
            f10,
            -f7,
            f18,
            f13,
            f19,
            f14,
            argb,
            i7,
            0.0F,
            0.0F,
            -1.0F
        );
        float f20 = i5 * f12;
        float f21 = (i5 + i3) * f12;
        if (f5 >= 1.0F) {
            drawFace(
                vertexConsumer,
                matrix,
                -f6,
                f9,
                -f7,
                f6,
                f9,
                -f7,
                f6,
                f9,
                f7,
                -f6,
                f9,
                f7,
                f16,
                f20,
                f17,
                f21,
                argb,
                i7,
                0.0F,
                1.0F,
                0.0F
            );
        }

        if (f4 <= 0.0F) {
            drawFace(
                vertexConsumer,
                matrix,
                -f6,
                f10,
                -f7,
                f6,
                f10,
                -f7,
                f6,
                f10,
                f7,
                -f6,
                f10,
                f7,
                f17,
                f20,
                (i4 + i3 + i * 2) * f11,
                f21,
                argb,
                i7,
                0.0F,
                -1.0F,
                0.0F
            );
        }
    }

    private static void drawFace(
        VertexConsumer vertexConsumer,
        Entry matrix,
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
        float f13,
        float f14,
        float f15,
        float f16,
        int argb,
        int i2,
        float f17,
        float f18,
        float f19
    ) {
        addVertex(vertexConsumer, matrix, f, f2, f3, f13, f14, argb, i2, f17, f18, f19);
        addVertex(vertexConsumer, matrix, f4, f5, f6, f15, f14, argb, i2, f17, f18, f19);
        addVertex(vertexConsumer, matrix, f7, f8, f9, f15, f16, argb, i2, f17, f18, f19);
        addVertex(vertexConsumer, matrix, f10, f11, f12, f13, f16, argb, i2, f17, f18, f19);
    }

    private static void addVertex(
        VertexConsumer vertexConsumer,
        Entry matrix,
        float x,
        float y,
        float z,
        float u,
        float v,
        int argb,
        int uv,
        float x2,
        float y2,
        float z2
    ) {
        vertexConsumer.vertex(matrix, x, y, z)
            .color(argb)
            .texture(u, v)
            .overlay(OverlayTexture.DEFAULT_UV)
            .light(uv)
            .normal(matrix, x2, y2, z2);
    }

    static int multiply(int i, int i2) {
        int i3 = (i >>> 24) * (i2 >>> 24) / 255;
        int i4 = (i >> 16 & 0xFF) * (i2 >> 16 & 0xFF) / 255;
        int i5 = (i >> 8 & 0xFF) * (i2 >> 8 & 0xFF) / 255;
        int i6 = (i & 0xFF) * (i2 & 0xFF) / 255;
        return i3 << 24 | i4 << 16 | i5 << 8 | i6;
    }

    static int withAlpha(int i, int i2) {
        return i & 16777215 | Math.max(0, Math.min(255, i2)) << 24;
    }

    @Environment(EnvType.CLIENT)
    record Appearance(Identifier skin, boolean slim, Map<Limb, List<ArmorLayer>> armor, ItemStack mainHand, ItemStack offHand) {
        static Appearance of(LivingEntity entity, boolean flag) {
            SkinTextures skinTextures = entity instanceof AbstractClientPlayerEntity player ? player.getSkin() : DefaultSkinHelper.getSteve();
            Map<Limb, List<ArmorLayer>> armor = new EnumMap<>(Limb.class);
            addArmor(
                armor,
                entity.getEquippedStack(EquipmentSlot.LEGS),
                "humanoid_leggings",
                0.5F,
                Limb.BODY,
                Limb.RIGHT_LEG,
                Limb.LEFT_LEG
            );
            addArmor(armor, entity.getEquippedStack(EquipmentSlot.FEET), "humanoid", 1.0F, Limb.RIGHT_LEG, Limb.LEFT_LEG);
            addArmor(
                armor,
                entity.getEquippedStack(EquipmentSlot.CHEST),
                "humanoid",
                1.0F,
                Limb.BODY,
                Limb.RIGHT_ARM,
                Limb.LEFT_ARM
            );
            addArmor(armor, entity.getEquippedStack(EquipmentSlot.HEAD), "humanoid", 1.0F, Limb.HEAD);
            return new Appearance(
                skinTextures.body().texturePath(),
                skinTextures.model() == PlayerSkinType.SLIM,
                armor,
                flag ? entity.getMainHandStack().copy() : ItemStack.EMPTY,
                entity.getOffHandStack().copy()
            );
        }

        private static void addArmor(
            Map<Limb, List<ArmorLayer>> map, ItemStack stack, String text, float inflate, Limb... limbs
        ) {
            EquippableComponent equippableComponent = stack.get(DataComponentTypes.EQUIPPABLE);
            if (equippableComponent != null && !equippableComponent.assetId().isEmpty()) {
                Identifier identifier = equippableComponent.assetId().get().getValue();
                Identifier id = Identifier.of(identifier.getNamespace(), "textures/entity/equipment/" + text + "/" + identifier.getPath() + ".png");
                if (!IMinecraft.mc.getResourceManager().getResource(id).isEmpty()) {
                    int color = identifier.getPath().equals("leather") ? DyedColorComponent.getColor(stack, -6265536) | 0xFF000000 : -1;

                    for (Limb limb : limbs) {
                        map.computeIfAbsent(limb, limb2 -> new ArrayList<>()).add(new ArmorLayer(id, color, inflate));
                    }
                }
            }
        }
    }

    @Environment(EnvType.CLIENT)
    record ArmorLayer(Identifier texture, int color, float inflate) {
    }

    @Environment(EnvType.CLIENT)
    static enum Limb {
        HEAD(8, 8, 8, 0, 0, 32, 0, 0.5F, 0, 0),
        BODY(8, 12, 4, 16, 16, 16, 32, 0.25F, 16, 16),
        RIGHT_ARM(4, 12, 4, 40, 16, 40, 32, 0.25F, 40, 16),
        LEFT_ARM(4, 12, 4, 32, 48, 48, 48, 0.25F, 40, 16),
        RIGHT_LEG(4, 12, 4, 0, 16, 0, 32, 0.25F, 0, 16),
        LEFT_LEG(4, 12, 4, 16, 48, 0, 48, 0.25F, 0, 16);

        final int width;
        final int height;
        final int depth;
        final int skinU;
        final int skinV;
        final int overlayU;
        final int overlayV;
        final float overlayInflate;
        final int armorU;
        final int armorV;

        private Limb(int width, int height, int depth, int skinU, int skinV, int overlayU, int overlayV, float overlayInflate, int armorU, int armorV) {
            this.width = width;
            this.height = height;
            this.depth = depth;
            this.skinU = skinU;
            this.skinV = skinV;
            this.overlayU = overlayU;
            this.overlayV = overlayV;
            this.overlayInflate = overlayInflate;
            this.armorU = armorU;
            this.armorV = armorV;
        }

        boolean isArm() {
            return this == RIGHT_ARM || this == LEFT_ARM;
        }

        boolean isLeg() {
            return this == RIGHT_LEG || this == LEFT_LEG;
        }

        boolean isLeft() {
            return this == LEFT_ARM || this == LEFT_LEG;
        }

        int width(boolean flag) {
            return flag && this.isArm() ? 3 : this.width;
        }

        int limbIndex() {
            return switch (this) {
                case RIGHT_ARM -> 0;
                case LEFT_ARM -> 1;
                case RIGHT_LEG -> 2;
                default -> 3;
            };
        }
    }
}
