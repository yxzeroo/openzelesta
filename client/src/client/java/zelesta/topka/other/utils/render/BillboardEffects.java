package zelesta.topka.other.utils.render;

import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.platform.DestFactor;
import com.mojang.blaze3d.platform.SourceFactor;
import com.mojang.blaze3d.vertex.VertexFormat.DrawMode;
import java.util.function.Function;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.RenderSetup;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider.Immediate;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.util.Identifier;
import net.minecraft.util.Util;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

@Environment(EnvType.CLIENT)
public final class BillboardEffects {
    private static final BlendFunction ADDITIVE_BLEND = new BlendFunction(
        SourceFactor.SRC_ALPHA, DestFactor.ONE, SourceFactor.ZERO, DestFactor.ONE
    );
    private static final RenderPipeline PIPELINE = RenderPipelines.register(
        RenderPipeline.builder(RenderPipelines.POSITION_TEX_COLOR_SNIPPET)
            .withLocation(Identifier.of("client", "pipeline/billboard_effects"))
            .withVertexFormat(VertexFormats.POSITION_TEXTURE_COLOR, DrawMode.QUADS)
            .withCull(false)
            .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
            .withDepthWrite(false)
            .withBlend(ADDITIVE_BLEND)
            .build()
    );
    private static final RenderPipeline DEPTH_PIPELINE = RenderPipelines.register(
        RenderPipeline.builder(RenderPipelines.POSITION_TEX_COLOR_SNIPPET)
            .withLocation(Identifier.of("client", "pipeline/billboard_effects_depth"))
            .withVertexFormat(VertexFormats.POSITION_TEXTURE_COLOR, DrawMode.QUADS)
            .withCull(false)
            .withDepthTestFunction(DepthTestFunction.LEQUAL_DEPTH_TEST)
            .withDepthWrite(false)
            .withBlend(ADDITIVE_BLEND)
            .build()
    );
    private static final Function<Identifier, RenderLayer> LAYERS = Util.memoize(
        id -> RenderLayer.of(
            "billboard_effects",
            RenderSetup.builder(PIPELINE).texture("Sampler0", id).translucent().expectedBufferSize(16384).build()
        )
    );
    private static final Function<Identifier, RenderLayer> DEPTH_LAYERS = Util.memoize(
        id -> RenderLayer.of(
            "billboard_effects_depth",
            RenderSetup.builder(DEPTH_PIPELINE).texture("Sampler0", id).translucent().expectedBufferSize(16384).build()
        )
    );
    private static final Vector3f RIGHT_AXIS = new Vector3f();
    private static final Vector3f UP_AXIS = new Vector3f();

    private BillboardEffects() {
    }

    public static VertexConsumer buffer(Immediate immediate, Identifier identifier) {
        return immediate.getBuffer(LAYERS.apply(identifier));
    }

    public static void quad(Immediate immediate, Matrix4f matrix, Identifier identifier, float u, float v, float u2, float v2, int argb) {
        VertexConsumer vertexConsumer = buffer(immediate, identifier);
        vertexConsumer.vertex(matrix, -0.5F, -0.5F, 0.0F).texture(u, v2).color(argb);
        vertexConsumer.vertex(matrix, 0.5F, -0.5F, 0.0F).texture(u2, v2).color(argb);
        vertexConsumer.vertex(matrix, 0.5F, 0.5F, 0.0F).texture(u2, v).color(argb);
        vertexConsumer.vertex(matrix, -0.5F, 0.5F, 0.0F).texture(u, v).color(argb);
    }

    public static void draw(
        Immediate immediate, Matrix4f matrix4f, Identifier identifier, Camera camera, Vec3d vec, Vec3d vec2, float f, float f2, int argb
    ) {
        draw(immediate, matrix4f, identifier, camera, vec, vec2, f, f2, argb, false);
    }

    public static void draw(
        Immediate immediate, Matrix4f matrix, Identifier identifier, Camera camera, Vec3d vec, Vec3d vec2, float f, float f2, int argb, boolean flag
    ) {
        Quaternionf rotation = camera.getRotation();
        float f3 = f * 0.5F;
        rotation.transform(1.0F, 0.0F, 0.0F, RIGHT_AXIS);
        rotation.transform(0.0F, 1.0F, 0.0F, UP_AXIS);
        if (f2 != 0.0F) {
            float radians = (float)Math.toRadians(f2);
            float f4 = MathHelper.cos(radians);
            float f5 = MathHelper.sin(radians);
            float x = RIGHT_AXIS.x;
            float y = RIGHT_AXIS.y;
            float z = RIGHT_AXIS.z;
            RIGHT_AXIS.set(x * f4 + UP_AXIS.x * f5, y * f4 + UP_AXIS.y * f5, z * f4 + UP_AXIS.z * f5);
            UP_AXIS.set(UP_AXIS.x * f4 - x * f5, UP_AXIS.y * f4 - y * f5, UP_AXIS.z * f4 - z * f5);
        }

        float f6 = RIGHT_AXIS.x * f3;
        float f7 = RIGHT_AXIS.y * f3;
        float f8 = RIGHT_AXIS.z * f3;
        float f9 = UP_AXIS.x * f3;
        float f10 = UP_AXIS.y * f3;
        float f11 = UP_AXIS.z * f3;
        float f12 = (float)(vec2.x - vec.x);
        float f13 = (float)(vec2.y - vec.y);
        float f14 = (float)(vec2.z - vec.z);
        VertexConsumer buffer = immediate.getBuffer((flag ? DEPTH_LAYERS : LAYERS).apply(identifier));
        buffer.vertex(matrix, f12 - f6 - f9, f13 - f7 - f10, f14 - f8 - f11).texture(0.0F, 1.0F).color(argb);
        buffer.vertex(matrix, f12 + f6 - f9, f13 + f7 - f10, f14 + f8 - f11).texture(1.0F, 1.0F).color(argb);
        buffer.vertex(matrix, f12 + f6 + f9, f13 + f7 + f10, f14 + f8 + f11).texture(1.0F, 0.0F).color(argb);
        buffer.vertex(matrix, f12 - f6 + f9, f13 - f7 + f10, f14 - f8 + f11).texture(0.0F, 0.0F).color(argb);
    }

    public static void ground(
        Immediate immediate, Matrix4f matrix, Identifier identifier, Vec3d vec, Vec3d vec2, float f, float f2, float value, int argb
    ) {
        float f3 = -MathHelper.sin(value);
        float f4 = MathHelper.cos(value);
        float f5 = f4 * f * 0.5F;
        float f6 = -f3 * f * 0.5F;
        float f7 = f3 * f2 * 0.5F;
        float f8 = f4 * f2 * 0.5F;
        float f9 = (float)(vec2.x - vec.x);
        float y = (float)(vec2.y - vec.y);
        float f10 = (float)(vec2.z - vec.z);
        VertexConsumer buffer = immediate.getBuffer(DEPTH_LAYERS.apply(identifier));
        buffer.vertex(matrix, f9 - f5 - f7, y, f10 - f6 - f8).texture(0.0F, 1.0F).color(argb);
        buffer.vertex(matrix, f9 + f5 - f7, y, f10 + f6 - f8).texture(1.0F, 1.0F).color(argb);
        buffer.vertex(matrix, f9 + f5 + f7, y, f10 + f6 + f8).texture(1.0F, 0.0F).color(argb);
        buffer.vertex(matrix, f9 - f5 + f7, y, f10 - f6 + f8).texture(0.0F, 0.0F).color(argb);
    }

    public static void streak(Immediate immediate, Matrix4f matrix, Identifier identifier, Vec3d vec, Vec3d vec2, Vec3d vec3, float f, int argb) {
        float f2 = (float)(vec2.x - vec.x);
        float f3 = (float)(vec2.y - vec.y);
        float f4 = (float)(vec2.z - vec.z);
        float f5 = (float)(vec3.x - vec.x);
        float f6 = (float)(vec3.y - vec.y);
        float f7 = (float)(vec3.z - vec.z);
        float f8 = f5 - f2;
        float f9 = f6 - f3;
        float f10 = f7 - f4;
        float f11 = f9 * f4 - f10 * f3;
        float f12 = f10 * f2 - f8 * f4;
        float f13 = f8 * f3 - f9 * f2;
        float f14 = MathHelper.sqrt(f11 * f11 + f12 * f12 + f13 * f13);
        if (!(f14 < 1.0E-6F)) {
            float f15 = f * 0.5F / f14;
            f11 *= f15;
            f12 *= f15;
            f13 *= f15;
            VertexConsumer buffer = immediate.getBuffer(DEPTH_LAYERS.apply(identifier));
            buffer.vertex(matrix, f2 - f11, f3 - f12, f4 - f13).texture(0.0F, 1.0F).color(argb);
            buffer.vertex(matrix, f2 + f11, f3 + f12, f4 + f13).texture(1.0F, 1.0F).color(argb);
            buffer.vertex(matrix, f5 + f11, f6 + f12, f7 + f13).texture(1.0F, 0.0F).color(argb);
            buffer.vertex(matrix, f5 - f11, f6 - f12, f7 - f13).texture(0.0F, 0.0F).color(argb);
        }
    }
}
