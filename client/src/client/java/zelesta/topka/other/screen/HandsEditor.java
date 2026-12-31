package zelesta.topka.other.screen;

import com.mojang.blaze3d.systems.RenderSystem;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.ChatScreen;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Arm;
import net.minecraft.util.math.MathHelper;
import org.joml.Matrix4f;
import org.joml.Vector4f;
import zelesta.engine.Client;
import zelesta.topka.features.module.api.settings.impl.SliderSetting;
import zelesta.topka.other.utils.math.MathUtil;
import zelesta.topka.other.utils.render.HandPoseModule;

@Environment(EnvType.CLIENT)
public final class HandsEditor {
    private static final HandsEditor instance = new HandsEditor();
    private static final float[][] CUBE_CORNERS = new float[][]{
        {-0.55F, -0.55F, -0.3F},
        {-0.55F, -0.55F, 0.3F},
        {-0.55F, 0.55F, -0.3F},
        {-0.55F, 0.55F, 0.3F},
        {0.55F, -0.55F, -0.3F},
        {0.55F, -0.55F, 0.3F},
        {0.55F, 0.55F, -0.3F},
        {0.55F, 0.55F, 0.3F}
    };
    private final ArmBounds armBounds = new ArmBounds();
    private final ArmBounds rightBounds = new ArmBounds();
    private final Matrix4f projectionMatrix = new Matrix4f();
    private float framebufferWidth;
    private float framebufferHeight;
    private HandPoseModule handPoseModule;
    private DragState dragState;

    private HandsEditor() {
    }

    public static HandsEditor getInstance() {
        return instance;
    }

    public static boolean isEditing() {
        MinecraftClient client = MinecraftClient.getInstance();
        return client.currentScreen instanceof ChatScreen && client.options.getPerspective().isFirstPerson() && HandPoseModule.active() != null;
    }

    public void beginFrame(int i, int i2, float f) {
        this.armBounds.boundsValid = false;
        this.rightBounds.boundsValid = false;
        this.armBounds.axesCaptured = false;
        this.rightBounds.axesCaptured = false;
        this.handPoseModule = isEditing() ? HandPoseModule.active() : null;
        if (this.handPoseModule != null) {
            MinecraftClient client = MinecraftClient.getInstance();
            this.framebufferWidth = client.getWindow().getWidth();
            this.framebufferHeight = client.getWindow().getHeight();
            this.projectionMatrix.setPerspective(f * (float) (Math.PI / 180.0), (float)i / i2, 0.05F, 100.0F);
        }
    }

    public void capturePoseAxes(Arm arm, MatrixStack matrices) {
        if (this.handPoseModule != null) {
            ArmBounds boundsFor = this.boundsFor(arm);
            Matrix4f clipMatrix = this.toClipMatrix(matrices);
            clipMatrix.getColumn(0, boundsFor.xAxis);
            clipMatrix.getColumn(1, boundsFor.yAxis);
            boundsFor.axesCaptured = true;
        }
    }

    public void updateHandBounds(Arm arm, MatrixStack matrices) {
        if (this.handPoseModule != null) {
            ArmBounds boundsFor = this.boundsFor(arm);
            if (boundsFor.axesCaptured) {
                Matrix4f clipMatrix = this.toClipMatrix(matrices);
                clipMatrix.getColumn(3, boundsFor.clipPosition);
                if (!(boundsFor.clipPosition.w <= 0.05F)) {
                    float positiveInfinity = Float.POSITIVE_INFINITY;
                    float positiveInfinity2 = Float.POSITIVE_INFINITY;
                    float negativeInfinity = Float.NEGATIVE_INFINITY;
                    float negativeInfinity2 = Float.NEGATIVE_INFINITY;
                    Vector4f vector4f = new Vector4f();

                    for (float[] floats : CUBE_CORNERS) {
                        vector4f.set(floats[0], floats[1], floats[2], 1.0F).mul(clipMatrix);
                        if (!(vector4f.w <= 0.05F)) {
                            float f = (vector4f.x / vector4f.w * 0.5F + 0.5F) * this.framebufferWidth;
                            float f2 = (0.5F - vector4f.y / vector4f.w * 0.5F) * this.framebufferHeight;
                            positiveInfinity = Math.min(positiveInfinity, f);
                            positiveInfinity2 = Math.min(positiveInfinity2, f2);
                            negativeInfinity = Math.max(negativeInfinity, f);
                            negativeInfinity2 = Math.max(negativeInfinity2, f2);
                        }
                    }

                    if (Float.isFinite(positiveInfinity) && Float.isFinite(negativeInfinity2)) {
                        boundsFor.originX = (boundsFor.clipPosition.x / boundsFor.clipPosition.w * 0.5F + 0.5F) * this.framebufferWidth;
                        boundsFor.originY = (0.5F - boundsFor.clipPosition.y / boundsFor.clipPosition.w * 0.5F) * this.framebufferHeight;
                        boundsFor.minX = Math.max(0.0F, positiveInfinity - 12.0F);
                        boundsFor.minY = Math.max(0.0F, positiveInfinity2 - 12.0F);
                        boundsFor.maxX = Math.min(this.framebufferWidth, negativeInfinity + 12.0F);
                        boundsFor.maxY = Math.min(this.framebufferHeight, negativeInfinity2 + 12.0F);
                        boundsFor.boundsValid = true;
                    }
                }
            }
        }
    }

    public boolean mouseButton(double mouseX, double mouseY, int button, boolean flag) {
        if (!flag) {
            if (this.dragState != null && this.dragState.button == button) {
                this.finishDrag();
                return true;
            } else {
                return false;
            }
        } else if (this.dragState == null && (button == 0 || button == 1)) {
            Arm arm = this.armAt(mouseX, mouseY);
            if (arm == null) {
                return false;
            } else {
                ArmBounds boundsFor = this.boundsFor(arm);
                this.dragState = new DragState(
                    this.handPoseModule,
                    arm,
                    button,
                    mouseX,
                    mouseY,
                    this.handPoseModule.poseX(arm).getValue(),
                    this.handPoseModule.poseY(arm).getValue(),
                    new Vector4f(boundsFor.clipPosition),
                    new Vector4f(boundsFor.xAxis),
                    new Vector4f(boundsFor.yAxis),
                    this.framebufferWidth,
                    this.framebufferHeight
                );
                return true;
            }
        } else {
            return false;
        }
    }

    public void mouseMoved(double d, double d2) {
        DragState dragState = this.dragState;
        if (dragState != null) {
            if (isEditing() && dragState.target == HandPoseModule.active()) {
                Vector4f anchor = dragState.anchor;
                Vector4f xAxis = dragState.xAxis;
                Vector4f yAxis = dragState.yAxis;
                double d3 = anchor.x / anchor.w + 2.0 * (d - dragState.mouseX) / dragState.width;
                double d4 = anchor.y / anchor.w - 2.0 * (d2 - dragState.mouseY) / dragState.height;
                double d5 = xAxis.x - d3 * xAxis.w;
                double d6 = yAxis.x - d3 * yAxis.w;
                double d7 = xAxis.y - d4 * xAxis.w;
                double d8 = yAxis.y - d4 * yAxis.w;
                double d9 = d5 * d8 - d6 * d7;
                if (Double.isFinite(d9) && !(Math.abs(d9) < 1.0E-6)) {
                    double d10 = d3 * anchor.w - anchor.x;
                    double d11 = d4 * anchor.w - anchor.y;
                    SliderSetting sliderSetting = dragState.target.poseX(dragState.arm);
                    SliderSetting poseY = dragState.target.poseY(dragState.arm);
                    float f = (float)((d10 * d8 - d11 * d6) / d9) * dragState.target.poseXDirection(dragState.arm);
                    float f2 = (float)((d5 * d11 - d7 * d10) / d9);
                    sliderSetting.set(MathHelper.clamp(dragState.valueX + f, sliderSetting.min, sliderSetting.max));
                    poseY.set(MathHelper.clamp(dragState.valueY + f2, poseY.min, poseY.max));
                }
            } else {
                this.finishDrag();
            }
        }
    }

    public boolean mouseScrolled(double d, double d2, double d3) {
        if (d3 == 0.0) {
            return false;
        } else {
            Arm arm = this.armAt(d, d2);
            if (arm == null) {
                return false;
            } else {
                SliderSetting sliderSetting = this.handPoseModule.poseScale(arm);
                float f = sliderSetting.getValue() + (d3 > 0.0 ? 1.0F : -1.0F) * sliderSetting.increment;
                sliderSetting.set(MathHelper.clamp(MathUtil.round(f, sliderSetting.increment), sliderSetting.min, sliderSetting.max));
                return true;
            }
        }
    }

    public void finishDrag() {
        if (this.dragState != null) {
            this.dragState = null;
            if (Client.get() != null && Client.get().configManager() != null) {
                Client.get().configManager().autoSave();
            }
        }
    }

    private Arm armAt(double d, double d2) {
        if (this.handPoseModule != null && isEditing() && this.handPoseModule == HandPoseModule.active()) {
            boolean flag = this.armBounds.contains(d, d2);
            boolean flag2 = this.rightBounds.contains(d, d2);
            if (flag && flag2) {
                return this.armBounds.distanceSquaredToOrigin(d, d2) <= this.rightBounds.distanceSquaredToOrigin(d, d2) ? Arm.LEFT : Arm.RIGHT;
            } else {
                return flag ? Arm.LEFT : (flag2 ? Arm.RIGHT : null);
            }
        } else {
            return null;
        }
    }

    private ArmBounds boundsFor(Arm arm) {
        return arm == Arm.LEFT ? this.armBounds : this.rightBounds;
    }

    private Matrix4f toClipMatrix(MatrixStack matrices) {
        return this.projectionMatrix.mul(RenderSystem.getModelViewMatrix(), new Matrix4f()).mul(matrices.peek().getPositionMatrix());
    }

    @Environment(EnvType.CLIENT)
    private record DragState(
        HandPoseModule target,
        Arm arm,
        int button,
        double mouseX,
        double mouseY,
        float valueX,
        float valueY,
        Vector4f anchor,
        Vector4f xAxis,
        Vector4f yAxis,
        float width,
        float height
    ) {
    }

    @Environment(EnvType.CLIENT)
    private static final class ArmBounds {
        private final Vector4f clipPosition = new Vector4f();
        private final Vector4f xAxis = new Vector4f();
        private final Vector4f yAxis = new Vector4f();
        private float originX;
        private float originY;
        private float minX;
        private float minY;
        private float maxX;
        private float maxY;
        private boolean boundsValid;
        private boolean axesCaptured;

        private boolean contains(double d, double d2) {
            return this.boundsValid && d >= this.minX && d <= this.maxX && d2 >= this.minY && d2 <= this.maxY;
        }

        private double distanceSquaredToOrigin(double d, double d2) {
            double d3 = d - this.originX;
            double d4 = d2 - this.originY;
            return d3 * d3 + d4 * d4;
        }
    }
}
