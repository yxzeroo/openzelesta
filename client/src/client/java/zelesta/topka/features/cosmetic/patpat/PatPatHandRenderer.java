package zelesta.topka.features.cosmetic.patpat;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.RenderLayers;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.VertexConsumerProvider.Immediate;
import net.minecraft.client.render.WorldRenderer;
import net.minecraft.client.util.BufferAllocator;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.client.util.math.MatrixStack.Entry;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos.Mutable;
import net.minecraft.util.math.Vec3d;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import zelesta.topka.features.cosmetic.CosmeticResources;

@Environment(EnvType.CLIENT)
public final class PatPatHandRenderer {
    private static final Identifier TEXTURE = CosmeticResources.id("textures/cosmetic/pat/pat_hand.png");
    private static final int MAX_HANDS = 16;
    private static final float FRAME_WIDTH_U = 0.2F;
    private static final float FRAME_INSET_U = 0.0015F;
    private static final float[] CORNER_V = new float[]{0.0F, 1.0F, 1.0F, 0.0F};
    private final BufferAllocator bufferAllocator = new BufferAllocator(4096);
    private final float[] quadCorners = new float[192];
    private final float[] frameStartUs = new float[16];
    private final float[] frameEndUs = new float[16];
    private final int[] lightCoords = new int[16];
    private final Vector3f cameraRight = new Vector3f();
    private final Vector3f cameraUp = new Vector3f();
    private final Mutable mutable = new Mutable();

    public void render(MatrixStack matrices, float deltaTicks) {
        MinecraftClient client = MinecraftClient.getInstance();
        PatPatManager patManager = PatPatManager.INSTANCE;
        if (client.world != null && PatPatFeature.isEnabled()) {
            patManager.prune(client.world, System.currentTimeMillis(), 240L);
            if (!patManager.isEmpty()) {
                int quads = this.buildQuads(client, patManager, client.gameRenderer.getCamera(), deltaTicks);
                if (quads != 0) {
                    Immediate immediate = VertexConsumerProvider.immediate(this.bufferAllocator);
                    VertexConsumer buffer = immediate.getBuffer(RenderLayers.entityTranslucent(TEXTURE));
                    Entry matrix = matrices.peek();

                    for (int j = 0; j < quads; j++) {
                        int i2 = j * 12;

                        for (int k = 0; k < 4; k++) {
                            int i3 = i2 + k * 3;
                            buffer.vertex(matrix, this.quadCorners[i3], this.quadCorners[i3 + 1], this.quadCorners[i3 + 2])
                                .color(-1)
                                .texture(k < 2 ? this.frameStartUs[j] : this.frameEndUs[j], CORNER_V[k])
                                .overlay(OverlayTexture.DEFAULT_UV)
                                .light(this.lightCoords[j])
                                .normal(matrix, 0.0F, 1.0F, 0.0F);
                        }
                    }

                    immediate.draw();
                }
            }
        } else {
            if (!patManager.isEmpty()) {
                patManager.clear();
            }
        }
    }

    private int buildQuads(MinecraftClient client, PatPatManager patManager, Camera camera, float deltaTicks) {
        Quaternionf rotation = camera.getRotation();
        rotation.transform(1.0F, 0.0F, 0.0F, this.cameraRight);
        rotation.transform(0.0F, 1.0F, 0.0F, this.cameraUp);
        Vec3d cameraPos = camera.getCameraPos();
        float f = 0.425F;
        float f2 = this.cameraRight.x * f;
        float f3 = this.cameraRight.y * f;
        float f4 = this.cameraRight.z * f;
        float f5 = this.cameraUp.x * f;
        float f6 = this.cameraUp.y * f;
        float f7 = this.cameraUp.z * f;
        long currentTimeMillis = System.currentTimeMillis();
        int i = 0;

        for (PatPatManager.Pat pat : patManager.pats()) {
            if (i >= 16) {
                break;
            }

            LivingEntity entity = pat.entity();
            if (!entity.isInvisible()) {
                float f8 = PatPatManager.eased(pat.linear(currentTimeMillis, 240L));
                float f9 = PatPatManager.squashOf(f8, 0.425F, pat.height());
                Vec3d lerpedPos = entity.getLerpedPos(deltaTicks);
                double y = lerpedPos.y + PatPatFeature.nameTagHeight(entity, deltaTicks) * f9 + 0.11F;
                float f10 = (float)(lerpedPos.x - cameraPos.x);
                float f11 = (float)(y - cameraPos.y);
                float f12 = (float)(lerpedPos.z - cameraPos.z);
                int i2 = i * 12;
                this.setCorner(i2, f10 - f2 + f5, f11 - f3 + f6, f12 - f4 + f7);
                this.setCorner(i2 + 3, f10 - f2 - f5, f11 - f3 - f6, f12 - f4 - f7);
                this.setCorner(i2 + 6, f10 + f2 - f5, f11 + f3 - f6, f12 + f4 - f7);
                this.setCorner(i2 + 9, f10 + f2 + f5, f11 + f3 + f6, f12 + f4 + f7);
                int frameOf = PatPatManager.frameOf(f8);
                this.frameStartUs[i] = frameOf * 0.2F + 0.0015F;
                this.frameEndUs[i] = (frameOf + 1) * 0.2F - 0.0015F;
                this.mutable.set(lerpedPos.x, y, lerpedPos.z);
                this.lightCoords[i] = WorldRenderer.getLightmapCoordinates(client.world, this.mutable);
                i++;
            }
        }

        return i;
    }

    private void setCorner(int i, float f, float f2, float f3) {
        this.quadCorners[i] = f;
        this.quadCorners[i + 1] = f2;
        this.quadCorners[i + 2] = f3;
    }
}
