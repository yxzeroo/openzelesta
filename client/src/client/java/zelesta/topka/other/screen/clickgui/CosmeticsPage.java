package zelesta.topka.other.screen.clickgui;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.textures.TextureFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.DoubleConsumer;
import java.util.function.DoubleSupplier;
import java.util.function.IntConsumer;
import java.util.function.IntSupplier;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.Framebuffer;
import net.minecraft.client.texture.AbstractTexture;
import net.minecraft.util.Identifier;
import zelesta.hud.animation.Spring;
import zelesta.topka.features.cosmetic.Cosmetic;
import zelesta.topka.features.cosmetic.CosmeticManager;
import zelesta.topka.features.cosmetic.CosmeticQuadConsumer;
import zelesta.topka.features.cosmetic.CosmeticSlot;
import zelesta.topka.features.cosmetic.melee.MeleeSkin;
import zelesta.topka.other.screen.clickgui.component.BindComponent;
import zelesta.topka.other.utils.other.GuiSounds;
import zelesta.topka.other.utils.render.Draw2D;
import zelesta.topka.other.utils.render.DrawBatcher;
import zelesta.topka.other.utils.render.IconGlyphs;
import zelesta.topka.other.utils.render.ViewportScale;
import zelesta.topka.other.utils.render.font.Fonts;

@Environment(EnvType.CLIENT)
final class CosmeticsPage extends FramePage {
    private static final CosmeticSlot[] COSMETIC_SLOTS = CosmeticSlot.values();
    private static final List<String> TAB_NAMES = tabNames();
    private static final int OPTIONS_TAB = COSMETIC_SLOTS.length;
    private static final String[] TAB_ICONS = new String[]{"#47", "#21", "#24", "#42", "#41", "#48", "#43"};
    private static final int COLUMNS = 4;
    private static final float TURN_SPEED = 0.6F;
    private static final float DEFAULT_YAW = 2.45F;
    private static final float SLIDER_ROW_HEIGHT = 27.0F;
    private static final float PREVIEW_WIDTH = 168.0F;
    private static final float RAIL_HEIGHT = 32.0F;
    private static final float RAIL_PADDING = 2.0F;
    private static final float CHIP_GAP = 3.0F;
    private static final float TILE_HEIGHT = 98.0F;
    private static final long TRANSITION_NANOS = 220000000L;
    private static final List<Option> MELEE_OPTIONS = List.of(
        Option.toggle("First person", CosmeticManager::meleeFirstPerson, CosmeticManager::setMeleeFirstPerson),
        Option.toggle("Third person", CosmeticManager::meleeThirdPerson, CosmeticManager::setMeleeThirdPerson),
        Option.slider("View scale", CosmeticManager::meleeViewScale, meleeViewScale -> CosmeticManager.setMeleeViewScale((float)meleeViewScale), 0.5F, 1.5F),
        Option.bind("Inspect key", CosmeticManager::inspectKey, CosmeticManager::setInspectKey)
    );
    private static final List<Option> INTERACTION_OPTIONS = List.of(
        Option.toggle("PatPat", CosmeticManager::patPatEnabled, CosmeticManager::setPatPatEnabled),
        Option.bind("PatPat key", CosmeticManager::patPatKey, CosmeticManager::setPatPatKey),
        Option.toggle("Skin Wheel", CosmeticManager::skinWheelEnabled, CosmeticManager::setSkinWheelEnabled),
        Option.bind("Skin Wheel key", CosmeticManager::skinWheelKey, CosmeticManager::setSkinWheelKey)
    );
    private final Map<Cosmetic, TileSprings> tileSprings = new HashMap<>();
    private final Spring[] tabSprings = new Spring[TAB_NAMES.size()];
    private final float[] tabLabelWidths = new float[TAB_NAMES.size()];
    private final float[] tabOpenness = new float[TAB_NAMES.size()];
    private final Cosmetic[] previewCosmetics = new Cosmetic[COSMETIC_SLOTS.length];
    private final Spring yawSpring = new Spring(DEFAULT_YAW, 0.3, 0.86);
    private final Spring wearBounce = new Spring(0.0, 0.5, 1.0);
    private int shownTab;
    private int selectedTab;
    private int slideDirection;
    private long transitionNanos;
    private Thumbnail thumbnail;
    private float contentAlpha;
    private Option option;
    private long previewNanos;
    private long wornNanos;
    private long lastFrameNanos;
    private double targetYaw = DEFAULT_YAW;
    private double dragStartYaw;
    private float dragStartX;
    private boolean dragging;
    private boolean hasTurned;

    @Override
    String title() {
        return "Cosmetics";
    }

    @Override
    String icon() {
        return "S";
    }

    @Override
    boolean sidePanel() {
        return false;
    }

    private static List<String> tabNames() {
        List<String> texts = new ArrayList<>();

        for (CosmeticSlot cosmeticSlot : COSMETIC_SLOTS) {
            texts.add(cosmeticSlot.displayName);
        }

        texts.add("Options");
        return List.copyOf(texts);
    }

    @Override
    void opened() {
        super.opened();
        this.lastFrameNanos = 0L;
        this.releaseThumbnail();
        this.shownTab = this.selectedTab;
        Arrays.setAll(this.tabSprings, i -> new Spring(i == this.shownTab ? 1.0 : 0.0, 0.265, 1.0));
        Arrays.fill(this.previewCosmetics, null);
        this.ensurePreview(this.shownTab);
        this.previewNanos = System.nanoTime();
    }

    private void selectTab(int selectedTab) {
        this.selectedTab = selectedTab;

        for (int i = 0; i < this.tabSprings.length; i++) {
            this.tabSprings[i].setOwner(i == selectedTab ? 1.0 : 0.0);
        }

        this.option = null;
        this.dragging = false;
    }

    private void ensurePreview(int i) {
        if (i != OPTIONS_TAB) {
            if (this.previewCosmetics[i] == null) {
                List<? extends Cosmetic> bounds = CosmeticManager.catalog(COSMETIC_SLOTS[i]);
                Cosmetic cosmetic = CosmeticManager.equipped(COSMETIC_SLOTS[i]);
                this.previewCosmetics[i] = cosmetic != null ? cosmetic : (bounds.isEmpty() ? null : (Cosmetic)bounds.getFirst());
            }
        }
    }

    private void preview(Cosmetic cosmetic) {
        if (this.previewCosmetics[this.shownTab] != cosmetic) {
            this.previewCosmetics[this.shownTab] = cosmetic;
            this.previewNanos = System.nanoTime();
            this.faceFront();
        }
    }

    private void faceFront() {
        this.targetYaw = Math.round((this.yawSpring.get() - DEFAULT_YAW) / (Math.PI * 2)) * Math.PI * 2.0 + DEFAULT_YAW;
    }

    @Override
    protected void draw() {
        long nanoTime = System.nanoTime();
        float f = this.lastFrameNanos == 0L ? 0.0F : (float)(nanoTime - this.lastFrameNanos) / 1.0E9F;
        this.lastFrameNanos = nanoTime;
        float bottom = this.head.bottom();
        float h = this.window.bottom() - 10.0F * this.scale - bottom;
        Box box = new Box(this.head.x(), bottom, PREVIEW_WIDTH * this.scale, h);
        Box box2 = new Box(box.right() + 7.0F * this.scale, bottom, this.head.right() - box.right() - 7.0F * this.scale, h);
        Box box3 = new Box(box2.x(), box2.y() + 40.0F * this.scale, box2.w(), box2.h() - 40.0F * this.scale);
        Box box4 = new Box(box.x(), bottom, this.head.w() + 4.0F * this.scale, h);
        float f2 = this.thumbnail == null ? 1.0F : Math.clamp((float)(nanoTime - this.transitionNanos) / 2.2E8F, 0.0F, 1.0F);
        float f3 = 1.0F - smoothstep(f2);
        this.contentAlpha = this.alpha * smoothstep(Math.clamp((f2 - 0.52F) / 0.4F, 0.0F, 1.0F));
        float f4 = this.slideDirection * (1.0F - f2) * (1.0F - f2) * this.scale;
        this.inert = this.selectedTab != this.shownTab || f3 > 0.5F;
        FramePalette.panel(box, 0.0F, 0.0F, this.scale, this.alpha);
        this.drawPreview(box, Math.min(f, 0.06F), f4);
        float f5 = box3.y() - this.listOffset(box3, this.contentHeight(this.shownTab));
        this.beginClip(new Box(box3.x() - 2.0F * this.scale, box3.y(), box3.w() + 4.0F * this.scale, box3.h()));
        if (this.shownTab == OPTIONS_TAB) {
            this.drawOptions(box3, f5);
        } else {
            this.drawGrid(box3, f5, f4);
        }

        this.endClip();
        this.inert = false;
        if (f3 > 0.0F) {
            this.thumbnail.draw(box4, this.alpha * f3);
        }

        if (this.selectedTab != this.shownTab) {
            this.captureTransition(box4);
            this.transitionNanos = System.nanoTime();
            this.slideDirection = Integer.compare(this.selectedTab, this.shownTab);
            this.shownTab = this.selectedTab;
            this.toTop();
            this.ensurePreview(this.shownTab);
        } else if (f2 >= 1.0F) {
            this.releaseThumbnail();
        }

        this.drawRail(new Box(box2.x(), box2.y(), box2.w(), RAIL_HEIGHT * this.scale));
    }

    private static float smoothstep(float f) {
        return f * f * (3.0F - 2.0F * f);
    }

    private void captureTransition(Box box) {
        MinecraftClient client = MinecraftClient.getInstance();
        Framebuffer framebuffer = client.getFramebuffer();
        if (framebuffer != null && framebuffer.getColorAttachment() != null && framebuffer.textureWidth > 0 && framebuffer.textureHeight > 0) {
            float f = 2.0F * ViewportScale.get();
            int width = Math.clamp((long)((int)Math.ceil(box.right() * f)), 1, framebuffer.textureWidth);
            int height = Math.clamp((long)(framebuffer.textureHeight - (int)Math.floor(box.y() * f)), 1, framebuffer.textureHeight);
            if (this.thumbnail == null || !this.thumbnail.matches(width, height)) {
                this.thumbnail = new Thumbnail(width, height);
                client.getTextureManager().registerTexture(Thumbnail.TEXTURE_ID, this.thumbnail);
            }

            this.thumbnail.startU = box.x() * f / width;
            this.thumbnail.startV = (framebuffer.textureHeight - box.y() * f) / height;
            this.thumbnail.endU = box.right() * f / width;
            this.thumbnail.endV = (framebuffer.textureHeight - box.bottom() * f) / height;
            RenderSystem.getDevice()
                .createCommandEncoder()
                .copyTextureToTexture(framebuffer.getColorAttachment(), this.thumbnail.getGlTexture(), 0, 0, 0, 0, 0, width, height);
        } else {
            this.releaseThumbnail();
        }
    }

    private void releaseThumbnail() {
        if (this.thumbnail != null) {
            MinecraftClient.getInstance().getTextureManager().destroyTexture(Thumbnail.TEXTURE_ID);
            this.thumbnail = null;
        }
    }

    private void drawPreview(Box box, float f, float f2) {
        if (this.shownTab == OPTIONS_TAB) {
            this.beginClip(box.inset(0.55F * this.scale, 0.55F * this.scale));
            this.drawWearing(box);
            this.endClip();
        } else {
            int i = FramePalette.tint(FramePalette.accent(), this.alpha * 0.16F);
            Draw2D.gradientRect(box.x(), box.y(), box.w(), box.h(), new int[]{0, 0, i, i}, 6.0F * this.scale);
            this.beginClip(box.inset(0.55F * this.scale, 0.55F * this.scale));
            this.drawStage(box, f, f2);
            this.endClip();
            Cosmetic cosmetic = this.previewCosmetics[this.shownTab];
            if (cosmetic != null) {
                boolean equipped = CosmeticManager.isEquipped(cosmetic);
                this.button(
                    "equip",
                    new Box(box.x() + 10.0F * this.scale, box.bottom() - 26.0F * this.scale, box.w() - 20.0F * this.scale, 18.0F * this.scale),
                    equipped ? "#38" : "#52",
                    equipped ? "Take off" : "Wear",
                    equipped ? Type.NORMAL : Type.PRIMARY,
                    () -> this.toggleWorn(cosmetic)
                );
            }
        }
    }

    private void drawRail(Box box) {
        FramePalette.track(box, this.scale, this.alpha);
        float f = box.w() / this.scale - 4.0F;
        float f2 = 0.0F;
        float f3 = 0.0F;

        for (int i = 0; i < TAB_NAMES.size(); i++) {
            float f4 = this.tabOpenness[i] = this.tabSprings[i].getFloat();
            this.tabLabelWidths[i] = f4 * (Fonts.sf_bold.getWidth(TAB_NAMES.get(i), 8.0F) + 6.0F);
            f2 += this.tabLabelWidths[i];
            f3 += i * f4;
        }

        float f5 = (f - 3.0F * (TAB_NAMES.size() - 1) - f2) / TAB_NAMES.size();
        float f6 = Math.clamp(f3, 0.0F, TAB_NAMES.size() - 1.0F) * (f5 + 3.0F);
        float f7 = 28.0F;
        float f8 = box.x() + 2.0F * this.scale;
        FramePalette.thumb(new Box(f8 + f6 * this.scale, box.y() + 2.0F * this.scale, (f5 + f2) * this.scale, f7 * this.scale), this.scale, this.alpha);
        float x = f8;

        for (int j = 0; j < TAB_NAMES.size(); j++) {
            int selectedTab = j;
            Box box2 = new Box(x, box.y(), (f5 + this.tabLabelWidths[j]) * this.scale, box.h());
            boolean flag3 = j == this.shownTab;
            float f9 = this.hover(TAB_NAMES.get(j), box2);
            float f10 = this.tabOpenness[j];
            float f11 = x + f5 / 2.0F * this.scale;
            int i3 = FramePalette.mix(-1962934273, -1, Math.max(f10, 0.7F * f9));
            FramePalette.accentIcon(TAB_ICONS[j], f11, box.cy(), 11.0F * this.scale, i3, f10, this.alpha);
            if (f10 > 0.6F) {
                float f12 = x + (f5 - 3.0F - 6.0F * (1.0F - f10)) * this.scale;
                float f13 = smoothstep((f10 - 0.6F) / 0.4F);
                float f14 = this.tabLabelWidths[j] * this.scale / f10;
                FramePalette.label(
                    Fonts.sf_bold, TAB_NAMES.get(j), f12, box.cy(), 8.0F * this.scale, f14, FramePalette.tint(-1, this.alpha * f13)
                );
            }

            if (j < OPTIONS_TAB && CosmeticManager.equipped(COSMETIC_SLOTS[j]) != null) {
                Draw2D.rect(
                    f11 + 5.0F * this.scale,
                    box.cy() - 8.0F * this.scale,
                    3.6F * this.scale,
                    3.6F * this.scale,
                    FramePalette.tint(-10826874, this.alpha),
                    1.7F * this.scale
                );
            }

            if (!flag3) {
                this.action(box2, () -> {
                    this.selectTab(selectedTab);
                    GuiSounds.chip(selectedTab, TAB_NAMES.size());
                });
            }

            x = box2.right() + 3.0F * this.scale;
        }
    }

    private float tileWidth(Box box) {
        return (box.w() - 7.0F * this.scale * 3.0F) / 4.0F;
    }

    private float contentHeight(int i) {
        if (i == OPTIONS_TAB) {
            return Math.max(this.optionsHeight(MELEE_OPTIONS), this.optionsHeight(INTERACTION_OPTIONS));
        } else {
            int i2 = CosmeticManager.catalog(COSMETIC_SLOTS[i]).size();
            int i3 = (i2 + 4 - 1) / 4;
            return Math.max(0.0F, i3 * 98.0F * this.scale + (i3 - 1) * 7.0F * this.scale);
        }
    }

    private void drawGrid(Box box, float f, float f2) {
        CosmeticSlot cosmeticSlot = COSMETIC_SLOTS[this.shownTab];
        List<? extends Cosmetic> bounds = CosmeticManager.catalog(cosmeticSlot);
        if (bounds.isEmpty()) {
            IconGlyphs.draw(TAB_ICONS[this.shownTab], box.cx(), box.y() + 40.0F * this.scale, 12.0F * this.scale, FramePalette.tint(-1962934273, this.alpha));
            FramePalette.center(
                Fonts.sf_medium,
                "Nothing here yet",
                box.cx(),
                box.y() + 56.0F * this.scale,
                8.4F * this.scale,
                FramePalette.tint(-1107296257, this.alpha)
            );
        } else {
            float w = this.tileWidth(box);
            float h = 98.0F * this.scale;
            float f3 = 18.0F * this.scale;

            for (int i = 0; i < bounds.size(); i++) {
                Cosmetic cosmetic = (Cosmetic)bounds.get(i);
                float x = box.x() + i % 4 * (w + 7.0F * this.scale);
                float y = f + i / 4 * (h + 7.0F * this.scale);
                Box box2 = new Box(x, y, w, h);
                if (!(box2.bottom() < box.y()) && !(y > box.bottom())) {
                    boolean equipped = CosmeticManager.isEquipped(cosmetic);
                    boolean flag3 = this.previewCosmetics[this.shownTab] == cosmetic;
                    boolean hovered = this.hovered(box2);
                    TileSprings ifAbsent = this.tileSprings.computeIfAbsent(cosmetic, cosmetic2 -> new TileSprings(flag3, equipped));
                    float f4 = Math.clamp(ifAbsent.on().setOwner(flag3 ? 1.0 : 0.0).getFloat(), 0.0F, 1.1F);
                    FramePalette.panel(box2, Math.min(f4, 1.0F), this.hover(ifAbsent, box2), this.scale, this.alpha);
                    Box box3 = new Box(
                        box2.x() + 4.0F * this.scale, box2.y() + 4.0F * this.scale, box2.w() - 8.0F * this.scale, box2.h() - f3 - 4.0F * this.scale
                    );
                    Draw2D.gradientRect(
                        box3.x(),
                        box3.y(),
                        box3.w(),
                        box3.h(),
                        new int[]{
                            0,
                            0,
                            FramePalette.tint(FramePalette.accent(), this.alpha * 0.1F * Math.min(f4, 1.0F)),
                            FramePalette.tint(FramePalette.accent(), this.alpha * 0.1F * Math.min(f4, 1.0F))
                        },
                        4.5F * this.scale
                    );
                    Draw2D.rect(
                        box3.cx() - box3.w() * 0.26F,
                        box3.bottom() - 9.0F * this.scale,
                        box3.w() * 0.52F,
                        5.0F * this.scale,
                        FramePalette.tint(1426063360, this.alpha),
                        2.5F * this.scale
                    );
                    float floatValue = ifAbsent.turn().setOwner(hovered ? 1.0 : 0.0).getFloat();
                    float f5 = cosmeticSlot == CosmeticSlot.MELEE ? 0.0F : 1.9000001F + floatValue * 0.9F;
                    drawCosmetic(
                        cosmetic,
                        box3.cx() + 7.0F * f2,
                        box3.cy() - floatValue * 1.5F * this.scale,
                        box3.w() * 0.92F,
                        box3.h() * 0.92F,
                        f5,
                        this.alpha
                    );
                    float f6 = box2.bottom() - f3 / 2.0F - 1.0F * this.scale;
                    String text = Fonts.sf_medium.fit(cosmetic.displayName(), 8.0F * this.scale, box2.w() - 12.0F * this.scale);
                    FramePalette.center(
                        Fonts.sf_medium,
                        text,
                        box2.cx(),
                        f6,
                        8.0F * this.scale,
                        FramePalette.tint(!flag3 && !hovered ? -1107296257 : -1, this.contentAlpha)
                    );
                    float f7 = Math.clamp(ifAbsent.worn().setOwner(equipped ? 1.0 : 0.0).getFloat(), 0.0F, 1.3F);
                    if (f7 > 0.02F) {
                        float f8 = 11.0F * this.scale * f7;
                        float f9 = box3.right() - 7.5F * this.scale;
                        float f10 = box3.y() + 7.5F * this.scale;
                        Draw2D.rect(
                            f9 - f8 / 2.0F,
                            f10 - f8 / 2.0F,
                            f8,
                            f8,
                            FramePalette.tint(-1, this.alpha * Math.min(f7, 1.0F)),
                            f8 / 2.0F
                        );
                        IconGlyphs.checkmark(f9, f10, f8 * 0.66F, FramePalette.tint(-16381941, this.alpha * Math.min(f7, 1.0F)));
                    }

                    this.action(box2, () -> {
                        if (flag3) {
                            this.toggleWorn(cosmetic);
                        } else {
                            this.preview(cosmetic);
                            GuiSounds.button();
                        }
                    });
                }
            }
        }
    }

    private void drawStage(Box box, float f, float f2) {
        CosmeticSlot cosmeticSlot = COSMETIC_SLOTS[this.shownTab];
        Cosmetic cosmetic = this.previewCosmetics[this.shownTab];
        if (cosmetic != null && CosmeticManager.catalog(cosmeticSlot).contains(cosmetic)) {
            boolean equipped = CosmeticManager.isEquipped(cosmetic);
            float f3 = box.x() + 10.0F * this.scale;
            float f4 = box.w() - 20.0F * this.scale;
            FramePalette.label(
                Fonts.sf_bold, cosmetic.displayName(), f3, box.y() + 15.0F * this.scale, 10.4F * this.scale, f4, FramePalette.tint(-1, this.contentAlpha)
            );
            FramePalette.label(
                Fonts.sf_regular,
                equipped ? cosmeticSlot.displayName + ", wearing" : cosmeticSlot.displayName,
                f3,
                box.y() + 27.0F * this.scale,
                7.8F * this.scale,
                f4,
                FramePalette.tint(equipped ? -10826874 : -1962934273, this.contentAlpha)
            );
            Box box2 = new Box(box.x(), box.y() + 36.0F * this.scale, box.w(), box.h() - 36.0F * this.scale - 52.0F * this.scale);
            boolean flag3 = cosmeticSlot == CosmeticSlot.MELEE;
            if (!this.dragging && !flag3) {
                this.targetYaw += f * 0.6F;
            }

            float f5 = flag3 ? 0.0F : (float)this.yawSpring.setOwner(this.targetYaw).get();
            float f6 = Math.max(0.0F, (float)(System.nanoTime() - this.previewNanos) / 1.0E9F);
            float f7 = 1.0F - (float)Math.exp(-14.0F * f6);
            float f8 = box2.bottom() - 4.0F * this.scale;
            float f9 = (float)(System.nanoTime() - this.wornNanos) / 1.0E9F;
            if (!this.inert && f9 < 0.7F) {
                float f10 = f9 / 0.7F;
                float f11 = box.w() * (0.4F + 0.5F * f10);
                float f12 = f11 * 0.18F;
                Draw2D.outline(
                    box.cx() - f11 / 2.0F,
                    f8 - f12 / 2.0F,
                    f11,
                    f12,
                    1.2F * this.scale,
                    FramePalette.tint(FramePalette.accent(), this.alpha * (1.0F - f10) * 0.9F),
                    f12 / 2.0F
                );
            }

            float f13 = box.w() * 0.46F;
            Draw2D.rect(
                box.cx() - f13 / 2.0F, f8 - 3.0F * this.scale, f13, 6.0F * this.scale, FramePalette.tint(1023410176, this.alpha), 3.0F * this.scale
            );
            float floatValue = this.wearBounce.setOwner(0.0).getFloat();
            float f14 = 0.9F + 0.1F * f7;
            drawCosmetic(
                cosmetic,
                box.cx() + 12.0F * f2,
                box2.cy() + (4.0F - 8.0F * f7) * this.scale - floatValue * 4.0F * this.scale,
                box2.w() * (0.9F + 0.06F * floatValue) * f14,
                box2.h() * 0.94F * f14,
                f5,
                this.alpha
            );
            if (!flag3) {
                float f15 = Math.clamp(1.0F - f6 / 2.5F, 0.0F, 1.0F) * (this.hasTurned ? 0.0F : 1.0F);
                if (f15 > 0.01F) {
                    FramePalette.center(
                        Fonts.sf_regular,
                        "Drag to turn",
                        box.cx(),
                        box2.bottom() + 6.0F * this.scale,
                        7.8F * this.scale,
                        FramePalette.tint(1728053247, this.alpha * f15)
                    );
                }

                this.draggable(box2, (dragStartX, f17) -> {
                    if (!this.dragging) {
                        this.dragging = true;
                        this.dragStartX = dragStartX;
                        this.dragStartYaw = this.targetYaw;
                    } else {
                        this.hasTurned = true;
                        this.targetYaw = this.dragStartYaw + (dragStartX - this.dragStartX) * Math.PI * 2.4;
                    }
                });
            }

            Cosmetic cosmetic2 = CosmeticManager.equipped(cosmeticSlot);
            String text = cosmetic2 != null && cosmetic2 != cosmetic ? "Replaces " + cosmetic2.displayName() : null;
            if (text != null) {
                FramePalette.center(
                    Fonts.sf_regular,
                    Fonts.sf_regular.fit(text, 7.8F * this.scale, f4),
                    box.cx(),
                    box.bottom() - 35.0F * this.scale,
                    7.8F * this.scale,
                    FramePalette.tint(-1962934273, this.contentAlpha)
                );
            }
        } else {
            IconGlyphs.draw(TAB_ICONS[this.shownTab], box.cx(), box.cy() - 9.0F * this.scale, 12.0F * this.scale, FramePalette.tint(-1962934273, this.alpha));
            FramePalette.center(
                Fonts.sf_medium, "Pick an item", box.cx(), box.cy() + 7.0F * this.scale, 8.4F * this.scale, FramePalette.tint(-1962934273, this.alpha)
            );
        }
    }

    private void drawWearing(Box box) {
        float f = box.x() + 10.0F * this.scale;
        float f2 = box.w() - 20.0F * this.scale;
        FramePalette.label(Fonts.sf_bold, "Wearing", f, box.y() + 15.0F * this.scale, 10.4F * this.scale, f2, FramePalette.tint(-1, this.contentAlpha));
        FramePalette.label(
            Fonts.sf_regular,
            "Tap a slot to change it",
            f,
            box.y() + 27.0F * this.scale,
            7.8F * this.scale,
            f2,
            FramePalette.tint(-1962934273, this.contentAlpha)
        );
        float f3 = box.y() + 40.0F * this.scale;

        for (int i = 0; i < COSMETIC_SLOTS.length; i++) {
            int selectedTab = i;
            Cosmetic cosmetic = CosmeticManager.equipped(COSMETIC_SLOTS[i]);
            Box box2 = new Box(box.x() + 4.0F * this.scale, f3 + i * 24.0F * this.scale, box.w() - 8.0F * this.scale, 22.0F * this.scale);
            float enter = this.enter(i);
            float f5 = this.alpha * enter;
            this.rowFill("wear " + i, box2, false);
            Draw2D.rect(
                box2.x() + 5.0F * this.scale,
                box2.cy() - 7.0F * this.scale,
                14.0F * this.scale,
                14.0F * this.scale,
                FramePalette.tint(cosmetic == null ? 352321535 : 620756991, f5),
                4.0F * this.scale
            );
            IconGlyphs.draw(
                TAB_ICONS[i], box2.x() + 12.0F * this.scale, box2.cy(), 8.6F * this.scale, FramePalette.tint(cosmetic == null ? -1962934273 : -1, f5)
            );
            FramePalette.label(
                Fonts.sf_medium,
                COSMETIC_SLOTS[i].displayName,
                box2.x() + 24.0F * this.scale + (1.0F - enter) * 6.0F * this.scale,
                box2.cy(),
                8.6F * this.scale,
                box2.w() * 0.45F,
                FramePalette.tint(-1107296257, f5)
            );
            String text = cosmetic == null ? "None" : cosmetic.displayName();
            FramePalette.right(
                Fonts.sf_medium,
                Fonts.sf_medium.fit(text, 8.4F * this.scale, box2.w() * 0.5F - 8.0F * this.scale),
                box2.right() - 6.0F * this.scale,
                box2.cy(),
                8.4F * this.scale,
                FramePalette.tint(cosmetic == null ? 1728053247 : -1, f5)
            );
            this.action(box2, () -> {
                this.selectTab(selectedTab);
                GuiSounds.chip(selectedTab, TAB_NAMES.size());
            });
        }
    }

    private void drawOptions(Box box, float startY) {
        ColumnFlow helper = new ColumnFlow(box, startY);
        this.drawRows(helper.next(this.optionsHeight(MELEE_OPTIONS)), "#48", "Melee", MELEE_OPTIONS, 0);
        this.drawRows(helper.next(this.optionsHeight(INTERACTION_OPTIONS)), "F", "Interactions", INTERACTION_OPTIONS, 1);
    }

    private float optionsHeight(List<Option> datas) {
        float f = 24.5F * this.scale;

        for (Option data : datas) {
            f += (data.value() != null ? 27.0F : 19.5F) * this.scale;
        }

        return f;
    }

    private void drawRows(Box box, String text, String text2, List<Option> datas, int i) {
        float enter = this.enter(i);
        Box group = this.openGroup(box, text, text2, null, enter);
        Box groupBody = this.groupBody(group);
        float y = groupBody.y();

        for (Option data : datas) {
            if (data.toggle() != null) {
                boolean flag3 = data.toggle().getAsBoolean();
                this.toggleRow(
                    new Box(groupBody.x(), y, groupBody.w(), 19.5F * this.scale), data.label(), flag3, () -> data.setToggle().accept(!flag3)
                );
                y += 19.5F * this.scale;
            } else if (data.value() != null) {
                double d = data.value().getAsDouble();
                this.slider(
                    new Box(groupBody.x() + 4.2F * this.scale, y + 1.5F * this.scale, groupBody.w() - 8.4F * this.scale, 25.0F * this.scale),
                    data.label(),
                    String.format(Locale.ROOT, "x%.2f", d),
                    (float)((d - data.min()) / (data.max() - data.min())),
                    d2 -> data.setValue().accept(Math.round((data.min() + (data.max() - data.min()) * d2) * 20.0) / 20.0)
                );
                y += 27.0F * this.scale;
            } else {
                Box box4 = new Box(groupBody.x(), y, groupBody.w(), 19.5F * this.scale);
                boolean listening = this.option == data;
                String shortKey = BindComponent.shortKey(data.key().getAsInt());
                float w = FramePalette.keycapWidth(listening ? "..." : shortKey, this.scale);
                Box box5 = new Box(box4.right() - 4.2F * this.scale - w, box4.cy() - 5.35F * this.scale, w, 10.7F * this.scale);
                this.rowFill(data, box4, listening);
                this.rowLabel(listening ? "Press a key" : data.label(), box4, true, box5.x());
                FramePalette.keycap(
                    data, box5.x(), box5.y(), box5.w(), box5.h(), shortKey, this.hovered(box4) ? 1.0F : 0.0F, listening, this.scale, this.alpha
                );
                this.action(box4, () -> {
                    this.option = listening ? null : data;
                    if (this.option != null) {
                        GuiSounds.bindStart();
                    }
                });
                y += 19.5F * this.scale;
            }
        }

        this.closeGroup();
    }

    private void toggleWorn(Cosmetic cosmetic) {
        CosmeticManager.toggle(cosmetic);
        boolean equipped = CosmeticManager.isEquipped(cosmetic);
        if (equipped) {
            this.wornNanos = System.nanoTime();
            this.wearBounce.push(7.0);
        }

        GuiSounds.toggle(equipped);
    }

    private static void drawCosmetic(Cosmetic cosmetic, float f, float f2, float f3, float f4, float f5, float f6) {
        boolean flag3 = CosmeticQuadConsumer.INSTANCE.draw(cosmetic, f, f2, f3, f4, f5, f6);
        if (!flag3 && cosmetic instanceof MeleeSkin meleeSkin) {
            Identifier icon = meleeSkin.icon;
            float f7 = Math.min(f3, f4) * 0.92F;
            Draw2D.texture(icon, f - f7 / 2.0F, f2 - f7 / 2.0F, f7, f7, FramePalette.tint(-1, f6));
        }
    }

    @Override
    void blur() {
        super.blur();
        this.option = null;
        this.dragging = false;
    }

    @Override
    void mouseReleased(int i) {
        if (i == 0) {
            this.dragging = false;
        }

        super.mouseReleased(i);
    }

    @Override
    boolean mouseClicked(float mouseX, float mouseY, int i) {
        if (this.option != null && i >= 2 && i <= 7) {
            this.finishBinding(i);
            return true;
        } else {
            return super.mouseClicked(mouseX, mouseY, i);
        }
    }

    @Override
    boolean wantsKeyboard() {
        return this.option != null || super.wantsKeyboard();
    }

    @Override
    boolean keyPressed(int i) {
        if (this.option == null) {
            return super.keyPressed(i);
        } else {
            if (i == 256) {
                this.option = null;
            } else {
                this.finishBinding(i != 261 && i != 259 ? i : -1);
            }

            return true;
        }
    }

    private void finishBinding(int i) {
        this.option.setKey().accept(i);
        this.option = null;
        if (i == -1) {
            GuiSounds.bindReset();
        } else {
            GuiSounds.bindSet();
        }
    }

    @Environment(EnvType.CLIENT)
    private static final class Thumbnail extends AbstractTexture {
        private static final Identifier TEXTURE_ID = Identifier.of("client", "cosmetics_transition");
        private float startU;
        private float startV;
        private float endU;
        private float endV;

        Thumbnail(int width, int height) {
            this.glTexture = RenderSystem.getDevice()
                .createTexture(() -> "client:cosmetics_transition", 5, TextureFormat.RGBA8, width, height, 1, 1);
            this.glTextureView = RenderSystem.getDevice().createTextureView(this.glTexture);
            this.sampler = RenderSystem.getSamplerCache().get(FilterMode.LINEAR);
        }

        boolean matches(int i, int i2) {
            return this.glTexture != null
                && !this.glTexture.isClosed()
                && this.glTexture.getWidth(0) == i
                && this.glTexture.getHeight(0) == i2;
        }

        void draw(Box box, float f) {
            Draw2D.texture(
                TEXTURE_ID,
                box.x(),
                box.y(),
                box.w(),
                box.h(),
                this.startU,
                this.startV,
                this.endU,
                this.endV,
                FramePalette.tint(-1, f),
                1.0F,
                0.0F
            );
            DrawBatcher.flushPending();
        }
    }

    @Environment(EnvType.CLIENT)
    private record Option(
        String label,
        BooleanSupplier toggle,
        Consumer<Boolean> setToggle,
        IntSupplier key,
        IntConsumer setKey,
        DoubleSupplier value,
        DoubleConsumer setValue,
        float min,
        float max
    ) {
        static Option toggle(String label, BooleanSupplier toggle, Consumer<Boolean> setToggle) {
            return new Option(label, toggle, setToggle, null, null, null, null, 0.0F, 0.0F);
        }

        static Option bind(String label, IntSupplier key2, IntConsumer setKey) {
            return new Option(label, null, null, key2, setKey, null, null, 0.0F, 0.0F);
        }

        static Option slider(String label, DoubleSupplier value3, DoubleConsumer setValue, float min, float max) {
            return new Option(label, null, null, null, null, value3, setValue, min, max);
        }
    }

    @Environment(EnvType.CLIENT)
    private record TileSprings(Spring turn, Spring on, Spring worn) {
        TileSprings(boolean flag3, boolean flag4) {
            this(new Spring(0.0, 0.34, 0.7), new Spring(flag3 ? 1.0 : 0.0, 0.3, 0.66), new Spring(flag4 ? 1.0 : 0.0, 0.3, 0.5));
        }
    }
}
