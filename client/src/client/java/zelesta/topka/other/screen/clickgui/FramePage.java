package zelesta.topka.other.screen.clickgui;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.DoubleConsumer;
import java.util.function.IntConsumer;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.input.CharInput;
import org.lwjgl.glfw.GLFW;
import zelesta.hud.animation.Spring;
import zelesta.topka.other.utils.other.GuiSounds;
import zelesta.topka.other.utils.render.Draw2D;
import zelesta.topka.other.utils.render.IconGlyphs;
import zelesta.topka.other.utils.render.ScissorUtil;
import zelesta.topka.other.utils.render.font.ClientFont;
import zelesta.topka.other.utils.render.font.Fonts;

@Environment(EnvType.CLIENT)
abstract class FramePage {
    static final float GROUP_H = 22.0F;
    static final float ROW_H = 19.5F;
    static final float GROUP_PAD = 2.5F;
    static final float GAP = 7.0F;
    private final List<Hit> hits = new ArrayList<>();
    private final Map<Object, ControlState> controls = new HashMap<>();
    private Box beginClip;
    private Box box;
    private Box dragBox;
    private UpdateFunction updateFunction;
    private Object draggedSlider;
    private float dragValue;
    private Field helper;
    private Runnable fieldSubmit;
    private float scrollOffset;
    private float scrollTarget;
    private float maxScroll;
    private long frameCount;
    private long openedNanos = System.nanoTime();
    private int groupIndex;
    private float baseAlpha;
    private float endMain;
    protected String status = "";
    private long statusNanos;
    protected boolean error;
    protected boolean inert;
    protected float step;
    protected float scale;
    protected float alpha;
    protected float mouseX;
    protected float mouseY;
    protected Box main;
    protected Box side;
    protected Box head;
    protected Box window;

    final void render(Box window, Box main, Box side, Box head, float mouseX, float mouseY, float scale, float alpha, float step) {
        this.window = window;
        this.main = main;
        this.side = side;
        this.head = head;
        this.mouseX = mouseX;
        this.mouseY = mouseY;
        this.scale = scale;
        this.alpha = alpha;
        this.baseAlpha = alpha;
        this.step = step;
        this.groupIndex = 0;
        this.frameCount++;
        if ((this.frameCount & 63L) == 0L) {
            this.controls.values().removeIf(helper -> this.frameCount - helper.lastFrame > 120L);
        }

        this.scrollOffset = this.scrollOffset + (this.scrollTarget - this.scrollOffset) * FramePalette.glide(step);
        this.hits.clear();
        this.box = null;
        this.beginClip = window;
        this.draw();
    }

    protected abstract void draw();

    abstract String title();

    String icon() {
        return "E";
    }

    boolean sidePanel() {
        return true;
    }

    void opened() {
        this.blur();
        this.toTop();
        this.hits.clear();
        this.status = "";
        this.error = false;
        this.controls.clear();
        this.openedNanos = System.nanoTime();
    }

    protected final float enter(int i) {
        float f = (float)(System.nanoTime() - this.openedNanos) / 1000000.0F - i * 40.0F;
        float f2 = Math.clamp(f / 260.0F, 0.0F, 1.0F);
        float f3 = 1.0F - f2;
        return 1.0F - f3 * f3 * f3;
    }

    protected final float beginMain() {
        float offset = this.listOffset(this.main, this.endMain);
        this.beginClip(this.main);
        return this.main.y() - offset;
    }

    protected final void endMain(float endMain) {
        this.endMain = endMain;
        this.endClip();
    }

    protected final float groupHeight(int i) {
        return (22.0F + ROW_H * i + 2.5F) * this.scale;
    }

    protected final Box openGroup(Box box, String text, String text2, String text3) {
        return this.openGroup(box, text, text2, text3, this.enter(this.groupIndex++));
    }

    protected final Box openGroup(Box box, String text, String text2, String text3, float f) {
        this.alpha = this.baseAlpha * f;
        Box box4 = new Box(box.x(), box.y() + (1.0F - f) * 8.0F * this.scale, box.w(), box.h());
        FramePalette.panel(box4, 0.0F, 0.0F, this.scale, this.alpha);
        float f2 = box4.y() + 22.0F * this.scale / 2.0F + 0.5F * this.scale;
        FramePalette.accentIcon(text, box4.x() + 11.0F * this.scale, f2, 9.4F * this.scale, -1107296257, 0.55F, this.alpha);
        float f3 = text3 == null ? 0.0F : Fonts.sf_medium.getWidth(text3, 7.8F * this.scale);
        FramePalette.label(
            Fonts.sf_bold,
            text2,
            box4.x() + 21.0F * this.scale,
            f2,
            9.4F * this.scale,
            box4.w() - f3 - 32.0F * this.scale,
            FramePalette.tint(-1, this.alpha)
        );
        if (text3 != null) {
            FramePalette.right(Fonts.sf_medium, text3, box4.right() - 8.0F * this.scale, f2, 7.8F * this.scale, FramePalette.tint(-1962934273, this.alpha));
        }

        return box4;
    }

    protected final void closeGroup() {
        this.alpha = this.baseAlpha;
    }

    protected final Box groupRow(Box box, int i) {
        return new Box(box.x() + 2.5F * this.scale, box.y() + (22.0F + ROW_H * i) * this.scale, box.w() - 5.0F * this.scale, ROW_H * this.scale);
    }

    protected final Box groupBody(Box box) {
        return new Box(box.x() + 2.5F * this.scale, box.y() + 22.0F * this.scale, box.w() - 5.0F * this.scale, box.h() - 24.5F * this.scale);
    }

    protected final void rowFill(Object object2, Box box, boolean flag) {
        ControlState helper = this.control(object2, this.hovered(box), flag);
        float f = Math.max(helper.selection, helper.hover * 0.8F);
        if (!(f < 0.02F)) {
            int i = FramePalette.mix(184549375, 402653183, helper.selection);
            Draw2D.roundedWidget(
                box.x(),
                box.y() + 0.8F * this.scale,
                box.w(),
                box.h() - 1.6F * this.scale,
                3.5F * this.scale,
                FramePalette.tint(i, this.alpha * f),
                0
            );
        }
    }

    protected final void rowLabel(String text, Box box, boolean flag, float f) {
        FramePalette.label(
            Fonts.sf_medium,
            text,
            box.x() + 4.2F * this.scale,
            box.cy(),
            8.6F * this.scale,
            f - box.x() - 9.0F * this.scale,
            FramePalette.tint(flag ? -1 : -1107296257, this.alpha)
        );
    }

    protected final Box rowToggle(Object object2, Box box, boolean flag, Runnable action) {
        ControlState helper = this.control(object2, this.hovered(box), false);
        if (helper.toggle == null) {
            helper.toggle = FramePalette.switchSpring(flag);
        }

        Box box4 = new Box(box.right() - 20.5F * this.scale, box.cy() - 4.75F * this.scale, 16.5F * this.scale, 9.5F * this.scale);
        FramePalette.toggle(
            box4.x(), box4.y(), box4.w(), box4.h(), helper.toggle.setOwner(flag ? 1.0 : 0.0).getFloat(), helper.hover, this.scale, this.alpha
        );
        if (action != null) {
            this.action(box4, () -> {
                action.run();
                GuiSounds.toggle(!flag);
            });
        }

        return box4;
    }

    protected final void toggleRow(Box box, String text, boolean flag, Runnable action) {
        this.rowFill(text + "#row", box, false);
        Box box4 = this.rowToggle(text, box, flag, null);
        this.rowLabel(text, box, flag, box4.x());
        this.action(box, () -> {
            action.run();
            GuiSounds.toggle(!flag);
        });
    }

    protected final void iconButton(Object object2, Box box, String text, Runnable action) {
        ControlState helper = this.control(object2, action != null && this.hovered(box), false);
        float f = this.alpha * (action == null ? 0.45F : 1.0F);
        FramePalette.card(box, FramePalette.mix(285212671, 536870911, helper.hover), 352321535, this.scale, f);
        IconGlyphs.draw(
            text,
            box.cx(),
            box.cy(),
            Math.min(9.0F * this.scale, 0.55F * box.h()),
            FramePalette.tint(FramePalette.mix(-1107296257, -1, helper.hover), f)
        );
        if (action != null) {
            this.action(box, () -> {
                GuiSounds.button();
                action.run();
            });
        }
    }

    protected final void sideTitle(String text, String text2) {
        float f = this.side.x() + 10.0F * this.scale;
        float f2 = this.side.w() - 20.0F * this.scale;
        FramePalette.label(Fonts.sf_bold, text, f, this.side.y() + 13.0F * this.scale, 9.0F * this.scale, f2, FramePalette.tint(-1, this.alpha));
        if (text2 != null) {
            FramePalette.label(
                Fonts.sf_regular, text2, f, this.side.y() + 24.0F * this.scale, 7.8F * this.scale, f2, FramePalette.tint(-1962934273, this.alpha)
            );
        }
    }

    protected final Box sideBody() {
        return new Box(
            this.side.x() + 10.0F * this.scale,
            this.side.y() + 38.0F * this.scale,
            this.side.w() - 20.0F * this.scale,
            this.side.h() - 38.0F * this.scale - 36.0F * this.scale
        );
    }

    protected final Box footer(int i, int i2) {
        float f = 4.0F * this.scale;
        Box box = new Box(
            this.side.x() + 8.0F * this.scale, this.side.bottom() - 25.4F * this.scale, this.side.w() - 16.0F * this.scale, 17.0F * this.scale
        );
        float w = (box.w() - f * (i2 - 1)) / i2;
        return new Box(box.x() + (w + f) * i, box.y(), w, box.h());
    }

    protected final void footerLine() {
        Draw2D.rect(
            this.side.x() + 8.0F * this.scale,
            this.side.bottom() - 34.0F * this.scale,
            this.side.w() - 16.0F * this.scale,
            0.55F * this.scale,
            FramePalette.tint(234881023, this.alpha)
        );
    }

    protected final void sectionLabel(String text, float f, float f2, float f3) {
        FramePalette.label(Fonts.sf_bold, text, f, f2, 6.4F * this.scale, f3, FramePalette.tint(-1962934273, this.alpha));
    }

    protected final void infoRow(String text, String text2, Box box) {
        FramePalette.label(Fonts.sf_regular, text, box.x(), box.cy(), 8.6F * this.scale, box.w() * 0.5F, FramePalette.tint(-1107296257, this.alpha));
        String text3 = Fonts.sf_medium.fit(text2, 8.4F * this.scale, box.w() * 0.5F - 4.0F * this.scale);
        FramePalette.right(Fonts.sf_medium, text3, box.right(), box.cy(), 8.4F * this.scale, FramePalette.tint(-1, this.alpha));
    }

    protected final void emptyCard(Box box, String text, String text2, String text3) {
        Box groupBody = this.groupBody(box);
        IconGlyphs.draw(text, groupBody.cx(), groupBody.y() + 13.0F * this.scale, 11.0F * this.scale, FramePalette.tint(-1962934273, 0.8F * this.alpha));
        FramePalette.center(
            Fonts.sf_medium,
            Fonts.sf_medium.fit(text2, 8.4F * this.scale, groupBody.w() - 8.0F * this.scale),
            groupBody.cx(),
            groupBody.y() + 28.0F * this.scale,
            8.4F * this.scale,
            FramePalette.tint(-1107296257, this.alpha)
        );
        FramePalette.center(
            Fonts.sf_regular,
            Fonts.sf_regular.fit(text3, 7.8F * this.scale, groupBody.w() - 8.0F * this.scale),
            groupBody.cx(),
            groupBody.y() + 39.0F * this.scale,
            7.8F * this.scale,
            FramePalette.tint(-1962934273, this.alpha)
        );
    }

    protected final void toTop() {
        this.scrollOffset = this.scrollTarget = 0.0F;
    }

    protected final float listOffset(Box box, float f) {
        this.box = box;
        this.maxScroll = Math.max(0.0F, f - box.h());
        this.scrollTarget = Math.min(this.scrollTarget, this.maxScroll);
        this.scrollOffset = Math.min(this.scrollOffset, this.maxScroll);
        FramePalette.scrollbar(box, f, this.scrollOffset, this.maxScroll, this.scale, this.alpha);
        return this.scrollOffset;
    }

    protected final void beginClip(Box beginClip) {
        this.beginClip = beginClip;
        ScissorUtil.enable(beginClip.x(), beginClip.y(), beginClip.w(), beginClip.h());
    }

    protected final void endClip() {
        ScissorUtil.disable();
        this.beginClip = this.window;
    }

    protected final void action(Box box, Runnable run) {
        if (!this.inert) {
            float x = Math.max(box.x(), this.beginClip.x());
            float y = Math.max(box.y(), this.beginClip.y());
            float w = Math.min(box.right(), this.beginClip.right()) - x;
            float h = Math.min(box.bottom(), this.beginClip.bottom()) - y;
            if (w > 0.0F && h > 0.0F) {
                this.hits.add(new Hit(new Box(x, y, w, h), run));
            }
        }
    }

    protected final boolean hovered(Box box) {
        return !this.inert && box.contains(this.mouseX, this.mouseY) && this.beginClip.contains(this.mouseX, this.mouseY);
    }

    protected final float hover(Object object2, Box box) {
        return this.control(object2, this.hovered(box), false).hover;
    }

    private ControlState control(Object object2, boolean flag, boolean flag2) {
        ControlState ifAbsent = this.controls.computeIfAbsent(object2, object3 -> new ControlState());
        ifAbsent.hover = ifAbsent.hover + ((flag ? 1.0F : 0.0F) - ifAbsent.hover) * this.step;
        ifAbsent.selection = ifAbsent.selection + ((flag2 ? 1.0F : 0.0F) - ifAbsent.selection) * this.step;
        ifAbsent.lastFrame = this.frameCount;
        return ifAbsent;
    }

    protected final void tile(Object object2, Box box, boolean flag) {
        ControlState helper = this.control(object2, this.hovered(box), flag);
        int i = FramePalette.mix(FramePalette.mix(1241513984, 184549375, helper.hover), 402653183, helper.selection);
        int i2 = FramePalette.mix(352321535, 1040187391, helper.selection);
        FramePalette.card(box, i, i2, this.scale, this.alpha);
    }

    protected final void segmented(Object object2, Box box, List<String> texts, int owner, IntConsumer intConsumer) {
        this.segmented(object2, box, texts, owner, 8.0F, intConsumer);
    }

    protected final void segmented(Object object2, Box box, List<String> texts, int owner, float f, IntConsumer intConsumer) {
        ControlState helper = this.control(object2, false, false);
        if (helper.segment == null) {
            helper.segment = new Spring(owner, 0.25, 1.0);
        }

        float f2 = Math.clamp(helper.segment.setOwner(owner).getFloat(), 0.0F, texts.size() - 1.0F);
        float f3 = 1.1F * this.scale;
        float w = (box.w() - 2.0F * f3) / texts.size();
        FramePalette.track(box, this.scale, this.alpha);
        FramePalette.thumb(new Box(box.x() + f3 + f2 * w, box.y() + f3, w, box.h() - 2.0F * f3), this.scale, this.alpha);

        for (int j = 0; j < texts.size(); j++) {
            int i2 = j;
            Box box4 = new Box(box.x() + f3 + j * w, box.y(), w, box.h());
            float f4 = Math.max(this.hovered(box4) ? 0.6F : 0.0F, 1.0F - Math.abs(j - f2));
            String text = Fonts.sf_bold.fit(texts.get(j), f * this.scale, w - 4.0F * this.scale);
            FramePalette.center(
                Fonts.sf_bold,
                text,
                box4.cx(),
                box4.cy(),
                f * this.scale,
                FramePalette.tint(FramePalette.mix(-1962934273, -1, f4), this.alpha)
            );
            if (i2 != owner) {
                this.action(box4, () -> {
                    GuiSounds.button();
                    intConsumer.accept(i2);
                });
            }
        }
    }

    protected final void button(Object object2, Box box, String text, String text2, Type type, Runnable action) {
        ControlState helper = this.control(object2, action != null && this.hovered(box), false);
        float f = this.alpha * (action == null ? 0.45F : 1.0F);

        int i = switch (type) {
            case NORMAL -> FramePalette.mix(-1107296257, -1, helper.hover);
            case PRIMARY -> FramePalette.onAccent();
            case DANGER -> -38045;
        };
        if (type == Type.PRIMARY) {
            FramePalette.lit(box.x(), box.y(), box.w(), box.h(), 6.0F * this.scale, f);
            FramePalette.lift(box.x(), box.y(), box.w(), box.h(), 6.0F * this.scale, 0.14F * helper.hover, f);
            FramePalette.rim(box.x(), box.y(), box.w(), box.h(), 6.0F * this.scale, 352321535, f);
        } else {
            FramePalette.card(box, FramePalette.mix(285212671, 536870911, helper.hover), 352321535, this.scale, f);
        }

        ClientFont sf_bold = Fonts.sf_bold;
        float f2 = 8.2F * this.scale;
        float f3 = text == null ? 0.0F : 9.4F * this.scale;
        float f4 = text != null && !text2.isEmpty() ? 3.6F * this.scale : 0.0F;
        String text3 = sf_bold.fit(text2, f2, box.w() - f3 - f4 - 8.0F * this.scale);
        float f5 = f3 + f4 + sf_bold.getWidth(text3, f2);
        float f6 = box.cx() - f5 / 2.0F;
        if (text != null) {
            IconGlyphs.draw(text, f6 + f3 / 2.0F, box.cy(), f3, FramePalette.tint(i, f));
        }

        sf_bold.draw(text3, f6 + f3 + f4, FramePalette.capY(sf_bold, box.cy(), f2), f2, FramePalette.tint(i, f));
        if (action != null) {
            this.action(box, () -> {
                GuiSounds.button();
                action.run();
            });
        }
    }

    protected final void field(Box box, Field helper, String text, String text2, Runnable fieldSubmit) {
        boolean flag = this.helper == helper;
        helper.focus = helper.focus + ((flag ? 1.0F : (this.hovered(box) ? 0.35F : 0.0F)) - helper.focus) * this.step;
        int i = FramePalette.mix(352321535, FramePalette.accent(), flag ? 0.85F * helper.focus : 0.0F);
        FramePalette.card(box, FramePalette.mix(-1946157056, 184549375, 0.25F * helper.focus), i, this.scale, this.alpha);
        float f = box.x() + (text2 == null ? 6.0F : 16.0F) * this.scale;
        if (text2 != null) {
            IconGlyphs.draw(text2, box.x() + 8.5F * this.scale, box.cy(), 7.5F * this.scale, FramePalette.tint(flag ? -1 : -1962934273, this.alpha));
        }

        float f2 = box.right() - 6.0F * this.scale - f;
        float f3 = 8.0F * this.scale;
        ClientFont sf_regular = Fonts.sf_regular;
        if (helper.text.isEmpty() && !flag) {
            FramePalette.label(sf_regular, text, f, box.cy(), f3, f2, FramePalette.tint(1728053247, this.alpha));
        } else {
            float width = sf_regular.getWidth(helper.text.substring(0, helper.cursor), f3);
            float f4 = Math.max(0.0F, (flag ? width : sf_regular.getWidth(helper.text, f3)) - f2 + this.scale);
            ScissorUtil.enable(f, box.y() + this.scale, f2, box.h() - 2.0F * this.scale);
            if (flag && helper.selected) {
                Draw2D.rect(
                    f,
                    box.cy() - 4.5F * this.scale,
                    Math.min(f2, sf_regular.getWidth(helper.text, f3)),
                    9.0F * this.scale,
                    FramePalette.tint(1090519039, this.alpha),
                    1.5F * this.scale
                );
            }

            sf_regular.draw(helper.text, f - f4, FramePalette.capY(sf_regular, box.cy(), f3), f3, FramePalette.tint(-1, this.alpha));
            if (flag && !helper.selected && (System.nanoTime() - helper.changed) / 500000000L % 2L == 0L) {
                Draw2D.rect(
                    f + width - f4,
                    box.cy() - 4.5F * this.scale,
                    0.7F * this.scale,
                    9.0F * this.scale,
                    FramePalette.tint(-1, this.alpha),
                    0.35F * this.scale
                );
            }

            ScissorUtil.disable();
        }

        this.action(box, () -> {
            this.helper = helper;
            this.fieldSubmit = fieldSubmit;
            helper.cursor = helper.text.length();
            helper.selected = !helper.text.isEmpty();
            helper.changed = System.nanoTime();
            GuiSounds.editStart();
        });
    }

    protected final float slider(Box box, String draggedSlider, String text, float previousPosition, DoubleConsumer doubleConsumer) {
        FramePalette.label(
            Fonts.sf_regular,
            draggedSlider,
            box.x(),
            box.y() + 6.5F * this.scale,
            8.6F * this.scale,
            box.w() - 40.0F * this.scale,
            FramePalette.tint(-1107296257, this.alpha)
        );
        FramePalette.right(Fonts.sf_medium, text, box.right(), box.y() + 6.5F * this.scale, 8.4F * this.scale, FramePalette.tint(-1, this.alpha));
        Box dragBox = new Box(box.x() + 3.5F * this.scale, box.y() + 14.0F * this.scale, box.w() - 7.0F * this.scale, 9.0F * this.scale);
        boolean flag = draggedSlider.equals(this.draggedSlider);
        ControlState helper = this.control(draggedSlider, this.hovered(box), false);
        if (helper.slider == null) {
            helper.slider = new Spring(previousPosition, 0.2, 1.0);
        }

        float f2 = Math.clamp(helper.slider.setOwner(flag ? this.dragValue : previousPosition).getFloat(), 0.0F, 1.0F);
        if (helper.grab == null) {
            helper.grab = FramePalette.grabSpring();
        }

        FramePalette.sliderTrack(
            dragBox.x(), dragBox.cy(), dragBox.w(), f2, helper.hover, helper.grab.setOwner(flag ? 1.0 : 0.0).getFloat(), this.scale, this.alpha
        );
        this.action(dragBox, () -> {
            this.draggedSlider = draggedSlider;
            GuiSounds.sliderGrab();
            this.beginDrag(dragBox, (dragValue, f4) -> {
                this.dragValue = dragValue;
                doubleConsumer.accept(dragValue);
            });
        });
        return f2;
    }

    protected final void draggable(Box dragBox, UpdateFunction updateFunction) {
        this.action(dragBox, () -> this.beginDrag(dragBox, updateFunction));
    }

    private void beginDrag(Box dragBox, UpdateFunction updateFunction) {
        this.dragBox = dragBox;
        this.updateFunction = updateFunction;
        this.updateDrag(this.mouseX, this.mouseY);
    }

    protected final void showStatus(Box box) {
        if (!this.status.isEmpty()) {
            float f = (float)(System.nanoTime() - this.statusNanos) / 1000000.0F;
            if (f > 4000.0F) {
                this.status = "";
            } else {
                float f2 = Math.clamp((4000.0F - f) / 400.0F, 0.0F, 1.0F);
                FramePalette.label(
                    Fonts.sf_medium,
                    this.status,
                    box.x(),
                    box.cy(),
                    7.8F * this.scale,
                    box.w(),
                    FramePalette.tint(this.error ? -38045 : -10826874, this.alpha * f2)
                );
            }
        }
    }

    protected final void setStatus(String status, boolean error) {
        this.status = status;
        this.error = error;
        this.statusNanos = System.nanoTime();
    }

    boolean mouseClicked(float mouseX, float mouseY, int i) {
        if (i != 0) {
            return false;
        } else {
            this.blur();

            for (int j = this.hits.size() - 1; j >= 0; j--) {
                Hit data = this.hits.get(j);
                if (data.hit().contains(mouseX, mouseY)) {
                    float mx = this.mouseX;
                    float my = this.mouseY;
                    this.mouseX = mouseX;
                    this.mouseY = mouseY;

                    try {
                        data.run().run();
                    } finally {
                        this.mouseX = mx;
                        this.mouseY = my;
                    }

                    return true;
                }
            }

            return false;
        }
    }

    boolean mouseDragged(float f, float f2) {
        if (this.updateFunction == null) {
            return false;
        } else {
            this.updateDrag(f, f2);
            return true;
        }
    }

    private void updateDrag(float f, float f2) {
        this.updateFunction
            .update(
                Math.clamp((f - this.dragBox.x()) / this.dragBox.w(), 0.0F, 1.0F),
                Math.clamp((f2 - this.dragBox.y()) / this.dragBox.h(), 0.0F, 1.0F)
            );
    }

    void mouseReleased(int i) {
        if (i == 0) {
            if (this.draggedSlider != null) {
                GuiSounds.sliderRelease();
            }

            this.endDrag();
        }
    }

    boolean scroll(float f, float f2, float f3) {
        if (this.box != null && this.box.contains(f, f2)) {
            this.scrollTarget = Math.clamp(this.scrollTarget - f3 * 40.0F * this.scale, 0.0F, this.maxScroll);
            return true;
        } else {
            return false;
        }
    }

    void blur() {
        this.helper = null;
        this.fieldSubmit = null;
        this.endDrag();
    }

    private void endDrag() {
        this.updateFunction = null;
        this.draggedSlider = null;
    }

    boolean wantsKeyboard() {
        return this.helper != null;
    }

    boolean keyPressed(int i) {
        Field helper = this.helper;
        if (helper == null) {
            return false;
        } else {
            boolean controlDown2 = controlDown();
            if (controlDown2 && i == 65) {
                helper.selected = true;
            } else if (controlDown2 && i == 86) {
                helper.insert(MinecraftClient.getInstance().keyboard.getClipboard());
            } else {
                switch (i) {
                    case 256:
                        this.blur();
                        break;
                    case 257:
                    case 335:
                        Runnable fieldSubmit = this.fieldSubmit;
                        this.blur();
                        if (fieldSubmit != null) {
                            fieldSubmit.run();
                        }
                        break;
                    case 259:
                    case 261:
                        if (helper.selected) {
                            helper.set("");
                        } else if (i == 259 && helper.cursor > 0) {
                            int cursor = helper.text.offsetByCodePoints(helper.cursor, -1);
                            helper.text = helper.text.substring(0, cursor) + helper.text.substring(helper.cursor);
                            helper.cursor = cursor;
                        } else if (i == 261 && helper.cursor < helper.text.length()) {
                            helper.text = helper.text.substring(0, helper.cursor)
                                + helper.text.substring(helper.text.offsetByCodePoints(helper.cursor, 1));
                        }

                        GuiSounds.erase();
                        break;
                    case 262:
                        helper.cursor = helper.cursor < helper.text.length() ? helper.text.offsetByCodePoints(helper.cursor, 1) : helper.cursor;
                        break;
                    case 263:
                        helper.cursor = helper.cursor > 0 ? helper.text.offsetByCodePoints(helper.cursor, -1) : 0;
                        break;
                    case 268:
                        helper.cursor = 0;
                        break;
                    case 269:
                        helper.cursor = helper.text.length();
                        break;
                    default:
                        return true;
                }
            }

            if (!controlDown2) {
                helper.selected = false;
            }

            helper.changed = System.nanoTime();
            return true;
        }
    }

    boolean charTyped(CharInput charInput) {
        if (this.helper != null && charInput.isValidChar()) {
            this.helper.insert(charInput.asString());
            GuiSounds.type();
            return true;
        } else {
            return false;
        }
    }

    static boolean controlDown() {
        long handle = MinecraftClient.getInstance().getWindow().getHandle();
        return GLFW.glfwGetKey(handle, 341) == 1 || GLFW.glfwGetKey(handle, 345) == 1;
    }

    @Environment(EnvType.CLIENT)
    private record Hit(Box hit, Runnable run) {
    }

    @Environment(EnvType.CLIENT)
    static final class Field {
        String text = "";
        final int limit;
        int cursor;
        boolean selected;
        long changed;
        float focus;

        Field(int limit) {
            this.limit = limit;
        }

        void set(String text2) {
            this.text = text2;
            this.cursor = text2.length();
            this.selected = false;
        }

        void insert(String text2) {
            String text3 = this.selected ? "" : this.text.substring(0, this.cursor);
            String text4 = this.selected ? "" : this.text.substring(this.cursor);
            String text5 = text2.replaceAll("[\\p{Cntrl}]", "");
            int i = this.limit - text3.codePointCount(0, text3.length()) - text4.codePointCount(0, text4.length());
            int i2 = Math.min(i, text5.codePointCount(0, text5.length()));
            if (i2 >= 1) {
                String text6 = text5.substring(0, text5.offsetByCodePoints(0, i2));
                this.text = text3 + text6 + text4;
                this.cursor = text3.length() + text6.length();
                this.selected = false;
                this.changed = System.nanoTime();
            }
        }
    }

    @Environment(EnvType.CLIENT)
    final class ColumnFlow {
        private final float leftX;
        private final float rightX;
        private final float columnWidth;
        private final float spacing = 7.0F * FramePage.this.scale;
        private final float startY;
        private float leftY;
        private float rightY;

        ColumnFlow(Box box, float startY) {
            this.leftX = box.x();
            this.columnWidth = (box.w() - this.spacing) / 2.0F;
            this.rightX = this.leftX + this.columnWidth + this.spacing;
            this.startY = startY;
            this.leftY = this.rightY = startY;
        }

        Box next(float h) {
            boolean flag = this.leftY <= this.rightY;
            Box box = new Box(flag ? this.leftX : this.rightX, flag ? this.leftY : this.rightY, this.columnWidth, h);
            if (flag) {
                this.leftY = this.leftY + (h + this.spacing);
            } else {
                this.rightY = this.rightY + (h + this.spacing);
            }

            return box;
        }

        Box full(float h) {
            float y = Math.max(this.leftY, this.rightY);
            this.leftY = this.rightY = y + h + this.spacing;
            return new Box(this.leftX, y, this.columnWidth * 2.0F + this.spacing, h);
        }

        float height() {
            return Math.max(0.0F, Math.max(this.leftY, this.rightY) - this.startY - this.spacing);
        }
    }

    @Environment(EnvType.CLIENT)
    private static final class ControlState {
        float hover;
        float selection;
        long lastFrame;
        Spring toggle;
        Spring segment;
        Spring slider;
        Spring grab;
    }

    @Environment(EnvType.CLIENT)
    static enum Type {
        NORMAL,
        PRIMARY,
        DANGER;
    }

    @FunctionalInterface
    @Environment(EnvType.CLIENT)
    interface UpdateFunction {
        void update(float f, float f2);
    }
}
