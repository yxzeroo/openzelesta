package zelesta.topka.other.screen.clickgui.component;

import java.util.List;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.MinecraftClient;
import org.lwjgl.glfw.GLFW;
import zelesta.hud.animation.Spring;
import zelesta.topka.features.module.api.settings.impl.ModeSetting;
import zelesta.topka.other.screen.clickgui.Box;
import zelesta.topka.other.screen.clickgui.FramePalette;
import zelesta.topka.other.utils.math.MathUtil;
import zelesta.topka.other.utils.other.GuiSounds;
import zelesta.topka.other.utils.render.Draw2D;
import zelesta.topka.other.utils.render.IconGlyphs;
import zelesta.topka.other.utils.render.ScissorUtil;
import zelesta.topka.other.utils.render.font.Fonts;

@Environment(EnvType.CLIENT)
public final class OptionListComponent extends SettingComponent {
    private static final float TRACK_HEIGHT = 14.5F;
    private static final float THUMB_INSET = 1.1F;
    private static final float OPTION_HEIGHT = 13.5F;
    private final ModeSetting modeSetting;
    private final Spring expandSpring = new Spring(0.0, 0.3, 1.0);
    private final Spring thumbSpring;
    private final Spring headerHover = new Spring(0.0, 0.2, 1.0);
    private boolean expanded;
    private boolean segmentedStyle;
    private long collapseAtNanos;

    public OptionListComponent(ModeSetting modeSetting) {
        super(modeSetting);
        this.modeSetting = modeSetting;
        this.thumbSpring = new Spring(Math.max(0, modeSetting.getIndex()), 0.25, 1.0);
    }

    @Override
    public boolean isExpanded() {
        return this.expanded;
    }

    private boolean fitsSegmented(float f, float f2) {
        List<String> values = this.modeSetting.values;
        if (!this.modeSetting.multiOn() && values.size() >= 2 && values.size() <= 4) {
            float f3 = (f - 2.2F * f2) / values.size();

            for (String text : values) {
                if (Fonts.sf_bold.getWidth(text, 6.8F * f2) > f3 - 5.0F * f2) {
                    return false;
                }
            }

            return true;
        } else {
            return false;
        }
    }

    @Override
    public float render(float lastX, float lastY, float lastWidth, float f, float f2, float f3, float f4, boolean flag2) {
        this.lastX = lastX;
        this.lastY = lastY;
        this.lastWidth = lastWidth;
        this.segmentedStyle = this.fitsSegmented(lastWidth, f4);
        return this.segmentedStyle ? this.renderSegmented(lastX, lastY, lastWidth, f, f2, f3, f4) : this.renderDropdown(lastX, lastY, lastWidth, f, f2, f3, f4);
    }

    private float renderSegmented(float x, float f, float w, float f2, float f3, float f4, float f5) {
        List<String> values = this.modeSetting.values;
        FramePalette.label(
            Fonts.sf_medium, this.modeSetting.getName(), x, f + 6.5F * f5, 8.6F * f5, w, FramePalette.tint(-1107296257, f4)
        );
        float y = f + 12.0F * f5 + 2.0F * f5;
        float h = TRACK_HEIGHT * f5;
        FramePalette.track(new Box(x, y, w, h), f5, f4);
        float f6 = 1.1F * f5;
        float w2 = (w - 2.0F * f6) / values.size();
        int owner = Math.max(0, this.modeSetting.getIndex());
        float f7 = Math.clamp(this.thumbSpring.setOwner(owner).getFloat(), 0.0F, values.size() - 1.0F);
        FramePalette.thumb(new Box(x + f6 + w2 * f7, y + f6, w2, h - 2.0F * f6), f5, f4);

        for (int j = 0; j < values.size(); j++) {
            float f8 = x + f6 + w2 * (j + 0.5F);
            boolean hovered = MathUtil.isHovered(f2, f3, x + f6 + w2 * j, y, w2, h);
            float f9 = Math.max(hovered ? 0.6F : 0.0F, 1.0F - Math.abs(j - f7));
            FramePalette.center(
                Fonts.sf_bold,
                values.get(j),
                f8,
                y + h / 2.0F,
                6.8F * f5,
                FramePalette.tint(FramePalette.mix(-1962934273, -1, f9), f4)
            );
        }

        this.lastHeight = 31.5F * f5;
        return this.lastHeight;
    }

    private int columnCount(float f, float f2) {
        List<String> values = this.modeSetting.values;
        if (values.size() < 6) {
            return 1;
        } else {
            float f3 = f / 2.0F - 24.0F * f2;

            for (String text : values) {
                if (Fonts.sf_medium.getWidth(text, 8.0F * f2) > f3) {
                    return 1;
                }
            }

            return 2;
        }
    }

    private Box headerBox(float f) {
        return new Box(this.lastX, this.lastY + 14.0F * f, this.lastWidth, TRACK_HEIGHT * f);
    }

    private Box optionBox(int i, int i2, float f) {
        Box headerBox = this.headerBox(f);
        float w = (headerBox.w() - 4.0F * f) / i2;
        return new Box(
            headerBox.x() + 2.0F * f + w * (i % i2), headerBox.bottom() + (1.0F + OPTION_HEIGHT * (i / i2)) * f, w, OPTION_HEIGHT * f
        );
    }

    private float renderDropdown(float f, float f2, float f3, float f4, float f5, float f6, float f7) {
        if (this.collapseAtNanos != 0L && System.nanoTime() >= this.collapseAtNanos) {
            this.expanded = false;
            this.collapseAtNanos = 0L;
        }

        float f8 = Math.clamp(this.expandSpring.setOwner(this.expanded ? 1.0 : 0.0).getFloat(), 0.0F, 1.0F);
        List<String> values = this.modeSetting.values;
        int i = this.columnCount(f3, f7);
        int i2 = (values.size() + i - 1) / i;
        float f9 = (i2 * OPTION_HEIGHT + 3.0F) * f7 * f8;
        Box headerBox = this.headerBox(f7);
        float f10 = Math.clamp(this.headerHover.setOwner(!headerBox.contains(f4, f5) && !this.expanded ? 0.0 : 1.0).getFloat(), 0.0F, 1.0F);
        FramePalette.label(
            Fonts.sf_medium, this.modeSetting.getName(), f, f2 + 6.5F * f7, 8.6F * f7, f3, FramePalette.tint(-1107296257, f6)
        );
        Draw2D.rect(headerBox.x(), headerBox.y(), headerBox.w(), headerBox.h() + f9, FramePalette.tint(-1946157056, f6), 4.205F * f7);
        String modeSetting;
        if (this.modeSetting.multiOn() && !this.modeSetting.extra.isEmpty()) {
                        modeSetting = this.modeSetting.getValue() + " +" + this.modeSetting.extra.size();
        } else {
            modeSetting = this.modeSetting.getValue();
        }

        FramePalette.label(
            Fonts.sf_medium, modeSetting, headerBox.x() + 7.0F * f7, headerBox.cy(), 8.0F * f7, headerBox.w() - 22.0F * f7, FramePalette.tint(-1, f6)
        );
        IconGlyphs.chevron(
            headerBox.right() - 9.0F * f7,
            headerBox.cy(),
            7.0F * f7,
            1.0F - 2.0F * f8,
            FramePalette.tint(FramePalette.mix(-1962934273, -1, f10), f6)
        );
        if (f8 > 0.01F) {
            ScissorUtil.enable(headerBox.x(), headerBox.bottom(), headerBox.w(), f9);

            for (int j = 0; j < values.size(); j++) {
                String text4 = values.get(j);
                Box box = this.optionBox(j, i, f7);
                boolean flag2 = this.modeSetting.picked(text4);
                boolean flag3 = box.contains(f4, f5);
                if (flag2) {
                    FramePalette.thumb(box, f7, f6 * f8);
                } else if (flag3) {
                    Draw2D.rect(box.x(), box.y(), box.w(), box.h(), FramePalette.tint(184549375, f6 * f8), 3.5F * f7);
                }

                FramePalette.label(
                    Fonts.sf_medium,
                    text4,
                    box.x() + 5.0F * f7,
                    box.cy(),
                    8.0F * f7,
                    box.w() - 18.0F * f7,
                    FramePalette.tint(!flag2 && !flag3 ? -1962934273 : -1, f6 * f8)
                );
                if (flag2) {
                    IconGlyphs.checkmark(box.right() - 7.0F * f7, box.cy(), 6.5F * f7, FramePalette.tint(-1, f6 * f8));
                }
            }

            ScissorUtil.disable();
        }

        this.lastHeight = 31.5F * f7 + f9;
        return this.lastHeight;
    }

    @Override
    public boolean mouseClicked(float f, float f2, int i, float f3) {
        if (this.segmentedStyle) {
            float f5 = this.lastY + 14.0F * f3;
            if (i == 0 && MathUtil.isHovered(f, f2, this.lastX, f5, this.lastWidth, TRACK_HEIGHT * f3)) {
                List<String> values = this.modeSetting.values;
                float f6 = (this.lastWidth - 2.2F * f3) / values.size();
                int i2 = Math.clamp((long)((int)((f - this.lastX - 1.1F * f3) / f6)), 0, values.size() - 1);
                if (!this.modeSetting.picked(values.get(i2))) {
                    this.modeSetting.set(values.get(i2));
                    GuiSounds.chip(i2, values.size());
                }

                return true;
            } else {
                return false;
            }
        } else if (this.headerBox(f3).contains(f, f2)) {
            if (i == 1) {
                this.modeSetting.set(this.modeSetting.values.get((this.modeSetting.getIndex() + 1) % this.modeSetting.values.size()));
                GuiSounds.button();
                return true;
            } else if (i == 0) {
                this.expanded = !this.expanded;
                GuiSounds.expand(this.expanded);
                return true;
            } else {
                return false;
            }
        } else {
            if (this.expanded && i == 0) {
                List<String> values2 = this.modeSetting.values;
                int i3 = this.columnCount(this.lastWidth, f3);

                for (int j = 0; j < values2.size(); j++) {
                    if (this.optionBox(j, i3, f3).contains(f, f2)) {
                        String text = values2.get(j);
                        if (this.modeSetting.multiOn() && controlDown()) {
                            this.modeSetting.togglePick(text);
                        } else {
                            this.modeSetting.set(text);
                            this.collapseAtNanos = System.nanoTime() + 140000000L;
                        }

                        GuiSounds.button();
                        return true;
                    }
                }

                this.expanded = false;
            }

            return false;
        }
    }

    private static boolean controlDown() {
        long handle = MinecraftClient.getInstance().getWindow().getHandle();
        return GLFW.glfwGetKey(handle, 341) == 1 || GLFW.glfwGetKey(handle, 345) == 1;
    }
}
