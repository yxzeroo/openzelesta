package zelesta.topka.other.screen.clickgui.component;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import zelesta.hud.animation.Spring;
import zelesta.topka.features.module.api.settings.impl.BooleanSetting;
import zelesta.topka.features.module.api.settings.impl.MultiBooleanSetting;
import zelesta.topka.other.screen.clickgui.FramePalette;
import zelesta.topka.other.utils.math.MathUtil;
import zelesta.topka.other.utils.other.GuiSounds;
import zelesta.topka.other.utils.render.IconGlyphs;
import zelesta.topka.other.utils.render.ScissorUtil;
import zelesta.topka.other.utils.render.font.Fonts;

@Environment(EnvType.CLIENT)
public final class ModeComponent extends SettingComponent {
    private static final float CHIP_HEIGHT = 15.4F;
    private static final float CHIP_GAP = 4.5F;
    private static final int COLLAPSE_THRESHOLD = 12;
    private final MultiBooleanSetting multiBooleanSetting;
    private final Map<BooleanSetting, Spring> chipSprings = new IdentityHashMap<>();
    private final Spring expandSpring = new Spring(0.0, 0.3, 1.0);
    private final List<Chip> chips = new ArrayList<>();
    private boolean expanded;
    private float chipsTop;
    private float chipsHeight;

    public ModeComponent(MultiBooleanSetting multiBooleanSetting) {
        super(multiBooleanSetting);
        this.multiBooleanSetting = multiBooleanSetting;
    }

    @Override
    public boolean isExpanded() {
        return this.expanded;
    }

    private boolean isCollapsible() {
        return this.multiBooleanSetting.getValues().size() > COLLAPSE_THRESHOLD;
    }

    @Override
    public float render(float lastX, float lastY, float lastWidth, float f, float f2, float f3, float f4, boolean flag) {
        this.lastX = lastX;
        this.lastY = lastY;
        this.lastWidth = lastWidth;
        int i = 0;

        for (BooleanSetting booleanSetting : this.multiBooleanSetting.getValues()) {
            if (booleanSetting.getValue()) {
                i++;
            }
        }

        boolean isCollapsible = this.isCollapsible();
        float f6 = (isCollapsible ? 18.8F : 14.0F) * f4;
        float f7 = lastY + (isCollapsible ? f6 / 2.0F : 6.5F * f4);
        String text = i + " of " + this.multiBooleanSetting.getValues().size();
        float f8 = lastX + lastWidth - (isCollapsible ? 12.0F * f4 : 0.0F);
        FramePalette.right(Fonts.sf_regular, text, f8, f7, 7.8F * f4, FramePalette.tint(-1962934273, f3));
        FramePalette.label(
            Fonts.sf_medium,
            this.multiBooleanSetting.getName(),
            lastX,
            f7,
            8.6F * f4,
            f8 - Fonts.sf_regular.getWidth(text, 7.8F * f4) - lastX - 6.0F * f4,
            FramePalette.tint(-1107296257, f3)
        );
        if (isCollapsible) {
            boolean hovered = MathUtil.isHovered(f, f2, lastX, lastY, lastWidth, f6);
            IconGlyphs.draw(
                this.expanded ? "#32" : "#33",
                lastX + lastWidth - 4.0F * f4,
                f7,
                7.0F * f4,
                FramePalette.tint(hovered ? -1 : -1962934273, f3)
            );
        }

        float f9 = isCollapsible ? Math.clamp(this.expandSpring.setOwner(this.expanded ? 1.0 : 0.0).getFloat(), 0.0F, 1.0F) : 1.0F;
        this.chips.clear();
        float x = lastX;
        float y = lastY + f6;
        float f10 = CHIP_HEIGHT * f4;

        for (BooleanSetting option : this.multiBooleanSetting.getValues()) {
            float w = Math.min(lastWidth, Fonts.sf_medium.getWidth(option.getName(), 8.0F * f4) + 20.0F * f4);
            if (x > lastX && x + w > lastX + lastWidth) {
                x = lastX;
                y += f10 + 4.5F * f4;
            }

            this.chips.add(new Chip(option, x, y, w));
            x += w + 4.5F * f4;
        }

        float f11 = this.chips.isEmpty() ? 0.0F : y + f10 - (lastY + f6);
        this.chipsTop = lastY + f6;
        this.chipsHeight = f11 * f9;
        if (f9 > 0.01F) {
            ScissorUtil.enable(lastX - f4, this.chipsTop, lastWidth + 2.0F * f4, this.chipsHeight + f4);

            for (Chip data : this.chips) {
                this.drawChip(data, f, f2, f3 * f9, f4);
            }

            ScissorUtil.disable();
        }

        this.lastHeight = f6 + this.chipsHeight + 3.0F * f4;
        return this.lastHeight;
    }

    private void drawChip(Chip data, float f, float f2, float f3, float f4) {
        float f5 = CHIP_HEIGHT * f4;
        boolean option = data.option.getValue();
        boolean hovered = MathUtil.isHovered(f, f2, data.x, data.y, data.w, f5);
        float floatValue = this.chipSprings
            .computeIfAbsent(data.option, booleanSetting -> new Spring(option ? 1.0 : 0.0, 0.22, 0.9))
            .setOwner(option ? 1.0 : 0.0)
            .getFloat();
        FramePalette.card(
            data.x,
            data.y,
            data.w,
            f5,
            FramePalette.mix(hovered ? 285212671 : 100663295, 570425343, floatValue),
            FramePalette.mix(218103807, 620756991, floatValue),
            f4,
            f3
        );
        float f6 = 7.6F * f4;
        FramePalette.checkbox(data.x + 4.0F * f4, data.y + (f5 - f6) / 2.0F, f6, floatValue, hovered ? 1.0F : 0.0F, f4, f3);
        FramePalette.label(
            Fonts.sf_medium,
            data.option.getName(),
            data.x + 15.0F * f4,
            data.y + f5 / 2.0F,
            8.0F * f4,
            data.w - 18.0F * f4,
            FramePalette.tint(FramePalette.mix(hovered ? -1107296257 : -1962934273, -1, floatValue), f3)
        );
    }

    @Override
    public boolean mouseClicked(float f, float f2, int i, float f3) {
        if (i != 0) {
            return false;
        } else if (this.isCollapsible() && MathUtil.isHovered(f, f2, this.lastX, this.lastY, this.lastWidth, 18.8F * f3)) {
            this.expanded = !this.expanded;
            GuiSounds.expand(this.expanded);
            return true;
        } else if (!(f2 < this.chipsTop) && !(f2 > this.chipsTop + this.chipsHeight)) {
            for (Chip data : this.chips) {
                if (MathUtil.isHovered(f, f2, data.x, data.y, data.w, CHIP_HEIGHT * f3)) {
                    data.option.set(!data.option.getValue());
                    GuiSounds.chipMulti(data.option.getValue());
                    return true;
                }
            }

            return false;
        } else {
            return false;
        }
    }

    @Environment(EnvType.CLIENT)
    private record Chip(BooleanSetting option, float x, float y, float w) {
    }
}
