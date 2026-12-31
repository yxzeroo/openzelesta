package zelesta.topka.features.module.impl.render;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.util.hit.HitResult.Type;
import org.joml.Matrix3x2fStack;
import zelesta.hud.hud.TargetTracker;
import zelesta.hud.render.ShapeBatch;
import zelesta.hud.render.style.Corners;
import zelesta.topka.features.module.api.Category;
import zelesta.topka.features.module.api.Module;
import zelesta.topka.features.module.api.ModuleInfo;
import zelesta.topka.features.module.api.settings.impl.BooleanSetting;
import zelesta.topka.features.module.api.settings.impl.ColorSetting;
import zelesta.topka.features.module.api.settings.impl.ModeSetting;
import zelesta.topka.features.module.api.settings.impl.PixelGridSetting;
import zelesta.topka.features.module.api.settings.impl.SliderSetting;
import zelesta.topka.other.utils.animation.Animation;
import zelesta.topka.other.utils.colors.ColorUtil;
import zelesta.topka.other.utils.other.Instance;

@ModuleInfo(
    name = "Cross Hair",
    desc = "Custom crosshair",
    category = Category.RENDER
)
@Environment(EnvType.CLIENT)
public class CrossHair extends Module {
    public static final int GRID_SIZE = 21;
    public ModeSetting type = new ModeSetting(
        this, "Mode", "Classic", "Circle & Inertia", "Thunder Shuriken", "Spinning Cross", "Dynamic Brackets", "Hitmarker", "Dot", "Custom"
    );
    public final SliderSetting crosshairSize = new SliderSetting(this, "Size", 5.0F, 1.0F, 20.0F, 0.5F).setVisible(this::hasSize);
    public final SliderSetting crosshairThick = new SliderSetting(this, "Thickness", 1.5F, 0.5F, 4.0F, 0.25F)
        .setVisible(() -> this.isProcedural() && !this.type.is("Dot"));
    public final SliderSetting crosshairGap = new SliderSetting(this, "Gap", 2.5F, 0.0F, 15.0F, 0.5F).setVisible(this::hasGap);
    public final SliderSetting spinSpeed = new SliderSetting(this, "Spin speed", 1.5F, 0.2F, 5.0F, 0.1F).setVisible(this::isSpinning);
    public final BooleanSetting dynamicGap = new BooleanSetting(this, "Dynamic cooldown", true).setVisible(this::isDynamicCapable);
    public final SliderSetting cooldownStrength = new SliderSetting(this, "Cooldown strength", 8.0F, 1.0F, 20.0F, 1.0F)
        .setVisible(() -> this.isClassic() && this.dynamicGap.getValue());
    public final BooleanSetting inertia = new BooleanSetting(this, "Camera inertia", true).setVisible(this::isCircle);
    public final BooleanSetting tShape = new BooleanSetting(this, "T-Mode", false).setVisible(this::isClassic);
    public final BooleanSetting crosshairOutline = new BooleanSetting(this, "Outline", true).setVisible(this::isProcedural);
    public final BooleanSetting drawCenterDot = new BooleanSetting(this, "Center dot", true)
        .setVisible(() -> this.isProcedural() && !this.type.is("Dot"));
    public final PixelGridSetting grid = new PixelGridSetting(this, "Drawing", GRID_SIZE);
    public final SliderSetting pixelSize = new SliderSetting(this, "Pixel size", 1.0F, 0.5F, 4.0F, 0.5F)
        .setVisible(this::isEditorSettingVisible);
    public final BooleanSetting pixelOutline = new BooleanSetting(this, "Drawing outline", true).setVisible(this::isEditorSettingVisible);
    public final ModeSetting pixelColorMode = new ModeSetting(this, "Color mode", "Theme", "Rainbow", "Custom", "Gradient");
    public final ColorSetting pixelTint = new ColorSetting(this, "Custom color", -1)
        .setVisible(() -> "Custom".equalsIgnoreCase(this.pixelColorMode.getValue()));
    public final ModeSetting gradientMode = new ModeSetting(this, "Gradient mode", "Static", "Animated")
        .setVisible(() -> "Gradient".equalsIgnoreCase(this.pixelColorMode.getValue()));
    public final ColorSetting gradientColor1 = new ColorSetting(this, "Gradient color 1", -65536)
        .setVisible(() -> "Gradient".equalsIgnoreCase(this.pixelColorMode.getValue()));
    public final ColorSetting gradientColor2 = new ColorSetting(this, "Gradient color 2", -16776961)
        .setVisible(() -> "Gradient".equalsIgnoreCase(this.pixelColorMode.getValue()));
    public final SliderSetting gradientSpeed = new SliderSetting(this, "Gradient speed", 1.0F, 0.1F, 4.0F, 0.1F)
        .setVisible(
            () -> "Gradient".equalsIgnoreCase(this.pixelColorMode.getValue()) && "Animated".equalsIgnoreCase(this.gradientMode.getValue())
        );
    public final BooleanSetting targetColorToggle = new BooleanSetting(this, "Hover entity color", true);
    public final ModeSetting targetColorMode = new ModeSetting(this, "Entity color mode", "Theme", "Red", "Rainbow", "Custom", "Gradient")
        .setVisible(this.targetColorToggle::getValue);
    public final ColorSetting targetTint = new ColorSetting(this, "Entity custom color", -65536)
        .setVisible(() -> this.targetColorToggle.getValue() && "Custom".equalsIgnoreCase(this.targetColorMode.getValue()));
    public final ModeSetting targetGradientMode = new ModeSetting(this, "Entity gradient", "Static", "Animated")
        .setVisible(() -> this.targetColorToggle.getValue() && "Gradient".equalsIgnoreCase(this.targetColorMode.getValue()));
    public final ColorSetting targetGradient1 = new ColorSetting(this, "Entity color 1", -65536)
        .setVisible(() -> this.targetColorToggle.getValue() && "Gradient".equalsIgnoreCase(this.targetColorMode.getValue()));
    public final ColorSetting targetGradient2 = new ColorSetting(this, "Entity color 2", -256)
        .setVisible(() -> this.targetColorToggle.getValue() && "Gradient".equalsIgnoreCase(this.targetColorMode.getValue()));
    public final SliderSetting targetGradientSpeed = new SliderSetting(this, "Entity speed", 1.0F, 0.1F, 4.0F, 0.1F)
        .setVisible(
            () -> this.targetColorToggle.getValue()
                && "Gradient".equalsIgnoreCase(this.targetColorMode.getValue())
                && "Animated".equalsIgnoreCase(this.targetGradientMode.getValue())
        );
    public final SliderSetting rainbowSpeed = new SliderSetting(this, "Rainbow speed", 1.0F, 0.1F, 4.0F, 0.1F)
        .setVisible(
            () -> "Rainbow".equalsIgnoreCase(this.pixelColorMode.getValue())
                || this.targetColorToggle.getValue() && "Rainbow".equalsIgnoreCase(this.targetColorMode.getValue())
        );
    public final SliderSetting silaAnim = new SliderSetting(this, "Animation strength on hit", 5.0F, 0.0F, 10.0F, 1.0F)
        .setVisible(this::isEditorSettingVisible);
    public Animation gapAnimation = new Animation();
    private float cooldownSpread = 0.0F;
    private float targetBlend = 0.0F;
    private float spinAngle = 0.0F;
    private long lastFrameNanos = 0L;
    private float inertiaYaw;
    private float inertiaPitch;
    private boolean inertiaInitialized;

    public static CrossHair getInstance() {
        return Instance.get(CrossHair.class);
    }

    public boolean isDrawing() {
        return this.type.is("Custom");
    }

    public boolean isEditorSettingVisible() {
        return this.isDrawing();
    }

    public boolean isProcedural() {
        return !this.type.is("Custom");
    }

    public boolean isClassic() {
        return this.type.is("Classic");
    }

    public boolean isCircle() {
        return this.type.is("Circle & Inertia");
    }

    public boolean isSpinning() {
        return this.type.is("Thunder Shuriken") || this.type.is("Spinning Cross");
    }

    public boolean hasGap() {
        return this.type.is("Classic") || this.type.is("Thunder Shuriken") || this.type.is("Spinning Cross") || this.type.is("Hitmarker");
    }

    public boolean hasSize() {
        return !this.type.is("Custom");
    }

    public boolean isDynamicCapable() {
        return this.type.is("Classic")
            || this.type.is("Thunder Shuriken")
            || this.type.is("Spinning Cross")
            || this.type.is("Dynamic Brackets");
    }

    public float expandFor(float f) {
        return this.silaAnim.getValue() * f;
    }

    private float frameSeconds() {
        long nanoTime = System.nanoTime();
        if (this.lastFrameNanos == 0L) {
            this.lastFrameNanos = nanoTime;
            return 0.016F;
        } else {
            float f = (float)(nanoTime - this.lastFrameNanos) / 1.0E9F;
            this.lastFrameNanos = nanoTime;
            return Math.clamp(f, 0.001F, 0.1F);
        }
    }

    private void updateAnimation(float f, float baseTime) {
        float f2 = this.dynamicGap.getValue() && mc.player != null ? 1.0F - mc.player.getAttackCooldownProgress(baseTime) : 0.0F;
        this.cooldownSpread = this.cooldownSpread + (f2 - this.cooldownSpread) * (1.0F - (float)Math.exp(-18.0F * f));
        boolean flag2 = this.targetColorToggle.getValue() && mc.crosshairTarget != null && mc.crosshairTarget.getType() == Type.ENTITY;
        this.targetBlend = this.targetBlend + ((flag2 ? 1.0F : 0.0F) - this.targetBlend) * (1.0F - (float)Math.exp(-14.0F * f));
        float f3 = this.spinSpeed.getValue() * (this.type.is("Spinning Cross") ? 0.75F : 1.0F) * (1.0F + this.cooldownSpread * 1.5F);
        this.spinAngle = (this.spinAngle + f * f3 * (float) Math.PI * 2.0F) % (float) (Math.PI * 2);
    }

    public void renderCrosshair(DrawContext context, float baseTime) {
        if (mc.player != null && mc.world != null) {
            if (mc.options.getPerspective().isFirstPerson()) {
                float f2 = context.getScaledWindowWidth() / 2.0F;
                float f3 = context.getScaledWindowHeight() / 2.0F;
                float frameSeconds = this.frameSeconds();
                this.updateAnimation(frameSeconds, baseTime);
                switch (this.type.getValue()) {
                    case "Classic" -> this.drawClassic(context, f2, f3);
                    case "Spinning Cross" -> this.drawSpinningCross(context, f2, f3);
                    case "Dot" -> this.drawDotCrosshair(context, f2, f3);
                    case "Hitmarker" -> this.drawHitmarker(context, f2, f3);
                    case "Circle & Inertia" -> this.drawCircleInertia(context, f2, f3, frameSeconds, baseTime);
                    case "Dynamic Brackets" -> this.drawDynamicBrackets(context, f2, f3);
                    case "Thunder Shuriken" -> this.drawShuriken(context, f2, f3);
                    case "Custom" -> this.drawCustom(context, f2, f3);
                }
            }
        }
    }

    private void drawClassic(DrawContext context, float f, float f2) {
        float f3 = this.dynamicGap.getValue() ? this.cooldownSpread * this.cooldownStrength.getValue() : 0.0F;
        float f4 = this.crosshairGap.getValue() + f3;
        float f5 = Math.max(2.0F, this.crosshairSize.getValue());
        float f6 = Math.max(1.0F, this.crosshairThick.getValue());
        float f7 = f6 / 2.0F;
        int resolveColor = this.resolveColor();
        boolean crosshairOutline = this.crosshairOutline.getValue();
        if (!this.tShape.getValue()) {
            this.drawBarWithOutline(context, f - f7, f2 - f4 - f5, f6, f5, resolveColor, crosshairOutline);
        }

        this.drawBarWithOutline(context, f - f7, f2 + f4, f6, f5, resolveColor, crosshairOutline);
        this.drawBarWithOutline(context, f - f4 - f5, f2 - f7, f5, f6, resolveColor, crosshairOutline);
        this.drawBarWithOutline(context, f + f4, f2 - f7, f5, f6, resolveColor, crosshairOutline);
        if (this.drawCenterDot.getValue()) {
            this.drawDot(context, f, f2, Math.max(1.5F, f6), resolveColor, crosshairOutline);
        }
    }

    private void drawCircleInertia(DrawContext context, float f, float f2, float f3, float tickProgress) {
        ClientPlayerEntity player = mc.player;
        float f4 = f;
        float f5 = f2;
        if (this.inertia.getValue() && player != null) {
            float yaw = player.getYaw();
            float pitch = player.getPitch();
            if (!this.inertiaInitialized) {
                this.inertiaYaw = yaw;
                this.inertiaPitch = pitch;
                this.inertiaInitialized = true;
            }

            f4 = f + (yaw - this.inertiaYaw) * 0.5F;
            f5 = f2 + (pitch - this.inertiaPitch) * 0.5F;
            float f6 = 50.0F;
            f4 = Math.clamp(f4, f6, context.getScaledWindowWidth() - f6);
            f5 = Math.clamp(f5, f6, context.getScaledWindowHeight() - f6);
            float f7 = 1.0F - (float)Math.exp(-f3 * 3.6F);
            this.inertiaYaw = this.inertiaYaw + (yaw - this.inertiaYaw) * f7;
            this.inertiaPitch = this.inertiaPitch + (pitch - this.inertiaPitch) * f7;
        } else {
            this.inertiaInitialized = false;
        }

        float f8 = player != null ? player.getHandSwingProgress(tickProgress) : 0.0F;
        if (f8 > 0.5F) {
            f8 = 1.0F - f8;
        }

        float f9 = Math.max(0.0F, 1.0F - f8 * 2.0F);
        float f10 = Math.max(3.0F, this.crosshairSize.getValue());
        float f11 = Math.max(1.0F, this.crosshairThick.getValue());
        int resolveColor = this.resolveColor();
        this.drawRing(context, f4, f5, f10, f11 + (this.crosshairOutline.getValue() ? 1.5F : 0.0F), -939524096, 1.0F);
        this.drawRing(context, f4, f5, f10, f11, resolveColor, f9);
        if (this.drawCenterDot.getValue()) {
            this.drawDot(context, f4, f5, Math.max(1.2F, f11 * 0.8F), resolveColor, this.crosshairOutline.getValue());
        }
    }

    private void drawShuriken(DrawContext context, float f, float f2) {
        float spinAngle = this.spinAngle;
        float f4 = Math.max(4.0F, this.crosshairSize.getValue());
        float f5 = Math.max(1.0F, this.crosshairThick.getValue());
        float f6 = this.crosshairGap.getValue() + (this.dynamicGap.getValue() ? this.cooldownSpread * 4.0F : 0.0F);
        int resolveColor = this.resolveColor();
        boolean crosshairOutline = this.crosshairOutline.getValue();

        for (int i = 0; i < 4; i++) {
            float f7 = spinAngle + i * (float) (Math.PI / 2);
            this.drawRotatedBarWithOutline(context, f, f2, f7, f6, f4, f5, resolveColor, crosshairOutline);
            float f8 = f + (f6 + f4) * (float)Math.cos(f7);
            float f9 = f2 + (f6 + f4) * (float)Math.sin(f7);
            float f10 = f7 + (float) (Math.PI / 2);
            float f11 = f4 * 0.5F;
            this.drawRotatedBarWithOutline(context, f8, f9, f10, 0.0F, f11, f5, resolveColor, crosshairOutline);
        }

        if (this.drawCenterDot.getValue()) {
            this.drawDot(context, f, f2, Math.max(1.5F, f5), resolveColor, crosshairOutline);
        }
    }

    private void drawSpinningCross(DrawContext context, float f, float f2) {
        float spinAngle = this.spinAngle;
        float f4 = Math.max(3.0F, this.crosshairSize.getValue());
        float f5 = Math.max(1.0F, this.crosshairThick.getValue());
        float f6 = this.crosshairGap.getValue() + (this.dynamicGap.getValue() ? this.cooldownSpread * 5.0F : 0.0F);
        int resolveColor = this.resolveColor();
        boolean crosshairOutline = this.crosshairOutline.getValue();

        for (int i = 0; i < 4; i++) {
            float f7 = spinAngle + i * (float) (Math.PI / 2);
            this.drawRotatedBarWithOutline(context, f, f2, f7, f6, f4, f5, resolveColor, crosshairOutline);
        }

        if (this.drawCenterDot.getValue()) {
            this.drawDot(context, f, f2, Math.max(1.5F, f5), resolveColor, crosshairOutline);
        }
    }

    private void drawDynamicBrackets(DrawContext context, float f, float f2) {
        ClientPlayerEntity player = mc.player;
        float f3 = player != null ? (float)player.getVelocity().horizontalLength() : 0.0F;
        float f4 = this.dynamicGap.getValue() ? this.cooldownSpread * 8.0F + Math.min(6.0F, f3 * 18.0F) : 0.0F;
        float f5 = Math.max(4.0F, this.crosshairSize.getValue()) + f4;
        float f6 = Math.max(3.0F, this.crosshairSize.getValue() * 0.65F);
        float f7 = Math.max(1.0F, this.crosshairThick.getValue());
        int resolveColor = this.resolveColor();
        boolean crosshairOutline = this.crosshairOutline.getValue();
        this.drawBracket(context, f - f5, f2 - f5, f6, f7, 1, 1, resolveColor, crosshairOutline);
        this.drawBracket(context, f + f5, f2 - f5, f6, f7, -1, 1, resolveColor, crosshairOutline);
        this.drawBracket(context, f - f5, f2 + f5, f6, f7, 1, -1, resolveColor, crosshairOutline);
        this.drawBracket(context, f + f5, f2 + f5, f6, f7, -1, -1, resolveColor, crosshairOutline);
        if (this.drawCenterDot.getValue()) {
            this.drawDot(context, f, f2, Math.max(1.2F, f7), resolveColor, crosshairOutline);
        }
    }

    private void drawBracket(DrawContext context, float f, float f2, float f3, float f4, int i, int i2, int i3, boolean flag2) {
        float f5 = i > 0 ? f : f - f3;
        float f6 = i2 > 0 ? f2 : f2 - f4;
        float f7 = i > 0 ? f : f - f4;
        float f8 = i2 > 0 ? f2 : f2 - f3;
        if (flag2) {
            float f9 = 0.75F;
            this.drawRect(context, f5 - f9, f6 - f9, f3 + f9 * 2.0F, f4 + f9 * 2.0F, -301989888);
            this.drawRect(context, f7 - f9, f8 - f9, f4 + f9 * 2.0F, f3 + f9 * 2.0F, -301989888);
        }

        this.drawRect(context, f5, f6, f3, f4, i3);
        this.drawRect(context, f7, f8, f4, f3, i3);
    }

    private void drawHitmarker(DrawContext context, float f, float f2) {
        float f3 = Math.max(3.0F, this.crosshairSize.getValue());
        float f4 = Math.max(1.0F, this.crosshairThick.getValue());
        float crosshairGap = this.crosshairGap.getValue();
        int resolveColor = this.resolveColor();
        boolean crosshairOutline = this.crosshairOutline.getValue();
        long l = System.currentTimeMillis() - TargetTracker.lastAttackMillis();
        float f6 = l < 320L ? 1.0F - (float)l / 320.0F : 0.0F;
        int i = f6 > 0.01F ? ColorUtil.interpolateColor(resolveColor, -52429, f6) : resolveColor;

        for (int j = 0; j < 4; j++) {
            float radians = (float)Math.toRadians(45 + 90 * j);
            this.drawRotatedBarWithOutline(context, f, f2, radians, crosshairGap, f3, f4, i, crosshairOutline);
        }

        if (this.drawCenterDot.getValue()) {
            this.drawDot(context, f, f2, Math.max(1.5F, f4), resolveColor, crosshairOutline);
        }
    }

    private void drawDotCrosshair(DrawContext context, float f, float f2) {
        float f3 = Math.max(1.5F, this.crosshairSize.getValue() * 0.4F);
        int resolveColor = this.resolveColor();
        this.drawDot(context, f, f2, f3, resolveColor, this.crosshairOutline.getValue());
    }

    private void drawCustom(DrawContext context, float f, float f2) {
        this.gapAnimation.update();
        float f3 = mc.player != null ? 1.0F - mc.player.getAttackCooldownProgress(0.0F) : 0.0F;
        this.gapAnimation.animate(f3, 0.001F);
        this.drawPixelCrosshair(context, f, f2, this.expandFor(this.gapAnimation.get()), 1.0F);
    }

    public void drawRect(DrawContext context, float f, float f2, float f3, float f4, int i) {
        if (!(f3 <= 0.0F) && !(f4 <= 0.0F)) {
            float scaleFactor = mc.getWindow().getScaleFactor();
            float f5 = Math.round(f * scaleFactor) / scaleFactor;
            float f6 = Math.round(f2 * scaleFactor) / scaleFactor;
            float f7 = Math.max(1.0F, Math.round((f + f3) * scaleFactor) - f5 * scaleFactor) / scaleFactor;
            float f8 = Math.max(1.0F, Math.round((f2 + f4) * scaleFactor) - f6 * scaleFactor) / scaleFactor;
            ShapeBatch.fill(context, f5, f6, f7, f8, Corners.NONE, i, i, i, i, 1.0F);
        }
    }

    public void drawBarWithOutline(DrawContext context, float f, float f2, float f3, float f4, int i, boolean flag2) {
        if (flag2) {
            float f5 = 0.75F;
            this.drawRect(context, f - f5, f2 - f5, f3 + f5 * 2.0F, f4 + f5 * 2.0F, -301989888);
        }

        this.drawRect(context, f, f2, f3, f4, i);
    }

    public void drawRotatedBar(DrawContext context, float f, float f2, float f3, float f4, float f5, float f6, int i) {
        if (!(f5 <= 0.0F) && !(f6 <= 0.0F)) {
            Matrix3x2fStack matrices = context.getMatrices();
            matrices.pushMatrix();
            matrices.translate(f, f2);
            matrices.rotate(f3);
            ShapeBatch.fill(context, f4, -f6 / 2.0F, f5, f6, Corners.NONE, i, i, i, i, 1.0F);
            matrices.popMatrix();
        }
    }

    public void drawRotatedBarWithOutline(
        DrawContext context, float f, float f2, float f3, float f4, float f5, float f6, int i, boolean flag2
    ) {
        if (flag2) {
            float f7 = 0.75F;
            this.drawRotatedBar(context, f, f2, f3, f4 - f7, f5 + f7 * 2.0F, f6 + f7 * 2.0F, -301989888);
        }

        this.drawRotatedBar(context, f, f2, f3, f4, f5, f6, i);
    }

    public void drawDot(DrawContext context, float f, float f2, float f3, int i, boolean flag2) {
        float f4 = f3 / 2.0F;
        if (flag2) {
            float f5 = 0.75F;
            this.drawRect(context, f - f4 - f5, f2 - f4 - f5, f3 + f5 * 2.0F, f3 + f5 * 2.0F, -301989888);
        }

        this.drawRect(context, f - f4, f2 - f4, f3, f3, i);
    }

    private void drawRing(DrawContext context, float f, float f2, float f3, float f4, int i, float f5) {
        if (f5 >= 0.999F) {
            float f6 = f3 + f4 / 2.0F;
            ShapeBatch.border(context, f - f6, f2 - f6, f6 * 2.0F, f6 * 2.0F, Corners.round(f6), f4, i, 1.0F);
        } else {
            int i2 = Math.max(32, (int)Math.ceil(f3 * 3.5F));
            int i3 = (int)Math.ceil(i2 * f5);
            double d = -Math.PI / 2;
            Matrix3x2fStack matrices = context.getMatrices();

            for (int j = 0; j < i3; j++) {
                double d2 = d + (Math.PI * 2) * f5 * j / i3;
                double d3 = d + (Math.PI * 2) * f5 * (j + 1) / i3;
                float f7 = f + (float)Math.cos(d2) * f3;
                float f8 = f2 + (float)Math.sin(d2) * f3;
                float f9 = f + (float)Math.cos(d3) * f3;
                float f10 = f2 + (float)Math.sin(d3) * f3;
                float f11 = f9 - f7;
                float f12 = f10 - f8;
                float f13 = (float)Math.sqrt(f11 * f11 + f12 * f12);
                float f14 = 0.25F;
                matrices.pushMatrix();
                matrices.translate(f7, f8);
                matrices.rotate((float)Math.atan2(f12, f11));
                ShapeBatch.fill(context, -f14, -f4 * 0.5F, f13 + f14 * 2.0F, f4, Corners.NONE, i, i, i, i, 1.0F);
                matrices.popMatrix();
            }
        }
    }

    public void drawPixelCrosshair(DrawContext context, float f, float f2, float f3, float f4) {
        if (!(f4 <= 0.01F)) {
            float f5 = Math.max(0.5F, this.pixelSize.getValue());
            int center = this.grid.center();
            if (this.pixelOutline.getValue()) {
                int color = ColorUtil.getColor(0, f4 * 0.85F);
                this.forEachPixel(
                    f,
                    f2,
                    f5,
                    center,
                    f3,
                    (f6, f7, i, i2) -> this.drawRect(context, f6 - 0.5F, f7 - 0.5F, f5 + 1.0F, f5 + 1.0F, color)
                );
            }

            this.forEachPixel(f, f2, f5, center, f3, (f8, f9, i3, i4) -> {
                int pixelColor = this.resolvePixelColor(i3, i4, f4);
                this.drawRect(context, f8, f9, f5, f5, pixelColor);
            });
        }
    }

    private void forEachPixel(float f, float f2, float f3, int i, float f4, PixelConsumer acceptFunction) {
        for (int j = 0; j < this.grid.size; j++) {
            for (int k = 0; k < this.grid.size; k++) {
                if (this.grid.get(k, j)) {
                    int i2 = k - i;
                    int i3 = j - i;
                    float f5 = f + i2 * f3 + Math.signum((float)i2) * f4 - f3 / 2.0F;
                    float f6 = f2 + i3 * f3 + Math.signum((float)i3) * f4 - f3 / 2.0F;
                    acceptFunction.accept(f5, f6, k, j);
                }
            }
        }
    }

    public int resolveColor() {
        return this.resolvePixelColor(1.0F);
    }

    public int resolvePixelColor(int i, int i2, float f) {
        int i3 = this.pixelColor(false, i, i2);
        if (this.targetColorToggle.getValue() && this.targetBlend > 0.01F) {
            i3 = ColorUtil.interpolateColor(i3, this.pixelColor(true, i, i2), this.targetBlend);
        }

        return ColorUtil.replAlpha(i3, f);
    }

    private int pixelColor(boolean flag2, int i, int i2) {
        switch (flag2 ? this.targetColorMode.getValue() : this.pixelColorMode.getValue()) {
            case "Rainbow" -> {
                return ColorUtil.getGlobalRainbow(this.rainbowSpeed.getValue());
            }
            case "Red" -> {
                return -52429;
            }
            case "Gradient" -> {
                float f = (float)(i + i2) / Math.max(1, this.grid.size * 2 - 2);
                String text2 = flag2 ? this.targetGradientMode.getValue() : this.gradientMode.getValue();
                float f2;
                if ("Animated".equalsIgnoreCase(text2)) {
                    double doubleValue = (flag2 ? this.targetGradientSpeed : this.gradientSpeed).getValue().doubleValue();
                    double d = System.currentTimeMillis() * doubleValue / 1000.0;
                    f2 = (float)((Math.sin((f + d) * Math.PI * 2.0) + 1.0) / 2.0);
                } else {
                    f2 = f;
                }

                int i3 = flag2 ? this.targetGradient1.getValue() : this.gradientColor1.getValue();
                int i4 = flag2 ? this.targetGradient2.getValue() : this.gradientColor2.getValue();
                return ColorUtil.interpolateColor(i3, i4, f2);
            }
            case "Custom" -> {
                return flag2 ? this.targetTint.getValue() : this.pixelTint.getValue();
            }
        }

        return ColorUtil.getClientColor1(1);
    }

    public int resolvePixelColor(float f) {
        return this.resolvePixelColor(this.grid.center(), this.grid.center(), f);
    }

    @FunctionalInterface
    @Environment(EnvType.CLIENT)
    private interface PixelConsumer {
        void accept(float f, float f2, int i, int i2);
    }
}
