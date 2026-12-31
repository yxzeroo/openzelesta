package zelesta.topka.other.screen;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.input.CharInput;
import net.minecraft.client.input.KeyInput;
import net.minecraft.item.ItemStack;
import net.minecraft.text.Text;
import org.joml.Matrix3x2fStack;
import zelesta.engine.Client;
import zelesta.topka.other.inventorypreset.InventoryPreset;
import zelesta.topka.other.inventorypreset.InventoryPresetManager;
import zelesta.topka.other.utils.animation.Easings;
import zelesta.topka.other.utils.animation.Stepper;
import zelesta.topka.other.utils.animation.satoshi.Animation;
import zelesta.topka.other.utils.animation.satoshi.Direction;
import zelesta.topka.other.utils.animation.satoshi.EaseAnimation;
import zelesta.topka.other.utils.annotation.IMinecraft;
import zelesta.topka.other.utils.colors.ColorUtil;
import zelesta.topka.other.utils.math.MathUtil;
import zelesta.topka.other.utils.render.Render2D;
import zelesta.topka.other.utils.render.RenderUtil;
import zelesta.topka.other.utils.render.ScissorUtil;
import zelesta.topka.other.utils.render.font.ClientFont;
import zelesta.topka.other.utils.render.font.Fonts;

@Environment(EnvType.CLIENT)
public final class InventoryPresetScreen extends Screen implements IMinecraft {
    private final Stepper stepper = new Stepper();
    private static final float PANEL_WIDTH = 400.0F;
    private static final float PANEL_HEIGHT = 250.0F;
    private static final float LIST_WIDTH = 160.0F;
    private static final float ROW_HEIGHT = 18.0F;
    private static final float ROW_GAP = 3.0F;
    private static final float SLOT_SPACING = 19.0F;
    private static final float FONT_SIZE = 6.5F;
    private static final float TEXT_PADDING = 6.0F;
    private final Screen parent;
    private final List<Area> rowAreas = new ArrayList<>();
    private final Map<String, Animation> animations = new HashMap<>();
    private final zelesta.topka.other.utils.animation.Animation openAnimation = new zelesta.topka.other.utils.animation.Animation();
    private String nameInput = "";
    private boolean inputFocused;
    private float scroll;
    private float scrollTarget;
    private float maxScroll;
    private float uiScale = 1.0F;
    private float panelX;
    private float panelY;
    private float mouseX;
    private float mouseY;
    private InventoryPreset inventoryPreset;

    public InventoryPresetScreen(Screen screen) {
        super(Text.literal("Preset manager"));
        this.parent = screen;
    }

    private InventoryPresetManager presetManager() {
        return Client.get().inventoryPresetManager();
    }

    @Override
    protected void init() {
        this.openAnimation.set(0.0);
        this.openAnimation.animate(1.0, 0.42F, Easings.IOS);
    }

    @Override
    public void renderBackground(DrawContext context, int mouseX, int mouseY, float deltaTicks) {
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float deltaTicks) {
        float f = 2.0F;
        float scaleFactor = mc.getWindow().getScaleFactor();
        this.uiScale = f / scaleFactor;
        float f2 = mc.getWindow().getScaledWidth() / this.uiScale;
        float f3 = mc.getWindow().getScaledHeight() / this.uiScale;
        this.mouseX = mouseX / this.uiScale;
        this.mouseY = mouseY / this.uiScale;
        this.openAnimation.update();
        float animation = this.openAnimation.get();
        this.scroll = this.stepper.step(this.scroll, this.scrollTarget, 12.0F);
        this.panelX = f2 / 2.0F - 200.0F;
        this.panelY = f3 / 2.0F - 125.0F + (1.0F - animation) * 30.0F;
        Render2D.beginOverlay();
        RenderUtil.Shapes.rect(0.0F, 0.0F, f2, f3, ColorUtil.getColor(0, 0.6F * animation));
        RenderUtil.Shapes.glow(this.panelX, this.panelY, 400.0F, 249.5F, ColorUtil.getColor(0, 0.15F * animation), 8.0F, 15.0F, 1.0F);
        RenderUtil.Blur.blur(
            this.panelX,
            this.panelY,
            400.0F,
            250.0F,
            animation,
            8.0F,
            ColorUtil.multAlpha(ColorUtil.multDark(ColorUtil.background(), 0.6F), animation)
        );
        RenderUtil.Shapes.outline(
            this.panelX, this.panelY, 400.0F, 250.0F, 0.5F, ColorUtil.replAlpha(ColorUtil.client(), animation * 0.35F), 8.0F
        );
        ClientFont sf_regular = Fonts.sf_regular;
        RenderUtil.Shapes.rect(this.panelX + 160.0F, this.panelY + 8.0F, 0.5F, 234.0F, ColorUtil.getColor(255, 0.05F * animation), 1.0F);
        Fonts.icon.draw("P", this.panelX + 10.0F, this.panelY + 12.5F, 7.0F, ColorUtil.multAlpha(ColorUtil.client(), animation));
        sf_regular.draw("Inventory presets", this.panelX + 22.0F, this.panelY + 11.5F, 7.0F, ColorUtil.getColor(200, animation));
        sf_regular.draw("Preview", this.panelX + 160.0F + 12.0F, this.panelY + 11.5F, 7.0F, ColorUtil.getColor(200, animation));
        float x = this.panelX + 10.0F;
        float w = 140.0F;
        float f5 = this.panelY + 28.0F;
        this.drawNameInput(sf_regular, x, f5, w, animation);
        float f6 = f5 + 16.0F + 3.0F;
        boolean flag2 = this.drawButton(sf_regular, "Save current", x, f6, w, animation, true);
        this.rowAreas.clear();
        List<InventoryPreset> presets = this.presetManager().presets();
        float f7 = f6 + 16.0F + 6.0F;
        float f8 = this.panelY + 250.0F - 32.0F - f7;
        this.maxScroll = Math.max(0.0F, presets.size() * 21.0F - f8);
        this.scrollTarget = MathUtil.clamp(this.scrollTarget, 0.0F, this.maxScroll);
        ScissorUtil.enable(x, f7, w, f8, 2.0F);
        InventoryPreset inventoryPreset = null;
        float y = f7 - this.scroll;

        for (InventoryPreset preset : presets) {
            boolean flag3 = preset.name().equalsIgnoreCase(this.presetManager().activeName());
            boolean isHovered2 = isHovered(this.mouseX, this.mouseY, x, y, w, 18.0F);
            if (isHovered2) {
                inventoryPreset = preset;
            }

            float f9 = this.hoverProgress("row:" + preset.name(), isHovered2);
            Animation anim = this.anim("active:" + preset.name());
            anim.setDirection(flag3 ? Direction.FORWARDS : Direction.BACKWARDS);
            float output = anim.getOutput();
            RenderUtil.Shapes.rect(
                x,
                y,
                w,
                18.0F,
                ColorUtil.overCol(ColorUtil.getColor(40, 0.15F * animation), ColorUtil.replAlpha(ColorUtil.client(), 0.25F * animation), output),
                5.0F
            );
            RenderUtil.Shapes.outline(
                x, y, w, 18.0F, 0.5F, ColorUtil.replAlpha(ColorUtil.client(), animation * Math.max(f9, output)), 5.0F
            );
            sf_regular.drawFadingText(
                preset.name(),
                x + 6.0F,
                y + 5.5F,
                w - 26.0F,
                ColorUtil.getColor(255, animation * (0.5F + 0.5F * Math.max(f9, output))),
                6.5F
            );
            boolean isHovered3 = isHovered(this.mouseX, this.mouseY, x + w - 18.0F, y, 18.0F, 18.0F);
            Fonts.icon
                .drawCentered(
                    "Q",
                    x + w - 9.0F,
                    y + 7.0F,
                    4.0F,
                    isHovered3 ? ColorUtil.getColor(235, 70, 70, animation) : ColorUtil.getColor(255, animation * 0.35F)
                );
            this.rowAreas.add(new Area(preset, x, y, w, 18.0F));
            y += 21.0F;
        }

        ScissorUtil.disable();
        boolean isPresent = this.presetManager().activePreset().isPresent();
        this.drawButton(sf_regular, isPresent ? "Disable preset" : "No preset selected", x, this.panelY + 250.0F - 26.0F, w, animation, false);
        InventoryPreset activePreset = inventoryPreset != null ? inventoryPreset : this.inventoryPreset;
        if (activePreset == null) {
            activePreset = this.presetManager().activePreset().orElse(presets.isEmpty() ? null : presets.get(0));
        }

        this.drawPreview(context, sf_regular, activePreset, animation, mouseX, mouseY);
        Render2D.endOverlay();
    }

    private void drawNameInput(ClientFont clientFont, float f, float f2, float f3, float f4) {
        float f5 = this.hoverProgress("input", isHovered(this.mouseX, this.mouseY, f, f2, f3, 16.0F) || this.inputFocused);
        Animation anim = this.anim("input:focus");
        anim.setDirection(this.inputFocused ? Direction.FORWARDS : Direction.BACKWARDS);
        float output = anim.getOutput();
        RenderUtil.Shapes.rect(
            f,
            f2,
            f3,
            16.0F,
            ColorUtil.overCol(ColorUtil.getColor(40, 0.15F * f4), ColorUtil.getColor(25, 0.3F * f4), Math.max(f5, output)),
            5.0F
        );
        RenderUtil.Shapes.outline(f, f2, f3, 16.0F, 0.5F, ColorUtil.replAlpha(ColorUtil.client(), f4 * output), 5.0F);
        boolean flag2 = this.nameInput.isEmpty() && output < 0.99F;
        if (flag2) {
            clientFont.draw("Preset name", f + 6.0F, f2 + 4.5F + 4.0F * output, 6.5F, ColorUtil.getColor(255, f4 * (1.0F - output) * 0.35F));
        }

        if (!this.nameInput.isEmpty()) {
            clientFont.drawFadingTextReverse(this.nameInput, f + 6.0F, f2 + 4.5F, f3 - 14.0F, ColorUtil.getColor(255, f4 * 0.85F), 6.5F);
        }

        if (output > 0.01F && System.currentTimeMillis() / 450L % 2L == 0L) {
            RenderUtil.Shapes.rect(
                f + 6.5F + clientFont.getWidth(this.nameInput, 6.5F),
                f2 + 4.5F,
                0.6F,
                8.0F,
                ColorUtil.replAlpha(ColorUtil.client(), f4 * output),
                0.3F
            );
        }
    }

    private boolean drawButton(ClientFont clientFont, String text2, float f, float f2, float f3, float f4, boolean flag2) {
        boolean isHovered2 = isHovered(this.mouseX, this.mouseY, f, f2, f3, 16.0F);
        float f5 = this.hoverProgress("btn:" + text2, isHovered2);
        RenderUtil.Shapes.glow(f, f2, f3, 16.0F, ColorUtil.getColor(0, 0.06F * f4), 5.0F, 7.0F, 1.0F);
        RenderUtil.Shapes.rect(
            f,
            f2,
            f3,
            16.0F,
            ColorUtil.overCol(
                ColorUtil.getColor(40, 0.15F * f4), ColorUtil.replAlpha(ColorUtil.client(), (flag2 ? 0.3F : 0.2F) * f4), f5
            ),
            5.0F
        );
        RenderUtil.Shapes.outline(
            f, f2, f3, 16.0F, 0.5F, ColorUtil.replAlpha(ColorUtil.client(), f4 * (flag2 ? 0.4F + 0.6F * f5 : f5)), 5.0F
        );
        clientFont.drawCentered(text2, f + f3 / 2.0F, f2 + 4.5F, 6.5F, ColorUtil.getColor(255, f4 * (0.55F + 0.45F * f5)));
        return isHovered2;
    }

    private void drawPreview(DrawContext context, ClientFont clientFont, InventoryPreset inventoryPreset, float f, int x, int y) {
        float f2 = this.panelX + 160.0F + 12.0F;
        float f3 = this.panelY + 34.0F;
        if (inventoryPreset == null) {
            clientFont.draw("No saved presets yet", f2, f3, 6.5F, ColorUtil.getColor(255, f * 0.35F));
        } else {
            clientFont.draw(inventoryPreset.name(), f2, f3, 6.5F, ColorUtil.replAlpha(ColorUtil.client(), f));
            float f4 = f2 + 26.0F;
            float f5 = f3 + 24.0F;
            ItemStack empty = ItemStack.EMPTY;
            clientFont.draw("Armor", f2, f3 + 14.0F, 6.0F, ColorUtil.getColor(255, f * 0.35F));

            for (int i = 0; i < 4; i++) {
                ItemStack stack = inventoryPreset.slot(36 + i).toStack();
                if (this.drawSlot(context, stack, f2, f5 + i * 19.0F, f)) {
                    empty = stack;
                }
            }

            clientFont.draw("Offhand", f2, f5 + 76.0F + 4.0F, 6.0F, ColorUtil.getColor(255, f * 0.35F));
            ItemStack item = inventoryPreset.slot(40).toStack();
            if (this.drawSlot(context, item, f2, f5 + 76.0F + 15.0F, f)) {
                empty = item;
            }

            clientFont.draw("Inventory", f4, f3 + 14.0F, 6.0F, ColorUtil.getColor(255, f * 0.35F));

            for (int j = 0; j < 3; j++) {
                for (int k = 0; k < 9; k++) {
                    ItemStack stack3 = inventoryPreset.slot(9 + j * 9 + k).toStack();
                    if (this.drawSlot(context, stack3, f4 + k * 19.0F, f5 + j * 19.0F, f)) {
                        empty = stack3;
                    }
                }
            }

            clientFont.draw("Hotbar", f4, f5 + 57.0F + 4.0F, 6.0F, ColorUtil.getColor(255, f * 0.35F));

            for (int l = 0; l < 9; l++) {
                ItemStack stack4 = inventoryPreset.slot(l).toStack();
                if (this.drawSlot(context, stack4, f4 + l * 19.0F, f5 + 57.0F + 15.0F, f)) {
                    empty = stack4;
                }
            }

            if (!empty.isEmpty()) {
                Render2D.endOverlay();
                context.drawItemTooltip(this.textRenderer, empty, x, y);
                Render2D.beginOverlay();
            }
        }
    }

    private boolean drawSlot(DrawContext context, ItemStack item, float f, float f2, float f3) {
        boolean isHovered2 = isHovered(this.mouseX, this.mouseY, f, f2, 17.0F, 17.0F);
        RenderUtil.Shapes.rect(f, f2, 17.0F, 17.0F, ColorUtil.getColor(40, 0.15F * f3), 4.0F);
        if (isHovered2) {
            RenderUtil.Shapes.outline(f, f2, 17.0F, 17.0F, 0.5F, ColorUtil.replAlpha(ColorUtil.client(), f3), 4.0F);
        }

        if (!item.isEmpty()) {
            Matrix3x2fStack matrices = context.getMatrices();
            matrices.pushMatrix();
            matrices.translate((f + 8.5F) * this.uiScale, (f2 + 8.5F) * this.uiScale);
            matrices.scale(this.uiScale, this.uiScale);
            context.drawItem(item, -8, -8);
            context.drawStackOverlay(this.textRenderer, item, -8, -8);
            matrices.popMatrix();
        }

        return isHovered2 && !item.isEmpty();
    }

    private Animation anim(String text2) {
        return this.animations.computeIfAbsent(text2, text3 -> new EaseAnimation(300, 1.0));
    }

    private float hoverProgress(String text2, boolean flag2) {
        Animation anim = this.anim(text2 + ":hover");
        anim.setDirection(flag2 ? Direction.FORWARDS : Direction.BACKWARDS);
        return anim.getOutput();
    }

    @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        if (click.button() != 0) {
            return super.mouseClicked(click, doubled);
        } else {
            float f = (float)(click.x() / this.uiScale);
            float f2 = (float)(click.y() / this.uiScale);
            float f3 = this.panelX + 10.0F;
            float f4 = 140.0F;
            float f5 = this.panelY + 28.0F;
            this.inputFocused = isHovered(f, f2, f3, f5, f4, 16.0F);
            if (isHovered(f, f2, f3, f5 + 16.0F + 3.0F, f4, 16.0F)) {
                this.savePreset();
                return true;
            } else {
                for (Area area : this.rowAreas) {
                    if (isHovered(f, f2, area.x + area.w - 18.0F, area.y, 18.0F, area.h)) {
                        this.presetManager().delete(area.preset);
                        if (this.inventoryPreset == area.preset) {
                            this.inventoryPreset = null;
                        }

                        return true;
                    }

                    if (isHovered(f, f2, area.x, area.y, area.w - 18.0F, area.h)) {
                        this.presetManager().activate(area.preset);
                        this.client.setScreen(this.parent);
                        return true;
                    }
                }

                if (isHovered(f, f2, f3, this.panelY + 250.0F - 26.0F, f4, 16.0F)
                    && this.presetManager().activePreset().isPresent()) {
                    this.presetManager().deactivate();
                    return true;
                } else {
                    return true;
                }
            }
        }
    }

    private void savePreset() {
        InventoryPreset inventoryPreset = this.presetManager().saveCurrent(this.nameInput);
        if (inventoryPreset != null) {
            this.inventoryPreset = inventoryPreset;
            this.nameInput = "";
            this.inputFocused = false;
        }
    }

    @Override
    public boolean keyPressed(KeyInput input) {
        if (!this.inputFocused) {
            if (input.key() == 256) {
                this.client.setScreen(this.parent);
                return true;
            } else {
                return super.keyPressed(input);
            }
        } else {
            if (input.key() == 257) {
                this.savePreset();
            } else if (input.key() == 259 && !this.nameInput.isEmpty()) {
                this.nameInput = this.nameInput.substring(0, this.nameInput.length() - 1);
            } else if (input.key() == 256) {
                this.inputFocused = false;
            }

            return true;
        }
    }

    @Override
    public boolean charTyped(CharInput input) {
        if (this.inputFocused && input.isValidChar() && this.nameInput.length() < 32) {
            this.nameInput = this.nameInput + input.asString();
            return true;
        } else {
            return super.charTyped(input);
        }
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontalAmount, double verticalAmount) {
        this.scrollTarget = MathUtil.clamp((float)(this.scrollTarget - verticalAmount * 24.0), 0.0F, this.maxScroll);
        return true;
    }

    @Override
    public void close() {
        this.client.setScreen(this.parent);
    }

    @Override
    public boolean shouldPause() {
        return false;
    }

    private static boolean isHovered(float f, float f2, float f3, float f4, float f5, float f6) {
        return MathUtil.isHovered(f, f2, f3, f4, f5, f6);
    }

    @Environment(EnvType.CLIENT)
    private record Area(InventoryPreset preset, float x, float y, float w, float h) {
    }
}
