package zelesta.topka.inject;

import com.mojang.blaze3d.buffers.GpuBufferSlice;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.RenderTickCounter;
import net.minecraft.client.render.WorldRenderer;
import net.minecraft.client.util.memory.ObjectAllocator;
import org.joml.Matrix4f;
import org.joml.Vector4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import zelesta.topka.features.module.impl.render.cars.CompositeHelper;

@Environment(EnvType.CLIENT)
@Mixin({WorldRenderer.class})
public abstract class CarsWorldMixin {
    @Inject(
        method = {"render(Lnet/minecraft/client/util/memory/ObjectAllocator;Lnet/minecraft/client/render/RenderTickCounter;ZLnet/minecraft/client/render/Camera;Lorg/joml/Matrix4f;Lorg/joml/Matrix4f;Lorg/joml/Matrix4f;Lcom/mojang/blaze3d/buffers/GpuBufferSlice;Lorg/joml/Vector4f;Z)V"},
        at = {@At("HEAD")}
    )
    private void zelesta$cars_mountWorldStart(
        ObjectAllocator objectAllocator,
        RenderTickCounter renderTickCounter,
        boolean flag,
        Camera camera,
        Matrix4f matrix4f,
        Matrix4f matrix4f2,
        Matrix4f matrix4f3,
        GpuBufferSlice gpuBufferSlice,
        Vector4f vector4f,
        boolean flag2,
        CallbackInfo ci
    ) {
        CompositeHelper.beginWorld();
        CompositeHelper.frameMatrices(matrix4f, matrix4f2);
    }

    @Inject(
        method = {"render(Lnet/minecraft/client/util/memory/ObjectAllocator;Lnet/minecraft/client/render/RenderTickCounter;ZLnet/minecraft/client/render/Camera;Lorg/joml/Matrix4f;Lorg/joml/Matrix4f;Lorg/joml/Matrix4f;Lcom/mojang/blaze3d/buffers/GpuBufferSlice;Lorg/joml/Vector4f;Z)V"},
        at = {@At("RETURN")}
    )
    private void zelesta$cars_mountWorldEnd(CallbackInfo ci) {
        CompositeHelper.endWorld();
    }
}
