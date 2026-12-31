package zelesta.topka.features.module.impl.render.cars;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.textures.GpuTextureView;
import java.util.Arrays;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderContext;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.GpuSampler;
import net.minecraft.client.texture.AbstractTexture;
import net.minecraft.entity.player.PlayerModelPart;
import net.minecraft.entity.player.PlayerSkinType;
import net.minecraft.entity.player.SkinTextures;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.LightType;
import net.minecraft.world.attribute.EnvironmentAttributes;
import org.joml.Matrix4f;
import org.joml.Vector3f;

@Environment(EnvType.CLIENT)
final class Accents {
    private static final float[] FACE_SHADES = new float[]{1.0F, 0.8F, 0.6F};
    private static final int MAX_VERTICES = 360;
    private static final float[][] positions = new float[3][1080];
    private static final float[][] uvs = new float[3][720];
    private static final int[] vertexCounts = new int[3];
    private static float skinHeight = 64.0F;

    private Accents() {
    }

    static void render(WorldRenderContext worldRenderContext, NamesHelper.Spec spec, MountsPose carTransform, float tickProgress, Matrix4f matrix4f) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.player != null && client.world != null && !client.player.isInvisible()) {
            float f2 = Math.clamp((SpecHelper.boarding(tickProgress) - 0.66F) / 0.34F, 0.0F, 1.0F);
            if (!(f2 <= 0.0F)) {
                f2 = f2 * f2 * (3.0F - 2.0F * f2);
                SkinTextures skin = client.player.getSkin();
                AbstractTexture texture = client.getTextureManager().getTexture(skin.body().texturePath());
                GpuTextureView gpuTextureView = texture == null ? null : texture.getGlTextureView();
                if (gpuTextureView != null && !gpuTextureView.isClosed()) {
                    boolean flag = gpuTextureView.getHeight(0) * 2 == gpuTextureView.getWidth(0);
                    skinHeight = flag ? 32.0F : 64.0F;
                    boolean flag2 = skin.model() == PlayerSkinType.SLIM;
                    Arrays.fill(vertexCounts, 0);
                    buildArm(client, spec, carTransform, 1, f2, flag, flag2);
                    buildArm(client, spec, carTransform, -1, f2, flag, flag2);
                    float f3 = lightBrightness(client, tickProgress);
                    GpuSampler gpuSampler = RenderSystem.getSamplerCache().get(FilterMode.NEAREST);

                    for (int i = 0; i < 3; i++) {
                        if (vertexCounts[i] != 0) {
                            DrawTrianglesHelper.drawTriangles(
                                worldRenderContext,
                                gpuTextureView,
                                gpuSampler,
                                matrix4f,
                                Arrays.copyOf(positions[i], vertexCounts[i] * 3),
                                Arrays.copyOf(uvs[i], vertexCounts[i] * 2),
                                f3 * FACE_SHADES[i]
                            );
                        }
                    }
                }
            }
        }
    }

    private static void buildArm(MinecraftClient client, NamesHelper.Spec spec, MountsPose carTransform, int i, float f, boolean flag, boolean flag2) {
        Vector3f vector3f = spec.kind() == NamesHelper.CarKind.CAR ? steeringHandPosition(spec, carTransform, i) : gripHandPosition(spec, carTransform, i);
        if (vector3f != null) {
            boolean flag3 = spec.kind() == NamesHelper.CarKind.CAR;
            Vector3f eye = spec.eye();
            Vector3f vector3f2 = new Vector3f(
                eye.x + i * (flag3 ? 0.2F : 0.24F), eye.y - (flag3 ? 0.36F : 0.3F), eye.z + (flag3 ? -0.02F : 0.02F)
            );
            Vector3f vector3f3 = new Vector3f(vector3f2).lerp(vector3f, f);
            Vector3f vector3f4 = new Vector3f(vector3f2).lerp(vector3f3, 0.5F).add(i * 0.05F, flag3 ? -0.13F : -0.1F, 0.0F);
            Vector3f vector3f5 = new Vector3f(vector3f3).sub(vector3f4).normalize();
            Vector3f vector3f6 = new Vector3f(vector3f3).sub(new Vector3f(vector3f5).mul(0.055F));
            Vector3f vector3f7 = new Vector3f(vector3f3).add(new Vector3f(vector3f5).mul(0.03F));
            int i2 = flag2 ? 3 : 4;
            int i3 = i > 0 && !flag ? 32 : 40;
            int i4 = i > 0 && !flag ? 48 : 16;
            float f2 = 0.03F;
            addArmSegment(vector3f2, vector3f4, f2 * 1.15F, i3, i4, i2, 0, 5, i);
            addArmSegment(vector3f4, vector3f6, f2, i3, i4, i2, 5, 10, i);
            addArmSegment(vector3f6, vector3f7, f2 * 1.3F, i3, i4, i2, 10, 12, i);
            if (!flag && client.player.isModelPartVisible(i > 0 ? PlayerModelPart.LEFT_SLEEVE : PlayerModelPart.RIGHT_SLEEVE)) {
                int i5 = i > 0 ? 48 : 40;
                int i6 = i > 0 ? 48 : 32;
                addArmSegment(vector3f2, vector3f4, f2 * 1.15F + 0.004F, i5, i6, i2, 0, 5, i);
                addArmSegment(vector3f4, vector3f6, f2 + 0.004F, i5, i6, i2, 5, 10, i);
            }
        }
    }

    private static Vector3f steeringHandPosition(NamesHelper.Spec spec, MountsPose carTransform, int i) {
        NamesHelper.Steering steer = spec.steer();
        if (steer == null) {
            return null;
        } else {
            Vector3f vector3f = new Vector3f(steer.axis()).normalize();
            Vector3f vector3f2 = new Vector3f(0.0F, 1.0F, 0.0F).sub(new Vector3f(vector3f).mul(vector3f.y)).normalize();
            Vector3f vector3f3 = new Vector3f(vector3f).cross(vector3f2);
            float value = i * 1.42F + Math.clamp(carTransform.steer * steer.ratio(), -0.9F, 0.9F);
            float f = MathHelper.cos(value) * spec.rimRadius();
            float f2 = MathHelper.sin(value) * spec.rimRadius();
            return new Vector3f(steer.pivot())
                .add(vector3f2.x * f + vector3f3.x * f2, vector3f2.y * f + vector3f3.y * f2, vector3f2.z * f + vector3f3.z * f2);
        }
    }

    private static Vector3f gripHandPosition(NamesHelper.Spec spec, MountsPose carTransform, int i) {
        Vector3f vector3f = i > 0 ? spec.gripLeft() : spec.gripRight();
        if (vector3f == null) {
            return null;
        } else {
            NamesHelper.Steering steer = spec.steer();
            if (steer == null) {
                return new Vector3f(vector3f);
            } else {
                float f = (spec.bike() ? carTransform.wheelAngle : carTransform.steer) * steer.ratio();
                Vector3f pivot = steer.pivot();
                Vector3f axis = steer.axis();
                return new Matrix4f()
                    .translate(pivot)
                    .rotate(f, axis.x, axis.y, axis.z)
                    .translate(-pivot.x, -pivot.y, -pivot.z)
                    .transformPosition(new Vector3f(vector3f));
            }
        }
    }

    private static void addArmSegment(Vector3f vector3f, Vector3f vector3f2, float f, int i, int i2, int i3, int i4, int i5, int i6) {
        Vector3f vector3f3 = new Vector3f(vector3f2).sub(vector3f).normalize();
        Vector3f vector3f4 = new Vector3f(vector3f3).cross(0.0F, 1.0F, 0.0F);
        if (vector3f4.lengthSquared() < 1.0E-6F) {
            vector3f4.set(1.0F, 0.0F, 0.0F);
        }

        vector3f4.normalize();
        Vector3f vector3f5 = new Vector3f(vector3f4).cross(vector3f3).normalize();
        Vector3f vector3f6 = offsetPoint(vector3f, vector3f4, vector3f5, -f, f);
        Vector3f vector3f7 = offsetPoint(vector3f, vector3f4, vector3f5, f, f);
        Vector3f vector3f8 = offsetPoint(vector3f, vector3f4, vector3f5, f, -f);
        Vector3f vector3f9 = offsetPoint(vector3f, vector3f4, vector3f5, -f, -f);
        Vector3f vector3f10 = offsetPoint(vector3f2, vector3f4, vector3f5, -f, f);
        Vector3f vector3f11 = offsetPoint(vector3f2, vector3f4, vector3f5, f, f);
        Vector3f vector3f12 = offsetPoint(vector3f2, vector3f4, vector3f5, f, -f);
        Vector3f vector3f13 = offsetPoint(vector3f2, vector3f4, vector3f5, -f, -f);
        float f2 = i2 + 4 + i4;
        float f3 = i2 + 4 + i5;
        float f4 = i;
        float f5 = i + 4;
        float f6 = i + 4 + i3;
        float f7 = i + 8 + i3;
        addFace(0, vector3f6, vector3f7, vector3f11, vector3f10, f7, f2, f7 + i3, f3);
        addFace(2, vector3f9, vector3f8, vector3f12, vector3f13, f5, f2, f5 + i3, f3);
        addFace(1, vector3f7, vector3f8, vector3f12, vector3f11, i6 > 0 ? f6 : f4, f2, (i6 > 0 ? f6 : f4) + 4.0F, f3);
        addFace(1, vector3f6, vector3f9, vector3f13, vector3f10, i6 > 0 ? f4 : f6, f2, (i6 > 0 ? f4 : f6) + 4.0F, f3);
        addFace(1, vector3f6, vector3f7, vector3f8, vector3f9, i + 4, i2, i + 4 + i3, i2 + 4);
        addFace(1, vector3f10, vector3f11, vector3f12, vector3f13, i + 4 + i3, i2, i + 4 + 2 * i3, i2 + 4);
    }

    private static Vector3f offsetPoint(Vector3f vector3f, Vector3f vector3f2, Vector3f vector3f3, float f, float f2) {
        return new Vector3f(
            vector3f.x + vector3f2.x * f + vector3f3.x * f2, vector3f.y + vector3f2.y * f + vector3f3.y * f2, vector3f.z + vector3f2.z * f + vector3f3.z * f2
        );
    }

    private static void addFace(
        int i, Vector3f vector3f, Vector3f vector3f2, Vector3f vector3f3, Vector3f vector3f4, float f, float f2, float f3, float f4
    ) {
        addVertex(i, vector3f, f, f2);
        addVertex(i, vector3f2, f3, f2);
        addVertex(i, vector3f3, f3, f4);
        addVertex(i, vector3f, f, f2);
        addVertex(i, vector3f3, f3, f4);
        addVertex(i, vector3f4, f, f4);
    }

    private static void addVertex(int i, Vector3f vector3f, float f, float f2) {
        int i2 = vertexCounts[i];
        if (i2 < MAX_VERTICES) {
            positions[i][i2 * 3] = vector3f.x;
            positions[i][i2 * 3 + 1] = vector3f.y;
            positions[i][i2 * 3 + 2] = vector3f.z;
            uvs[i][i2 * 2] = f / 64.0F;
            uvs[i][i2 * 2 + 1] = f2 / skinHeight;
            vertexCounts[i] = i2 + 1;
        }
    }

    private static float lightBrightness(MinecraftClient client, float tickProgress) {
        BlockPos ofFloored = BlockPos.ofFloored(SpecHelper.renderPosition(tickProgress).add(0.0, 1.0, 0.0));
        float f = client.world.getLightLevel(LightType.SKY, ofFloored) / 15.0F;
        float f2 = client.world.getLightLevel(LightType.BLOCK, ofFloored) / 15.0F;
        float value = client.gameRenderer.getCamera().getEnvironmentAttributeInterpolator().get(EnvironmentAttributes.SUN_ANGLE_VISUAL, tickProgress)
            * (float) (Math.PI / 180.0);
        float f3 = client.world.getDimension().hasSkyLight() ? Math.clamp(MathHelper.cos(value) * 3.0F + 0.25F, 0.0F, 1.0F) : 0.0F;
        return Math.clamp(0.3F + f * (0.13F + 0.58F * f3) + f2 * 0.65F, 0.3F, 1.0F);
    }
}
