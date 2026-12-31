package zelesta.topka.other.screen.clickgui;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import zelesta.hud.animation.Spring;
import zelesta.topka.features.module.api.settings.impl.BooleanSetting;
import zelesta.topka.features.module.impl.display.ClickGui;
import zelesta.topka.features.module.impl.render.hats.HitImages;
import zelesta.topka.other.boot.BootState;
import zelesta.topka.other.screen.clickgui.component.BindComponent;
import zelesta.topka.other.utils.dialog.PopupManager;
import zelesta.topka.other.utils.other.GuiSounds;
import zelesta.topka.other.utils.render.Draw2D;
import zelesta.topka.other.utils.render.IconGlyphs;
import zelesta.topka.other.utils.render.font.Fonts;

@Environment(EnvType.CLIENT)
final class GeneralPage extends FramePage {
    private static final float CARD_ROW_HEIGHT = 21.0F;
    private static final float LAYOUT_LABEL_WIDTH = 50.0F;
    private static final List<String> LAYOUT_NAMES = List.of("Classic", "Cards");
    private final Map<Object, Spring> switchSprings = new HashMap<>();
    private boolean bindingOpenKey;

    @Override
    String title() {
        return "Settings";
    }

    @Override
    String icon() {
        return "H";
    }

    @Override
    boolean sidePanel() {
        return false;
    }

    @Override
    void opened() {
        super.opened();
        this.bindingOpenKey = false;
        HitImages.rescan();
    }

    private float spring(Object object, boolean flag2) {
        return Math.clamp(
            this.switchSprings.computeIfAbsent(object, object2 -> FramePalette.switchSpring(flag2)).setOwner(flag2 ? 1.0 : 0.0).getFloat(), -0.3F, 1.3F
        );
    }

    @Override
    protected void draw() {
        ClickGui clickGui = GuiGlass.clickGui();
        if (clickGui != null) {
            float beginMain = this.beginMain();
            float f = 7.0F * this.scale;
            float w = (this.main.w() - f * 2.0F) / 3.0F;
            List<BooleanSetting> booleanSettings = List.copyOf(clickGui.effect.getValues());
            Box box = new Box(this.main.x(), beginMain, w, (30.0F + 21.0F * (booleanSettings.size() + 3) + 6.0F) * this.scale);
            this.drawWindow(box, clickGui, booleanSettings);
            this.showStatus(new Box(box.x(), box.bottom() + 2.0F * this.scale, box.w(), 14.0F * this.scale));
            Box box2 = this.drawHitImagesCard(this.main.x() + w + f, beginMain, w * 2.0F + f);
            this.endMain(Math.max(box.bottom(), box2.bottom()) - beginMain);
        }
    }

    private void drawCardHeader(Box box, String text, String text2, String text3) {
        float f = box.y() + 15.0F * this.scale;
        IconGlyphs.draw(text, box.x() + 13.0F * this.scale, f, 10.0F * this.scale, FramePalette.tint(-1107296257, this.alpha));
        FramePalette.label(
            Fonts.sf_bold, text2, box.x() + 24.0F * this.scale, f, 9.8F * this.scale, box.w() - 60.0F * this.scale, FramePalette.tint(-1, this.alpha)
        );
        if (text3 != null) {
            FramePalette.right(
                Fonts.sf_medium, text3, box.right() - 10.0F * this.scale, f, 7.8F * this.scale, FramePalette.tint(-1962934273, this.alpha)
            );
        }
    }

    private Box cardRow(Box box, int i) {
        return new Box(box.x() + 4.0F * this.scale, box.y() + (30.0F + 21.0F * i) * this.scale, box.w() - 8.0F * this.scale, 21.0F * this.scale);
    }

    private void switchLine(Box box, String text, boolean flag2, Runnable action) {
        float f = this.hover(text, box);
        if (f > 0.01F) {
            FramePalette.lift(box.x(), box.y(), box.w(), box.h(), 4.5F * this.scale, 0.05F * f, this.alpha);
        }

        FramePalette.label(
            Fonts.sf_medium,
            text,
            box.x() + 6.0F * this.scale,
            box.cy(),
            8.6F * this.scale,
            box.w() - 34.0F * this.scale,
            FramePalette.tint(FramePalette.mix(-1107296257, -1, Math.max(f, flag2 ? 1.0F : 0.0F)), this.alpha)
        );
        FramePalette.toggle(
            box.right() - 22.0F * this.scale,
            box.cy() - 4.7F * this.scale,
            16.0F * this.scale,
            9.4F * this.scale,
            this.spring(text, flag2),
            f,
            this.scale,
            this.alpha
        );
        this.action(box, () -> {
            action.run();
            GuiSounds.toggle(!flag2);
        });
    }

    private void drawWindow(Box box, ClickGui clickGui, List<BooleanSetting> booleanSettings) {
        FramePalette.panel(box, 0.0F, 0.0F, this.scale, this.alpha);
        this.drawCardHeader(box, "#16", "Window", null);
        Box box2 = this.cardRow(box, 0);
        FramePalette.label(
            Fonts.sf_medium,
            "Layout",
            box2.x() + 6.0F * this.scale,
            box2.cy(),
            8.6F * this.scale,
            LAYOUT_LABEL_WIDTH * this.scale,
            FramePalette.tint(-1107296257, this.alpha)
        );
        float w = Math.min(96.0F * this.scale, box2.w() - 56.0F * this.scale);
        this.segmented(
            "layout",
            new Box(box2.right() - 4.0F * this.scale - w, box2.cy() - 7.0F * this.scale, w, 14.0F * this.scale),
            LAYOUT_NAMES,
            Math.max(0, LAYOUT_NAMES.indexOf(clickGui.layout.getValue())),
            7.6F,
            i -> clickGui.layout.set(LAYOUT_NAMES.get(i))
        );
        Box box3 = this.cardRow(box, 1);
        float f = this.hover("open key", box3);
        if (f > 0.01F || this.bindingOpenKey) {
            FramePalette.lift(box3.x(), box3.y(), box3.w(), box3.h(), 4.5F * this.scale, this.bindingOpenKey ? 0.08F : 0.05F * f, this.alpha);
        }

        String shortKey = BindComponent.shortKey(clickGui.getKey());
        String text2 = shortKey.isEmpty() ? "None" : shortKey;
        float f2 = FramePalette.keycapWidth(this.bindingOpenKey ? "..." : text2, this.scale);
        FramePalette.label(
            Fonts.sf_medium,
            this.bindingOpenKey ? "Press a key" : "Open key",
            box3.x() + 6.0F * this.scale,
            box3.cy(),
            8.6F * this.scale,
            box3.w() - f2 - 16.0F * this.scale,
            FramePalette.tint(this.bindingOpenKey ? -1 : FramePalette.mix(-1107296257, -1, f), this.alpha)
        );
        FramePalette.keycap(
            this,
            box3.right() - 6.0F * this.scale - f2,
            box3.cy() - 6.5F * this.scale,
            f2,
            13.0F * this.scale,
            text2,
            f,
            this.bindingOpenKey,
            this.scale,
            this.alpha
        );
        this.action(box3, () -> {
            this.bindingOpenKey = !this.bindingOpenKey;
            if (this.bindingOpenKey) {
                GuiSounds.bindStart();
            }
        });

        for (int j = 0; j < booleanSettings.size(); j++) {
            BooleanSetting booleanSetting = booleanSettings.get(j);
            this.switchLine(this.cardRow(box, j + 2), booleanSetting.getName(), booleanSetting.getValue(), () -> booleanSetting.set(!booleanSetting.getValue()));
        }

        boolean introOn = BootState.introOn();
        this.switchLine(this.cardRow(box, booleanSettings.size() + 2), "Boot and close animation", introOn, () -> BootState.setIntroOn(!introOn));
    }

    private Box drawHitImagesCard(float x, float y, float w) {
        List<HitImages.Hovered> hovereds = List.copyOf(HitImages.all());
        float f = 5.0F * this.scale;
        float f2 = w - 20.0F * this.scale;
        int i = Math.max(4, (int)((f2 + f) / (55.0F * this.scale)));
        float w2 = (f2 - (i - 1) * f) / i;
        int i2 = (hovereds.size() + 1 + i - 1) / i;
        Box box = new Box(x, y, w, 30.0F * this.scale + i2 * (w2 + f) + 30.0F * this.scale);
        FramePalette.panel(box, 0.0F, 0.0F, this.scale, this.alpha);
        this.drawCardHeader(box, "G", "Decoration", HitImages.shown() + " on");
        float f3 = box.x() + 10.0F * this.scale;
        float f4 = box.y() + 30.0F * this.scale;

        for (int j = 0; j < hovereds.size(); j++) {
            this.tile(
                hovereds.get(j),
                new Box(f3 + j % i * (w2 + f), f4 + j / i * (w2 + f), w2, w2)
            );
        }

        int i3 = hovereds.size();
        this.addTile(new Box(f3 + i3 % i * (w2 + f), f4 + i3 / i * (w2 + f), w2, w2));
        float f5 = f4 + i2 * (w2 + f) + 7.0F * this.scale;
        float w3 = Fonts.sf_bold.getWidth("Reset place", 8.2F * this.scale) + 26.0F * this.scale;
        float w4 = Fonts.sf_bold.getWidth("Open folder", 8.2F * this.scale) + 26.0F * this.scale;
        Box box2 = new Box(box.right() - 10.0F * this.scale - w3, f5 - 9.0F * this.scale, w3, 18.0F * this.scale);
        Box box3 = new Box(box2.x() - 4.0F * this.scale - w4, box2.y(), w4, 18.0F * this.scale);
        IconGlyphs.draw("#27", f3 + 5.0F * this.scale, f5, 9.0F * this.scale, FramePalette.tint(-1962934273, this.alpha));
        FramePalette.label(
            Fonts.sf_medium,
            "Drag on screen, scroll to resize",
            f3 + 15.0F * this.scale,
            f5,
            8.2F * this.scale,
            box3.x() - f3 - 20.0F * this.scale,
            FramePalette.tint(-1962934273, this.alpha)
        );
        this.button("open folder", box3, "#40", "Open folder", Type.NORMAL, HitImages::openFolder);
        this.button("reset place", box2, "#2", "Reset place", Type.NORMAL, HitImages.shown() == 0 ? null : HitImages::resetPlaces);
        return box;
    }

    private void tile(HitImages.Hovered hovered, Box box) {
        boolean flag2 = hovered.on();
        float f = this.hover(hovered, box);
        float f2 = Math.min(1.0F, this.spring(hovered, flag2));
        int i = FramePalette.mix(352321535, FramePalette.accent(), f2);
        FramePalette.card(box, FramePalette.mix(-1946157056, 402653183, 0.25F * f + 0.5F * f2), i, this.scale, this.alpha);
        float f3 = (6.0F - 1.2F * f) * this.scale;
        this.drawHitImagePreview(
            hovered,
            new Box(box.x() + f3, box.y() + f3, box.w() - f3 * 2.0F, box.h() - f3 * 2.0F),
            0.45F + 0.55F * Math.max(f2, f * 0.6F)
        );
        this.action(box, () -> {
            HitImages.toggle(hovered);
            GuiSounds.toggle(!flag2);
        });
        if (!hovered.builtIn() && f > 0.5F) {
            float w = 12.0F * this.scale;
            this.iconButton(
                "delete " + hovered.name(),
                new Box(box.right() - w - 2.0F * this.scale, box.y() + 2.0F * this.scale, w, w),
                "#38",
                () -> {
                    PopupManager.show(
                        "Delete decoration", "Remove \"" + hovered.name() + "\" from your decorations?", "Delete", () -> HitImages.delete(hovered)
                    );
                }
            );
        }
    }

    private void addTile(Box box) {
        boolean busy = HitImages.busy();
        float f = busy ? 0.0F : this.hover("add decor", box);
        FramePalette.card(box, FramePalette.mix(-1946157056, 402653183, f * 0.5F), 352321535, this.scale, this.alpha);
        int i = FramePalette.tint(FramePalette.mix(-1962934273, -1, f), this.alpha);
        if (busy) {
            FramePalette.center(Fonts.sf_bold, "...", box.cx(), box.cy(), 9.0F * this.scale, i);
        } else {
            IconGlyphs.draw("#31", box.cx(), box.cy() - 4.0F * this.scale, (10.0F + f) * this.scale, i);
            FramePalette.center(Fonts.sf_medium, "Upload", box.cx(), box.cy() + 9.0F * this.scale, 7.0F * this.scale, i);
            this.action(box, () -> {
                GuiSounds.button();
                HitImages.upload(status -> this.setStatus(status, true));
            });
        }
    }

    private void drawHitImagePreview(HitImages.Hovered hovered, Box box, float f) {
        float aspect = hovered.aspect();
        float f2 = Math.min(box.w(), box.h() * aspect);
        float f3 = f2 / aspect;
        Draw2D.texture(hovered.texture(), box.cx() - f2 / 2.0F, box.cy() - f3 / 2.0F, f2, f3, FramePalette.tint(-1, this.alpha * f));
    }

    @Override
    void blur() {
        super.blur();
        this.bindingOpenKey = false;
    }

    @Override
    boolean mouseClicked(float mouseX, float mouseY, int openKey) {
        if (this.bindingOpenKey && openKey >= 2 && openKey <= 7) {
            this.setOpenKey(openKey);
            return true;
        } else {
            return super.mouseClicked(mouseX, mouseY, openKey);
        }
    }

    @Override
    boolean wantsKeyboard() {
        return this.bindingOpenKey || super.wantsKeyboard();
    }

    @Override
    boolean keyPressed(int i) {
        if (!this.bindingOpenKey) {
            return super.keyPressed(i);
        } else {
            if (i == 256) {
                this.bindingOpenKey = false;
            } else {
                this.setOpenKey(i != 261 && i != 259 ? i : -1);
            }

            return true;
        }
    }

    private void setOpenKey(int openKey) {
        ClickGui clickGui = GuiGlass.clickGui();
        if (clickGui != null) {
            clickGui.setKey(openKey);
        }

        this.bindingOpenKey = false;
        if (openKey == -1) {
            GuiSounds.bindReset();
        } else {
            GuiSounds.bindSet();
        }
    }
}
