package zelesta.hud.hud;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.Map;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.hud.InGameHud;
import net.minecraft.entity.effect.StatusEffect;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.ColorHelper;
import org.joml.Matrix3x2fStack;
import org.joml.Vector3f;
import zelesta.hud.animation.Spring;
import zelesta.hud.render.ImageBatch;
import zelesta.hud.render.Renderer2D;
import zelesta.hud.render.ShapeBatch;
import zelesta.hud.render.Theme;
import zelesta.hud.render.font.FontWeight;
import zelesta.hud.render.font.Fonts;
import zelesta.hud.render.font.SdfFont;
import zelesta.hud.render.gpu.GuiDraws;
import zelesta.hud.render.gpu.HudItemBlit;
import zelesta.hud.render.style.Corners;
import zelesta.hud.render.style.GlassStyle;
import zelesta.hud.render.style.Paint;
import zelesta.hud.util.ArgbUtil;
import zelesta.topka.other.screen.clickgui.GuiGlass;
import zelesta.topka.other.utils.render.MirageGlassPipeline;
import zelesta.topka.other.utils.render.SceneSnapshot;
import zelesta.topka.other.utils.render.TintGlassPipeline;
import zelesta.topka.other.utils.render.ViewportScale;

@Environment(EnvType.CLIENT)
public final class HudContext {
    private static final float DEFAULT_ROUNDNESS = 0.45F;
    private static final float TEXT_SHADOW_OFFSET = 0.6F;
    public static final float FONT_SCALE = 0.945F;
    public static final float ITEM_SIZE = 16.0F;
    public static final float EFFECT_SIZE = 18.0F;
    public static final float SLOT_ICON_SIZE = 14.0F;
    public final MinecraftClient mc = MinecraftClient.getInstance();
    public DrawContext penalizedPathLength;
    public boolean preview;
    public float partialTick;
    public float getAlpha = 1.0F;
    private float guiScale = 1.0F;
    public SdfFont regular;
    public SdfFont medium;
    public SdfFont semibold;
    public SdfFont bold;
    public SdfFont sigil;
    public SdfFont displayBold;
    public SdfFont textures;
    public GlassStyle glass;
    public int getName;
    public int secondary;
    private HudElement element;
    private final Deque<Boolean> clipStack = new ArrayDeque<>();
    private static final float SETTLED_DISTANCE = 0.02F;
    private static final double SETTLED_VELOCITY = 0.05;
    private final Map<String, Map<String, AnimationState>> animationsByElement = new HashMap<>();
    private Map<String, AnimationState> animations;
    private final Map<String, long[]> seenFramesByElement = new HashMap<>();
    private long frameIndex;

    boolean beginPhase(DrawContext penalizedPathLength, float partialTick, boolean preview) {
        this.penalizedPathLength = penalizedPathLength;
        this.partialTick = partialTick;
        this.preview = preview;
        this.guiScale = this.mc.getWindow().getScaleFactor();
        this.frameIndex++;
        SceneSnapshot.markNewFrame();
        this.regular = Fonts.get(FontWeight.MEDIUM);
        this.medium = Fonts.get(FontWeight.MEDIUM);
        this.semibold = Fonts.get(FontWeight.SEMIBOLD);
        this.bold = Fonts.get(FontWeight.BOLD);
        this.sigil = Fonts.get(FontWeight.DISPLAY);
        this.displayBold = Fonts.get(FontWeight.DISPLAY_BOLD);
        this.textures = Fonts.textures();
        this.glass = Theme.glass();
        return this.regular != null
            && this.medium != null
            && this.semibold != null
            && this.bold != null
            && this.sigil != null
            && this.displayBold != null;
    }

    void element(HudElement element2, float getAlpha) {
        this.element = element2;
        this.getAlpha = getAlpha;
        this.animations = this.animationsByElement.computeIfAbsent(element2.id(), text -> new HashMap<>());
        long[] ifAbsent = this.seenFramesByElement.computeIfAbsent(element2.id(), text2 -> new long[]{-1L, -1L});
        if (ifAbsent[0] != this.frameIndex) {
            ifAbsent[1] = ifAbsent[0];
            ifAbsent[0] = this.frameIndex;
        }

        boolean flag = element2.background() == HudElement.Background.GLASS && ZelestaHud.isLiquidGlass();

        this.getName = switch (element2.background()) {
            case GLASS -> flag ? ZelestaHud.txtColor() : this.glass.getName;
            case SOLID -> luminance(element2.backgroundColor()) > 0.55F ? -14935010 : -1;
            case NONE -> -1;
        };
        this.secondary = ArgbUtil.fade(this.getName, flag ? 0.88F : 0.62F);
    }

    public HudElement element() {
        return this.element;
    }

    public boolean alignRight() {
        return this.element.anchor().fx() == 1.0F;
    }

    public boolean alignCenter() {
        return this.element.anchor().fx() == 0.5F;
    }

    public boolean alignBottom() {
        return this.element.anchor().fy() == 1.0F;
    }

    public int accent() {
        return Theme.accent();
    }

    public Corners corners(float f, float f2) {
        return Corners.round(this.cornerRadius(f, f2));
    }

    private float cornerRadius(float f, float f2) {
        float f3 = Math.min(f, f2);
        float f4 = Math.min(8.0F, f3 * 8.0F / 20.0F);
        float f5 = this.element != null ? this.element.roundness() : 0.45F;
        return f5 <= 0.45F ? f4 * f5 / 0.45F : f4 + (f3 / 2.0F - f4) * (f5 - 0.45F) / 0.55F;
    }

    public float toScreenX(float f) {
        Matrix3x2fStack matrices = this.penalizedPathLength.getMatrices();
        return matrices.m20() + f * matrices.m00();
    }

    public float toScreenY(float f) {
        Matrix3x2fStack matrices = this.penalizedPathLength.getMatrices();
        return matrices.m21() + f * matrices.m11();
    }

    public float toScreenW(float f) {
        return f * this.penalizedPathLength.getMatrices().m00();
    }

    public float toScreenH(float f) {
        return f * this.penalizedPathLength.getMatrices().m11();
    }

    public void background(float f, float f2, float f3, float f4) {
        this.background(f, f2, f3, f4, 0.0F);
    }

    public void background(float f, float f2, float f3, float f4, float smoothing) {
        if (!(f3 <= 0.0F) && !(f4 <= 0.0F) && !(this.getAlpha <= 0.004F)) {
            boolean smokeGlass = ZelestaHud.isSmokeGlass();
            boolean mirageGlass = ZelestaHud.isMirageGlass();
            boolean liquidGlass = ZelestaHud.isLiquidGlass();
            float screenX = this.toScreenX(f);
            float screenY = this.toScreenY(f2);
            float screenW = this.toScreenW(f3);
            float screenH = this.toScreenH(f4);
            float screenH2 = this.toScreenH(this.cornerRadius(f3, f4));
            if (liquidGlass) {
                float screenH3 = this.toScreenH(ZelestaHud.glassRadius(f3, f4));
                ZelestaHud.requestLiquidGlass(screenX, screenY, screenW, screenH, screenH3, screenH3, screenH3, screenH3, this.getAlpha, smoothing);
            } else if (smokeGlass) {
                GuiGlass.requestSmokeGlass(
                    ViewportScale.fromGui(screenX),
                    ViewportScale.fromGui(screenY),
                    ViewportScale.fromGui(screenW),
                    ViewportScale.fromGui(screenH),
                    ViewportScale.fromGui(screenH2),
                    this.getAlpha,
                    smoothing
                );
                ZelestaHud.smokeSheen(this, f, f2, f3, f4, this.corners(f3, f4));
            } else if (smoothing > 0.01F) {
                if (mirageGlass) {
                    TintGlassPipeline.requestGlass(
                        ViewportScale.fromGui(screenX),
                        ViewportScale.fromGui(screenY),
                        ViewportScale.fromGui(screenW),
                        ViewportScale.fromGui(screenH),
                        ViewportScale.fromGui(screenH2),
                        18.0F,
                        this.getAlpha,
                        smoothing,
                        0.557F,
                        0.576F,
                        0.69F,
                        0.29F
                    );
                } else {
                    TintGlassPipeline.requestGlass(
                        ViewportScale.fromGui(screenX),
                        ViewportScale.fromGui(screenY),
                        ViewportScale.fromGui(screenW),
                        ViewportScale.fromGui(screenH),
                        ViewportScale.fromGui(screenH2),
                        0.0F,
                        this.getAlpha,
                        smoothing,
                        0.0F,
                        0.0F,
                        0.0F,
                        1.0F
                    );
                }
            } else {
                Corners corners = this.corners(f3, f4);
                if (mirageGlass) {
                    MirageGlassPipeline.requestPanel(
                        ViewportScale.fromGui(screenX),
                        ViewportScale.fromGui(screenY),
                        ViewportScale.fromGui(screenW),
                        ViewportScale.fromGui(screenH),
                        ViewportScale.fromGui(screenH2),
                        this.getAlpha
                    );
                } else {
                    int i = this.element != null ? this.element.backgroundColor() : -14935010;
                    ShapeBatch.fill(this.penalizedPathLength, f, f2, f3, f4, corners, i, i, i, i, this.getAlpha);
                }
            }

            ZelestaHud.queueGlint(this.penalizedPathLength, this, f, f2, f3, f4, this.corners(f3, f4));
        }
    }

    public void fill(float f, float f2, float f3, float f4, float f5, int i) {
        if (!(f3 <= 0.0F) && !(f4 <= 0.0F)) {
            ShapeBatch.fill(
                this.penalizedPathLength,
                f,
                f2,
                f3,
                f4,
                Corners.round(Math.min(f5, Math.min(f3, f4) / 2.0F)),
                i,
                i,
                i,
                i,
                this.getAlpha
            );
        }
    }

    public float text(SdfFont textRenderer, String text, float f, float f2, float f3, int i) {
        f3 *= FONT_SCALE;
        int i2 = ArgbUtil.fade(i, this.getAlpha);
        if (this.element.background() == HudElement.Background.NONE) {
            int i3 = ArgbUtil.withAlpha(0, Math.round(ArgbUtil.getAlpha(i2) * 0.5F));
            textRenderer.renderPreparedDraws(this.penalizedPathLength, text, f + 0.6F, f2 + 0.6F, f3, i3);
        }

        return textRenderer.renderPreparedDraws(this.penalizedPathLength, text, f, f2, f3, i2);
    }

    public float textWidth(SdfFont textRenderer, String text, float f) {
        return textRenderer.getWidth(text, f * FONT_SCALE);
    }

    public float textRight(SdfFont textRenderer, String text, float f, float f2, float f3, int i) {
        float f4 = this.textWidth(textRenderer, text, f3);
        this.text(textRenderer, text, f - f4, f2, f3, i);
        return f4;
    }

    public float centeredText(SdfFont textRenderer, String text, float f, float f2, float f3, int i) {
        float f4 = textRenderer.centeredBaseline(f2, f3 * FONT_SCALE);
        return this.textAtBaseline(textRenderer, text, f, f4, f3, i);
    }

    public float textAtBaseline(SdfFont textRenderer, String text, float f, float f2, float f3, int i) {
        f3 *= FONT_SCALE;
        boolean gradient = Theme.gradient(i);
        i = ArgbUtil.fade(i, this.getAlpha);
        if (this.element.background() == HudElement.Background.NONE) {
            int i2 = ArgbUtil.withAlpha(0, Math.round(ArgbUtil.getAlpha(i) * 0.5F));
            textRenderer.drawAtBaseline(this.penalizedPathLength, text, f + 0.6F, f2 + 0.6F, f3, i2);
        }

        return gradient
            ? textRenderer.drawGradientAtBaseline(
                this.penalizedPathLength, text, f, f2, f3, i, ArgbUtil.fade(Theme.gradientEnd(), this.getAlpha)
            )
            : textRenderer.drawAtBaseline(this.penalizedPathLength, text, f, f2, f3, i);
    }

    public void icon(int i, float f, float f2, float f3, int i2) {
        if (this.textures != null && i != 0) {
            int argb = ArgbUtil.fade(i2, this.getAlpha);
            int i4 = Theme.gradient(i2) ? ArgbUtil.fade(Theme.gradientEnd(), this.getAlpha) : argb;
            this.textures.drawIcon(this.penalizedPathLength, i, f, f2, f3, argb, i4);
        }
    }

    public void bar(float f, float f2, float f3, float f4, float f5, int i, int i2) {
        this.fill(f, f2, f3, f4, f4 / 2.0F, i2);
        float f6 = f3 * Math.clamp(f5, 0.0F, 1.0F);
        if (f6 > 0.2F) {
            this.fill(f, f2, Math.max(f6, Math.min(f4, f3)), f4, f4 / 2.0F, i);
        }
    }

    public void ring(float f, float f2, float f3, float f4, float f5, int i, int i2) {
        float f6 = f3 * 2.0F;
        Corners corners = Corners.round(f3);
        if (ArgbUtil.getAlpha(i2) > 0) {
            ShapeBatch.border(this.penalizedPathLength, f - f3, f2 - f3, f6, f6, corners, f4, i2, this.getAlpha);
        }

        float f7 = Math.clamp(f5, 0.0F, 1.0F);
        int i3 = Theme.gradient(i) ? Theme.gradientEnd() : i;
        if (!(f7 <= 0.001F)) {
            if (f7 >= 0.999F) {
                Paint paint = i3 == i ? Paint.solid(i) : Paint.conic(-90.0F, i, i3);
                ShapeBatch.border(this.penalizedPathLength, f - f3, f2 - f3, f6, f6, corners, f4, paint, this.getAlpha);
            } else {
                int i4 = ArgbUtil.withAlpha(i, 0);
                float f8 = 1.0F - f7;
                Paint paint2 = Paint.conic(-90.0F, i4, i4, i, i3).withStops(0.0F, f8, Math.min(1.0F, f8 + 0.002F), 1.0F);
                ShapeBatch.border(this.penalizedPathLength, f - f3, f2 - f3, f6, f6, corners, f4, paint2, this.getAlpha);
            }
        }
    }

    public void quad(float f, float f2, float f3, float f4, int i) {
        Renderer2D.quad(this.penalizedPathLength, f, f2, f3, f4, ArgbUtil.fade(i, this.getAlpha));
    }

    public void item(ItemStack stack, float f, float f2, float f3) {
        if (stack != null && !stack.isEmpty() && !(f3 <= 0.0F)) {
            Matrix3x2fStack matrices = this.penalizedPathLength.getMatrices();
            matrices.pushMatrix();

            try {
                this.applyIconTransform(matrices, f, f2, f3, ITEM_SIZE);
                HudItemBlit.render(this.penalizedPathLength, stack, 0, 0, this.getAlpha);
            } finally {
                matrices.popMatrix();
            }
        }
    }

    public void slotItem(ItemStack stack, float f, float f2, float f3) {
        float f4 = (f3 - 14.0F) / 2.0F;
        this.item(stack, f + f4, f2 + f4, 14.0F);
    }

    public float snapTextX(float f) {
        float textCrispness = this.textCrispness();
        if (textCrispness <= 0.001F) {
            return f;
        } else {
            Matrix3x2fStack matrices = this.penalizedPathLength.getMatrices();
            float f3 = matrices.m00() * this.guiScale;
            if (matrices.m01() == 0.0F && matrices.m10() == 0.0F && !(f3 <= 0.0F)) {
                float f4 = matrices.m20() * this.guiScale;
                return f + (snapToPixel(f, f4, f3) - f) * textCrispness;
            } else {
                return f;
            }
        }
    }

    public float snapTextY(float f) {
        float textCrispness = this.textCrispness();
        if (textCrispness <= 0.001F) {
            return f;
        } else {
            Matrix3x2fStack matrices = this.penalizedPathLength.getMatrices();
            float f3 = matrices.m11() * this.guiScale;
            if (matrices.m01() == 0.0F && matrices.m10() == 0.0F && !(f3 <= 0.0F)) {
                float f4 = matrices.m21() * this.guiScale;
                return f + (snapToPixel(f, f4, f3) - f) * textCrispness;
            } else {
                return f;
            }
        }
    }

    private float textCrispness() {
        return this.element != null ? this.element.crispness() : 1.0F;
    }

    private static float snapToPixel(float f, float f2, float f3) {
        return (Math.round(f2 + f * f3) - f2) / f3;
    }

    private void applyIconTransform(Matrix3x2fStack matrix3x2fStack, float f, float f2, float f3, float f4) {
        float f5 = f3;
        float f6 = f3;
        float f7 = matrix3x2fStack.m00() * this.guiScale;
        float f8 = matrix3x2fStack.m11() * this.guiScale;
        float f9 = this.guiScale * (this.element != null ? this.element.scaleFactor() : 1.0F);
        if (matrix3x2fStack.m01() == 0.0F && matrix3x2fStack.m10() == 0.0F && f9 > 0.0F) {
            f5 = snapIconSize(f3 * f9, f4) / f9;
            f6 = f5;
            f += (f3 - f5) / 2.0F;
            f2 += (f3 - f5) / 2.0F;
        }

        float textCrispness = this.textCrispness();
        if (matrix3x2fStack.m01() == 0.0F && matrix3x2fStack.m10() == 0.0F && f7 > 0.0F && f8 > 0.0F && textCrispness > 0.001F) {
            float f11 = matrix3x2fStack.m20() * this.guiScale;
            float f12 = matrix3x2fStack.m21() * this.guiScale;
            f += (snapToPixel(f, f11, f7) - f) * textCrispness;
            f2 += (snapToPixel(f2, f12, f8) - f2) * textCrispness;
        }

        matrix3x2fStack.translate(f, f2).scale(f5 / f4, f6 / f4);
    }

    private static float snapIconSize(float f, float f2) {
        int i = Math.max(1, Math.round(f / f2));
        float f3 = i * f2;
        return Math.abs(f3 - f) <= f2 * 0.25F ? f3 : Math.max(1, Math.round(f));
    }

    public void itemSmooth(ItemStack stack, float f, float f2) {
        if (stack != null && !stack.isEmpty()) {
            this.penalizedPathLength.getMatrices().pushMatrix();
            this.penalizedPathLength.getMatrices().translate(f, f2);
            HudItemBlit.render(this.penalizedPathLength, stack, 0, 0, this.getAlpha);
            this.penalizedPathLength.getMatrices().popMatrix();
        }
    }

    public void getAction(RegistryEntry<StatusEffect> effect, float f, float f2, float f3) {
        Matrix3x2fStack matrices = this.penalizedPathLength.getMatrices();
        matrices.pushMatrix();

        try {
            this.applyIconTransform(matrices, f, f2, f3, 18.0F);
            this.penalizedPathLength
                .drawGuiTexture(
                    RenderPipelines.GUI_TEXTURED, InGameHud.getEffectTexture(effect), 0, 0, 18, 18, ColorHelper.getWhite(this.getAlpha)
                );
        } finally {
            matrices.popMatrix();
        }
    }

    public void face(Identifier identifier, float f, float f2, float f3, float f4) {
        ImageBatch.playerFace(this.penalizedPathLength, identifier, f, f2, f3, Corners.themed(f4), this.getAlpha);
    }

    public void clip(float f, float f2, float f3, float f4) {
        Vector3f vector3f = GuiDraws.pose(this.penalizedPathLength).transformPosition(new Vector3f(f, f2, 0.0F));
        Vector3f vector3f2 = GuiDraws.pose(this.penalizedPathLength).transformPosition(new Vector3f(f + f3, f2 + f4, 0.0F));
        GuiDraws.scissor(
            this.penalizedPathLength,
            (int)Math.floor(Math.min(vector3f.x, vector3f2.x)),
            (int)Math.floor(Math.min(vector3f.y, vector3f2.y)),
            (int)Math.ceil(Math.max(vector3f.x, vector3f2.x)),
            (int)Math.ceil(Math.max(vector3f.y, vector3f2.y))
        );
        this.clipStack.push(Boolean.TRUE);
    }

    public void unclip() {
        if (this.clipStack.poll() != null) {
            this.penalizedPathLength.disableScissor();
        }
    }

    void resetClips() {
        while (this.clipStack.poll() != null) {
            this.penalizedPathLength.disableScissor();
        }
    }

    public Spring spring(String text, double d, double d2, double d3) {
        return this.animationState(text, d, d2, d3).spring;
    }

    private AnimationState animationState(String text, double previousPosition, double d2, double d3) {
        AnimationState helper = this.animations.get(text);
        if (helper == null) {
            helper = new AnimationState(new Spring(previousPosition, d2, d3));
            this.animations.put(text, helper);
        }

        return helper;
    }

    public float animate(String text, float owner, double d, double d2) {
        return this.animate(text, owner, owner, d, d2);
    }

    public float animate(String text, float previousPosition, float owner, double d, double d2) {
        AnimationState helper = this.animationState(text, previousPosition, d, d2);
        Spring spring = helper.spring;
        long lastFrame = helper.lastFrame;
        helper.lastFrame = this.frameIndex;
        long[] longs = this.seenFramesByElement.get(this.element.id());
        if (lastFrame >= 0L && longs != null && lastFrame < longs[1]) {
            spring.snap(previousPosition);
        }

        float floatValue = spring.setOwner(owner).getFloat();
        if (Math.abs(floatValue - owner) > SETTLED_DISTANCE || Math.abs(spring.velocity()) > SETTLED_VELOCITY) {
            this.element.markMotion();
        }

        return floatValue;
    }

    void forget(HudElement hudElement) {
        Map<String, AnimationState> map4 = this.animationsByElement.get(hudElement.id());
        if (map4 != null) {
            map4.clear();
        }

        ZelestaHud.forget(hudElement.id());
    }

    private static float luminance(int i) {
        return (ArgbUtil.getRed(i) * 0.2126F + ArgbUtil.getGreen(i) * 0.7152F + ArgbUtil.getBlue(i) * 0.0722F) / 255.0F;
    }

    @Environment(EnvType.CLIENT)
    private static final class AnimationState {
        private final Spring spring;
        private long lastFrame = -1L;

        private AnimationState(Spring spring) {
            this.spring = spring;
        }
    }
}
