package zelesta.topka.features.module.impl.combat;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.item.ItemStack;
import net.minecraft.text.Text;
import net.minecraft.util.math.MathHelper;
import org.joml.Matrix3x2fStack;
import zelesta.topka.other.utils.animation.Easings;
import zelesta.topka.other.utils.animation.satoshi.Animation;
import zelesta.topka.other.utils.animation.satoshi.Direction;
import zelesta.topka.other.utils.animation.satoshi.EaseAnimation;
import zelesta.topka.other.utils.annotation.IMinecraft;
import zelesta.topka.other.utils.render.ItemRender;
import zelesta.topka.other.utils.render.font.Fonts;

@Environment(EnvType.CLIENT)
public class SwapWheelScreen extends Screen {
    private final AutoSwap autoSwap;
    public float OUTER_R = 100.0F;
    public float INNER_R = 60.0F;
    public float MID_R = (this.OUTER_R + this.INNER_R) / 2.0F;
    public double GAP = Math.toRadians(1.0);
    public double STEP = Math.toRadians(0.5);
    private static final double[] SECTOR_ANGLES = new double[]{-Math.PI / 2, Math.PI / 6, Math.PI * 5.0 / 6.0};
    public static Animation alpha = new EaseAnimation(250, 1.0);
    private float uiScale = 1.0F;
    private boolean closeRequested = false;
    private int hoveredSlot = -1;
    private long openTime;
    private boolean selecting;
    private boolean closing;
    private int selectedSector = -1;
    private Runnable selectionAction;
    private Runnable closeAction;
    private final zelesta.topka.other.utils.animation.Animation openAnimation = new zelesta.topka.other.utils.animation.Animation();
    private final float[] hoverProgresses = new float[3];
    private final float[] selectProgresses = new float[3];

    public SwapWheelScreen(AutoSwap autoSwap) {
        super(Text.literal("Auto Swap"));
        this.autoSwap = autoSwap;
    }

    @Override
    protected void init() {
        this.closeRequested = false;
        this.openTime = System.currentTimeMillis();
        this.selecting = false;
        this.closing = false;
        this.selectedSector = -1;
        this.selectionAction = null;
        this.closeAction = null;
        this.openAnimation.set(0.0);

        for (int i = 0; i < 3; i++) {
            this.hoverProgresses[i] = 0.0F;
            this.selectProgresses[i] = 0.0F;
        }

        alpha.setDuration(300);
        alpha.reset();
        alpha.setDirection(Direction.FORWARDS);
    }

    private float getCenterX() {
        return this.width / 2.0F;
    }

    private float getCenterY() {
        return this.height / 2.0F;
    }

    public int getHoveredSlot() {
        return this.hoveredSlot;
    }

    public boolean isSelectionAnimating() {
        return this.selecting || this.closing || this.closeRequested;
    }

    public void startSelectionAnimation(int selectedSector, Runnable selectionAction) {
        if (!this.selecting && !this.closing && !this.closeRequested) {
            this.selecting = true;
            this.selectedSector = selectedSector;
            this.selectionAction = selectionAction;
            this.closeAction = selectionAction;
            this.openAnimation.set(0.0);
            this.openAnimation.animate(1.0, 0.55, Easings.SINE_OUT);
        }
    }

    public void startCloseAnimation(Runnable closeAction) {
        if (!this.closing && !this.closeRequested) {
            this.closeAction = closeAction;
            this.closing = true;
            alpha.setDuration(700);
            alpha.setDirection(Direction.BACKWARDS);
        }
    }

    private int sectorAtAngle(double d) {
        double d2 = (Math.PI / 3) - this.GAP;

        for (int i = 0; i < 3; i++) {
            double d3 = d - SECTOR_ANGLES[i];

            while (d3 > Math.PI) {
                d3 -= Math.PI * 2;
            }

            while (d3 < -Math.PI) {
                d3 += Math.PI * 2;
            }

            if (Math.abs(d3) <= d2) {
                return i;
            }
        }

        return -1;
    }

    private int sectorAt(double d, double d2) {
        double d3 = d - this.getCenterX();
        double d4 = d2 - this.getCenterY();
        return Math.hypot(d3, d4) < 12.0F * this.uiScale ? -1 : this.sectorAtAngle(Math.atan2(d4, d3));
    }

    private boolean isInOffhand(int i) {
        if (IMinecraft.mc.player == null) {
            return false;
        } else {
            ItemStack stack = this.autoSwap.tripleSlotItems[i];
            if (stack != null && !stack.isEmpty()) {
                ItemStack offHandStack = IMinecraft.mc.player.getOffHandStack();
                return !offHandStack.isEmpty() && offHandStack.getItem() == stack.getItem();
            } else {
                return false;
            }
        }
    }

    private static int argb(int i, int i2, int i3, float f) {
        return Math.round(clamp(f, 0.0F, 1.0F) * 255.0F) << 24 | i << 16 | i2 << 8 | i3;
    }

    private static float clamp(float f, float f2, float f3) {
        return Math.max(f2, Math.min(f3, f));
    }

    private static float easeOutCubic(float f) {
        f = clamp(f, 0.0F, 1.0F);
        return 1.0F - (float)Math.pow(1.0F - f, 3.0);
    }

    private float getOpenProgress(int i) {
        if (!this.autoSwap.isTripleAnimationsEnabled()) {
            return 1.0F;
        } else {
            float f = (float)(System.currentTimeMillis() - this.openTime - i * 85L) / 520.0F;
            return easeOutCubic(f);
        }
    }

    private static float approach(float f, float f2, float f3) {
        return Math.abs(f - f2) < 0.001F ? f2 : f + (f2 - f) * f3;
    }

    private void drawArc(DrawContext context, float f, float f2, float f3, float f4, double d, double d2, int color) {
        Matrix3x2fStack matrices = context.getMatrices();
        double d3 = d2 - d;
        int i = Math.max(1, (int)Math.ceil(d3 / this.STEP));
        double d4 = d3 / i;
        int i2 = Math.max(1, (int)(f4 * Math.sin(d4 / 2.0) + 1.5));

        for (int j = 0; j < i; j++) {
            double d5 = d + (j + 0.5) * d4;
            matrices.pushMatrix();
            matrices.translate(f, f2);
            matrices.rotate((float)d5);
            context.fill((int)f3, -i2, (int)f4 + 1, i2 + 1, color);
            matrices.popMatrix();
        }
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float deltaTicks) {
        this.uiScale = 2.0F / IMinecraft.mc.getWindow().getScaleFactor();
        this.hoveredSlot = this.sectorAt(mouseX, mouseY);
        if ((this.closeRequested || this.closing) && alpha.isDone()) {
            Runnable closeAction = this.closeAction;
            this.closeAction = null;
            this.closeRequested = false;
            this.closing = false;
            IMinecraft.mc.setScreen(null);
            if (closeAction != null) {
                closeAction.run();
            }
        } else {
            float output = alpha.getOutput();
            float centerX = this.getCenterX();
            float centerY = this.getCenterY();
            boolean tripleAnimationsEnabled = this.autoSwap.isTripleAnimationsEnabled();
            if (this.selecting) {
                this.openAnimation.update();
                if (this.openAnimation.isFinished()) {
                    this.selecting = false;
                    this.selectionAction = null;
                    this.closing = true;
                    alpha.setDuration(700);
                    alpha.setDirection(Direction.BACKWARDS);
                }
            }

            float f3 = !this.selecting && !this.closing ? 0.0F : MathHelper.clamp(this.openAnimation.get(), 0.0F, 1.0F);

            for (int i = 0; i < 3; i++) {
                boolean flag4 = this.hoveredSlot == i && !this.closing && !this.closeRequested;
                boolean flag5 = (this.selecting || this.closing) && this.selectedSector == i;
                this.hoverProgresses[i] = approach(this.hoverProgresses[i], flag4 ? 1.0F : 0.0F, 0.08F);
                this.selectProgresses[i] = approach(this.selectProgresses[i], flag5 ? 1.0F : 0.0F, 0.08F);
            }

            for (int j = 0; j < 3; j++) {
                int hoveredSlot = j;
                if (this.hoveredSlot >= 0) {
                    if (j == 2) {
                        hoveredSlot = this.hoveredSlot;
                    } else {
                        int i3 = 0;

                        for (int k = 0; k < 3; k++) {
                            if (k != this.hoveredSlot) {
                                if (i3 == j) {
                                    hoveredSlot = k;
                                    break;
                                }

                                i3++;
                            }
                        }
                    }
                }

                double d = (Math.PI / 3) - this.GAP;
                double d2 = SECTOR_ANGLES[hoveredSlot] - d;
                double d3 = SECTOR_ANGLES[hoveredSlot] + d;
                boolean isInOffhand = this.isInOffhand(hoveredSlot);
                boolean flag7 = (this.selecting || this.closing) && this.selectedSector != hoveredSlot;
                float openProgress = this.getOpenProgress(hoveredSlot);
                float f5 = tripleAnimationsEnabled ? this.hoverProgresses[hoveredSlot] : (this.hoveredSlot == hoveredSlot ? 1.0F : 0.0F);
                float f6 = tripleAnimationsEnabled ? this.selectProgresses[hoveredSlot] : 0.0F;
                float f7 = flag7 ? 1.0F - 0.82F * f3 : 1.0F;
                float f8 = output * openProgress * f7;
                float f9 = tripleAnimationsEnabled ? 0.42F + openProgress * 0.58F : 1.0F;
                float f10 = (this.INNER_R * f9 - f5 * 3.0F - f6 * 5.0F) * this.uiScale;
                float f11 = (this.OUTER_R * f9 + f5 * 5.0F + f6 * 8.0F) * this.uiScale;
                float f12 = (f10 + f11) / 2.0F;
                float f13 = ((tripleAnimationsEnabled ? (1.0F - openProgress) * -16.0F : 0.0F) + f5 * 3.0F + f6 * 5.0F) * this.uiScale;
                float f14 = centerX + (float)(Math.cos(SECTOR_ANGLES[hoveredSlot]) * f13);
                float f15 = centerY + (float)(Math.sin(SECTOR_ANGLES[hoveredSlot]) * f13);
                float f16 = isInOffhand ? 210.0F : 150.0F;
                float f17 = isInOffhand ? 50.0F : 150.0F;
                float f18 = isInOffhand ? 40.0F : 150.0F;
                float f19 = isInOffhand ? 0.55F : 0.2F;
                float f20 = 210.0F;
                float f21 = 195.0F;
                float f22 = 125.0F;
                float f23 = 0.38F;
                float f24 = 238.0F;
                float f25 = 210.0F;
                float f26 = 85.0F;
                float f27 = 0.48F;
                float f28 = f16 + (f20 - f16) * f5;
                float f29 = f17 + (f21 - f17) * f5;
                float f30 = f18 + (f22 - f18) * f5;
                float f31 = f19 + (f23 - f19) * f5;
                f28 += (f24 - f28) * f6;
                f29 += (f25 - f29) * f6;
                f30 += (f26 - f30) * f6;
                f31 += (f27 - f31) * f6;
                int color = argb(Math.round(f28), Math.round(f29), Math.round(f30), f31 * f8);
                this.drawArc(context, f14, f15, f10, f11, d2, d3, color);
                ItemStack stack = this.autoSwap.tripleSlotItems[hoveredSlot];
                if (stack != null && !stack.isEmpty()) {
                    float f32 = f14 + (float)(f12 * Math.cos(SECTOR_ANGLES[hoveredSlot]));
                    float f33 = f15 + (float)(f12 * Math.sin(SECTOR_ANGLES[hoveredSlot]));
                    float f34 = (0.82F + f5 * 0.08F + f6 * 0.12F) * openProgress;
                    ItemRender.drawItemCenteredWithContext(context, stack, f32, f33, f34, f8);
                }
            }

            String text;
            if (this.hoveredSlot >= 0) {
                ItemStack stack2 = this.autoSwap.tripleSlotItems[this.hoveredSlot];
                if (stack2 != null && !stack2.isEmpty()) {
                    text = stack2.getName().getString() + "  release to swap  |  RMB to change";
                } else {
                    text = "Empty  |  RMB to assign an item";
                }
            } else {
                text = "Move the mouse in the desired direction  |  RMB to assign";
            }

            Fonts.sf_regular
                .drawCentered(
                    text, centerX / this.uiScale, centerY / this.uiScale + this.OUTER_R + 16.0F, 8.5F, argb(255, 255, 255, 0.55F * output)
                );
            super.render(context, mouseX, mouseY, deltaTicks);
        }
    }

    @Override
    public void renderBackground(DrawContext context, int mouseX, int mouseY, float deltaTicks) {
    }

    @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        if (click.button() == 1) {
            int tripleSlotIndex = this.sectorAt(click.x(), click.y());
            if (tripleSlotIndex >= 0) {
                IMinecraft.mc.setScreen(new SwapItemScreen(this.autoSwap, tripleSlotIndex, this));
                return true;
            }
        }

        return super.mouseClicked(click, doubled);
    }

    @Override
    public boolean shouldCloseOnEsc() {
        if (!this.closeRequested) {
            alpha.setDuration(700);
            alpha.setDirection(Direction.BACKWARDS);
            this.closeRequested = true;
        }

        return false;
    }

    @Override
    public boolean shouldPause() {
        return false;
    }
}
