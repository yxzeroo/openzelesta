package zelesta.topka.features.module.impl.combat;

import java.util.ArrayList;
import java.util.List;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.item.ItemStack;
import net.minecraft.text.Text;
import zelesta.topka.other.utils.annotation.IMinecraft;
import zelesta.topka.other.utils.colors.ColorUtil;
import zelesta.topka.other.utils.render.ItemRender;
import zelesta.topka.other.utils.render.RenderUtil;
import zelesta.topka.other.utils.render.font.Fonts;

@Environment(EnvType.CLIENT)
public class SwapItemScreen extends Screen {
    private float uiScale = 1.0F;
    private final AutoSwap autoSwap;
    private final int tripleSlotIndex;
    private final Screen parent;
    private static final float SLOT_SIZE = 20.0F;
    private static final float SLOT_GAP = 4.0F;
    private static final float PADDING = 5.0F;
    private static final float TITLE_HEIGHT = 14.0F;
    private static final float HINT_HEIGHT = 14.0F;
    private static final float MIN_CONTENT_WIDTH = 44.0F;
    private static final int MAX_COLUMNS = 7;
    private final List<ItemStack> items = new ArrayList<>();

    @Override
    public void renderBackground(DrawContext context, int mouseX, int mouseY, float deltaTicks) {
    }

    public SwapItemScreen(AutoSwap autoSwap, int tripleSlotIndex) {
        this(autoSwap, tripleSlotIndex, null);
    }

    public SwapItemScreen(AutoSwap autoSwap, int tripleSlotIndex, Screen screen) {
        super(Text.literal("Item selection"));
        this.autoSwap = autoSwap;
        this.tripleSlotIndex = tripleSlotIndex;
        this.parent = screen;
    }

    private void refreshItems() {
        this.items.clear();

        for (int i = 0; i < 36; i++) {
            ItemStack stack = IMinecraft.mc.player.getInventory().getStack(i);
            if (!stack.isEmpty()) {
                this.items.add(stack);
            }
        }
    }

    private int getColumns() {
        return Math.min(MAX_COLUMNS, Math.max(1, this.items.size()));
    }

    private int getRows() {
        return this.items.isEmpty() ? 0 : (int)Math.ceil((double)this.items.size() / this.getColumns());
    }

    private float getGridWidth() {
        return this.getColumns() * 20.0F + (this.getColumns() - 1) * 4.0F;
    }

    private float getGridHeight() {
        return this.getRows() * 20.0F + Math.max(0, this.getRows() - 1) * 4.0F;
    }

    private float getPanelWidth() {
        return Math.max(this.getGridWidth(), 44.0F) + 10.0F;
    }

    private float getPanelHeight() {
        return 23.0F + (this.items.isEmpty() ? 20.0F : this.getGridHeight()) + 6.0F + 14.0F + 5.0F;
    }

    private float getPanelX() {
        return (this.width / this.uiScale - this.getPanelWidth()) / 2.0F;
    }

    private float getPanelY() {
        return (this.height / this.uiScale - this.getPanelHeight()) / 2.0F;
    }

    private float getGridX() {
        return this.getPanelX() + (this.getPanelWidth() - this.getGridWidth()) / 2.0F;
    }

    private float getGridY() {
        return this.getPanelY() + 5.0F + 14.0F + 4.0F;
    }

    private float getSlotX(int i) {
        return this.getGridX() + i % this.getColumns() * 24.0F;
    }

    private float getSlotY(int i) {
        return this.getGridY() + i / this.getColumns() * 24.0F;
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float deltaTicks) {
        this.uiScale = 2.0F / IMinecraft.mc.getWindow().getScaleFactor();
        mouseX = (int)(mouseX / this.uiScale);
        mouseY = (int)(mouseY / this.uiScale);
        this.refreshItems();
        float panelX = this.getPanelX();
        float panelY = this.getPanelY();
        float panelWidth = this.getPanelWidth();
        float panelHeight = this.getPanelHeight();
        RenderUtil.Blur.blur(panelX, panelY, panelWidth, panelHeight, 1.0F, 8.0F, 0);
        RenderUtil.Shapes.rect(panelX, panelY, panelWidth, panelHeight, ColorUtil.getColor(0, 0.7F), 8.0F);
        String text = "Slot " + (this.tripleSlotIndex + 1) + " select an item";
        float width = Fonts.sf_regular.getWidth(text, 7.0F);
        Fonts.sf_regular.draw(text, panelX + (panelWidth - width) / 2.0F, panelY + 5.0F + 2.0F, 7.0F, ColorUtil.getColor(255, 1.0F));
        if (this.items.isEmpty()) {
            String text2 = "Inventory is empty";
            float width2 = Fonts.sf_regular.getWidth(text2, 7.0F);
            Fonts.sf_regular.draw(text2, panelX + (panelWidth - width2) / 2.0F, this.getGridY() + 4.0F, 7.0F, ColorUtil.getColor(255, 1.0F));
        } else {
            ItemStack otherStack = this.autoSwap.tripleSlotItems[this.tripleSlotIndex];

            for (int i = 0; i < this.items.size(); i++) {
                ItemStack stack = this.items.get(i);
                float slotX = this.getSlotX(i);
                float slotY = this.getSlotY(i);
                boolean flag = mouseX >= slotX && mouseX <= slotX + 20.0F && mouseY >= slotY && mouseY <= slotY + 20.0F;
                boolean flag2 = otherStack != null && ItemStack.areItemsAndComponentsEqual(stack, otherStack);
                int i2 = flag2
                    ? ColorUtil.getColor(255, 255, 255, 0.15F)
                    : (flag ? ColorUtil.getColor(255, 255, 255, 0.12F) : ColorUtil.getColor(255, 255, 255, 0.05F));
                RenderUtil.Shapes.rect(slotX, slotY, 20.0F, 20.0F, i2, 4.0F);
                if (flag2 || flag) {
                    RenderUtil.Shapes.outline(
                        slotX, slotY, 20.0F, 20.0F, flag2 ? 0.6F : 0.5F, ColorUtil.getColor(255, 255, 255, flag2 ? 0.3F : 0.2F), 4.0F
                    );
                }

                ItemRender.drawItemCenteredWithContext(
                    context, stack, (slotX + 10.0F) * this.uiScale, (slotY + 10.0F) * this.uiScale, 0.85F, 1.0F
                );
                if (flag) {
                    String string = stack.getName().getString();
                    float width3 = Fonts.sf_bold.getWidth(string, 7.0F);
                    Fonts.sf_bold
                        .draw(
                            string,
                            panelX + (panelWidth - width3) / 2.0F,
                            this.getGridY() + this.getGridHeight() + 30.0F,
                            7.0F,
                            ColorUtil.getColor(255, 1.0F)
                        );
                }
            }
        }

        float f7 = panelX + (panelWidth - 44.0F) / 2.0F;
        float f8 = this.getGridY() + (this.items.isEmpty() ? 20.0F : this.getGridHeight()) + 6.0F;
        boolean flag3 = mouseX >= f7 && mouseX <= f7 + 44.0F && mouseY >= f8 && mouseY <= f8 + 14.0F;
        RenderUtil.Shapes.rect(f7, f8, 44.0F, 14.0F, ColorUtil.getColor(255, 255, 255, flag3 ? 0.12F : 0.06F), 4.0F);
        RenderUtil.Shapes.outline(f7, f8, 44.0F, 14.0F, 0.6F, ColorUtil.getColor(255, 255, 255, flag3 ? 0.3F : 0.1F), 4.0F);
        float width4 = Fonts.sf_regular.getWidth("Reset", 6.0F);
        Fonts.sf_regular.draw("Reset", f7 + (44.0F - width4) / 2.0F, f8 + 3.5F, 6.0F, ColorUtil.getColor(255, flag3 ? 0.9F : 0.45F));
        super.render(context, mouseX, mouseY, deltaTicks);
    }

    @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        double d = click.x() / this.uiScale;
        double d2 = click.y() / this.uiScale;
        if (click.button() != 0) {
            return super.mouseClicked(click, doubled);
        } else {
            float panelX = this.getPanelX();
            float panelY = this.getPanelY();

            for (int i = 0; i < this.items.size(); i++) {
                float slotX = this.getSlotX(i);
                float slotY = this.getSlotY(i);
                if (d >= slotX && d <= slotX + 20.0F && d2 >= slotY && d2 <= slotY + 20.0F) {
                    this.autoSwap.tripleSlotItems[this.tripleSlotIndex] = this.items.get(i).copy();
                    this.close();
                    return true;
                }
            }

            float f5 = panelX + (this.getPanelWidth() - 44.0F) / 2.0F;
            float f6 = this.getGridY() + (this.items.isEmpty() ? 20.0F : this.getGridHeight()) + 6.0F;
            if (d >= f5 && d <= f5 + 44.0F && d2 >= f6 && d2 <= f6 + 14.0F) {
                this.autoSwap.tripleSlotItems[this.tripleSlotIndex] = null;
                this.close();
                return true;
            } else {
                if (d < panelX || d > panelX + this.getPanelWidth() || d2 < panelY || d2 > panelY + this.getPanelHeight()) {
                    this.close();
                }

                return super.mouseClicked(click, doubled);
            }
        }
    }

    @Override
    public void close() {
        IMinecraft.mc.setScreen(this.parent);
    }

    @Override
    public boolean shouldPause() {
        return false;
    }
}
