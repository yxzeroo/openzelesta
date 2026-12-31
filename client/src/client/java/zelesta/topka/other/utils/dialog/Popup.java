package zelesta.topka.other.utils.dialog;

import java.util.ArrayList;
import java.util.List;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import zelesta.topka.other.screen.clickgui.Box;
import zelesta.topka.other.screen.clickgui.FramePalette;
import zelesta.topka.other.utils.animation.Animation;
import zelesta.topka.other.utils.animation.Easings;
import zelesta.topka.other.utils.other.GuiSounds;
import zelesta.topka.other.utils.render.Draw2D;
import zelesta.topka.other.utils.render.font.Fonts;

@Environment(EnvType.CLIENT)
public class Popup {
    private static final float WIDTH = 190.0F;
    private static final float PADDING = 12.0F;
    private static final float BUTTON_HEIGHT = 17.0F;
    private static final float BUTTON_GAP = 5.0F;
    private static final float LINE_GAP = 3.0F;
    private final String title;
    private final String message;
    private final String highlight;
    private final String confirmLabel;
    private final String cancelLabel;
    private final Runnable onConfirm;
    private final Runnable onCancel;
    private final boolean alertOnly;
    private final Animation openAnimation = new Animation();
    private final Animation confirmHover = new Animation();
    private final Animation cancelHover = new Animation();
    private boolean closing;
    private boolean confirmed;
    private Box confirmBox = new Box(0.0F, 0.0F, 0.0F, 0.0F);
    private Box cancelBox = new Box(0.0F, 0.0F, 0.0F, 0.0F);

    Popup(String title, String text7, String highlight, Runnable onConfirm, Runnable onCancel, boolean alertOnly) {
        this(title, text7, highlight, alertOnly ? "OK" : "Yes", "No", onConfirm, onCancel, alertOnly);
    }

    Popup(String title, String text7, String highlight, String confirmLabel, String cancelLabel, Runnable onConfirm, Runnable onCancel, boolean alertOnly) {
        this.title = title;
        this.message = text7 == null ? "" : text7;
        this.highlight = highlight;
        this.confirmLabel = confirmLabel;
        this.cancelLabel = cancelLabel;
        this.onConfirm = onConfirm;
        this.onCancel = onCancel;
        this.alertOnly = alertOnly;
    }

    boolean sameAs(Popup popup) {
        return equalsNullable(this.title, popup.title) && equalsNullable(this.message, popup.message) && equalsNullable(this.highlight, popup.highlight);
    }

    private static boolean equalsNullable(String text6, String text7) {
        return text6 == null ? text7 == null : text6.equals(text7);
    }

    boolean press(float f, float f2) {
        if (this.closing) {
            return false;
        } else if (this.confirmBox.contains(f, f2)) {
            GuiSounds.button();
            this.close(!this.alertOnly);
            return true;
        } else if (!this.alertOnly && this.cancelBox.contains(f, f2)) {
            GuiSounds.button();
            this.close(false);
            return true;
        } else {
            return false;
        }
    }

    void close(boolean confirmed) {
        if (!this.closing) {
            this.closing = true;
            this.confirmed = confirmed;
        }
    }

    boolean isDead() {
        return this.closing && this.openAnimation.get() <= 0.01;
    }

    void finish() {
        Runnable action = this.confirmed ? this.onConfirm : this.onCancel;
        if (action != null) {
            action.run();
        }
    }

    void render(float f, float f2, float f3, float f4, float f5) {
        this.openAnimation.update();
        this.openAnimation.animate(this.closing ? 0.0 : 1.0, this.closing ? 0.18 : 0.24, Easings.IOS, true);
        float f6 = Math.clamp(this.openAnimation.get(), 0.0F, 1.0F);
        if (!(f6 <= 0.01F)) {
            float f7 = Math.min(f5, f / 214.0F);
            float f8 = WIDTH * f7;
            float f9 = PADDING * f7;
            List<Line> list = this.wrapMessage(166.0F);
            float f10 = Fonts.sf_medium.getHeight(8.4F) + 3.0F;
            float f11 = list.size() * f10;
            float f12 = (25.0F + f11 + 8.0F) * f7;
            float f13 = f12 + 33.0F * f7;
            float f14 = (f - f8) / 2.0F;
            float f15 = (f2 - f13) / 2.0F + (1.0F - f6) * 5.0F * f7;
            float f16 = f14 + f8 - f9;
            Draw2D.rect(0.0F, 0.0F, f, f2, FramePalette.tint(1711276032, f6));
            FramePalette.card(f14, f15, f8, f13, FramePalette.menu(), 352321535, f7, f6);
            FramePalette.label(
                Fonts.sf_bold,
                this.title,
                f14 + f9,
                f15 + f9 + 3.0F * f7,
                9.0F * f7,
                f8 - 2.0F * f9,
                FramePalette.tint(-1, f6)
            );
            float f17 = f15 + f9 + 14.0F * f7;

            for (Line helper : list) {
                float f18 = f14 + f9;

                for (Word segment : helper.segments) {
                    Fonts.sf_medium
                        .draw(
                            segment.text,
                            f18,
                            f17,
                            8.4F * f7,
                            FramePalette.tint(segment.highlight ? FramePalette.accent() : -1107296257, f6)
                        );
                    f18 += Fonts.sf_medium.getWidth(segment.text, 8.4F * f7);
                }

                f17 += f10 * f7;
            }

            Draw2D.rect(f14 + f9, f15 + f12, f8 - 2.0F * f9, 0.55F * f7, FramePalette.tint(234881023, f6));
            float y = f15 + f12 + 8.0F * f7;
            float w = Math.max(43.0F, Fonts.sf_bold.getWidth(this.confirmLabel, 8.0F) + 16.0F) * f7;
            this.confirmBox = new Box(f16 - w, y, w, 17.0F * f7);
            if (!this.alertOnly) {
                float w2 = Math.max(43.0F, Fonts.sf_medium.getWidth(this.cancelLabel, 8.0F) + 16.0F) * f7;
                this.cancelBox = new Box(this.confirmBox.x() - 5.0F * f7 - w2, y, w2, 17.0F * f7);
                float f19 = this.hoverProgress(this.cancelHover, this.cancelBox, f3, f4);
                FramePalette.card(this.cancelBox, FramePalette.mix(285212671, 536870911, f19), 352321535, f7, f6);
                FramePalette.center(
                    Fonts.sf_medium,
                    this.cancelLabel,
                    this.cancelBox.cx(),
                    this.cancelBox.cy(),
                    8.0F * f7,
                    FramePalette.tint(FramePalette.mix(-1107296257, -1, f19), f6)
                );
            }

            float f20 = this.hoverProgress(this.confirmHover, this.confirmBox, f3, f4);
            int i = FramePalette.mix(-1052686, -1, f20);
            FramePalette.card(this.confirmBox, i, 352321535, f7, f6);
            FramePalette.center(Fonts.sf_bold, this.confirmLabel, this.confirmBox.cx(), this.confirmBox.cy(), 8.0F * f7, FramePalette.tint(-15198180, f6));
        }
    }

    private float hoverProgress(Animation animation, Box box, float f, float f2) {
        animation.update();
        animation.animate(!this.closing && box.contains(f, f2) ? 1.0 : 0.0, 0.18, Easings.IOS, true);
        return Math.clamp(animation.get(), 0.0F, 1.0F);
    }

    private List<Line> wrapMessage(float f) {
        List<Word> helpers = new ArrayList<>();

        for (String text6 : this.message.split(" ")) {
            if (!text6.isEmpty()) {
                helpers.add(new Word(text6, false));
            }
        }

        if (this.highlight != null && !this.highlight.isEmpty()) {
            helpers.add(new Word(this.highlight, true));
        }

        List<Line> helper2s = new ArrayList<>();
        Line helper2 = new Line();
        float f2 = 0.0F;

        for (Word helper : helpers) {
            float f3 = helper2.isEmpty() ? 0.0F : Fonts.sf_medium.getWidth(" ", 8.4F);
            float width = Fonts.sf_medium.getWidth(helper.text, 8.4F);
            if (!helper2.isEmpty() && f2 + f3 + width > f) {
                helper2s.add(helper2);
                helper2 = new Line();
                f2 = 0.0F;
                f3 = 0.0F;
            }

            f2 += f3 + width;
            String text7 = f3 > 0.0F ? " " + helper.text : helper.text;

            helper2.add(text7, helper.highlight);
        }

        if (!helper2.isEmpty()) {
            helper2s.add(helper2);
        }

        return helper2s;
    }

    @Environment(EnvType.CLIENT)
    private static final class Word {
        final String text;
        final boolean highlight;

        Word(String text6, boolean highlight) {
            this.text = text6;
            this.highlight = highlight;
        }
    }

    @Environment(EnvType.CLIENT)
    private static final class Line {
        final List<Word> segments = new ArrayList<>();

        boolean isEmpty() {
            return this.segments.isEmpty();
        }

        void add(String text6, boolean highlight) {
            this.segments.add(new Word(text6, highlight));
        }
    }
}
