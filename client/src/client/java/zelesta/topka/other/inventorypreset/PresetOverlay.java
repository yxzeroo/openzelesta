package zelesta.topka.other.inventorypreset;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import org.joml.Matrix3x2fStack;
import zelesta.engine.Client;
import zelesta.topka.inject.HandledScreenAccessor;
import zelesta.topka.other.utils.colors.ColorUtil;
import zelesta.topka.other.utils.render.Render2D;
import zelesta.topka.other.utils.render.RenderUtil;
import zelesta.topka.other.utils.render.font.ClientFont;
import zelesta.topka.other.utils.render.font.Fonts;

@Environment(EnvType.CLIENT)
public final class PresetOverlay {
    private static final float PANEL_WIDTH = 118.0F;
    private static final float ROW_HEIGHT = 21.0F;

    private PresetOverlay() {
    }

    public static void render(DrawContext context, int i, int i2) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (Client.get() != null && Client.get().inventoryPresetManager() != null) {
            if (client.currentScreen instanceof HandledScreen handledScreen) {
                InventoryPresetManager inventoryPresetManager = Client.get().inventoryPresetManager();
                HandledScreenAccessor handledScreenAccessor = (HandledScreenAccessor)handledScreen;
                int screenX = handledScreenAccessor.getScreenX();
                int screenY = handledScreenAccessor.getScreenY();
                float f = 2.0F / client.getWindow().getScaleFactor();
                Render2D.beginOverlay();
                drawScaledItem(context, Items.CHEST.getDefaultStack(), (screenX + 160) / f, (screenY - 11) / f, f);
                if (inventoryPresetManager.activePreset().isEmpty()) {
                    Render2D.endOverlay();
                } else {
                    Map<String, InventoryPresetManager.MissingItem> missingItems = inventoryPresetManager.missingItems();
                    List<InventoryPresetManager.MissingItem> data2s = new ArrayList<>(missingItems.values());
                    int i3 = Math.min(8, Math.max(1, data2s.size()));
                    int i4 = inventoryPresetManager.missingScroll(data2s.size(), i3);
                    float f2 = (screenX + 182) / f;
                    float f3 = (screenY + 8) / f;
                    float f4 = 31.0F + i3 * 21.0F + 27.0F;
                    float f5 = i / f;
                    float f6 = i2 / f;
                    ClientFont sf_regular = Fonts.sf_regular;
                    RenderUtil.Shapes.glow(f2, f3, PANEL_WIDTH, f4 - 0.5F, ColorUtil.getColor(0, 0.15F), 8.0F, 15.0F, 1.0F);
                    RenderUtil.Blur.blur(
                        f2,
                        f3,
                        PANEL_WIDTH,
                        f4,
                        1.0F,
                        8.0F,
                        ColorUtil.multAlpha(ColorUtil.multDark(ColorUtil.background(), 0.6F), 1.0F)
                    );
                    RenderUtil.Shapes.outline(f2, f3, PANEL_WIDTH, f4, 0.5F, ColorUtil.replAlpha(ColorUtil.client(), 0.35F), 8.0F);
                    Fonts.icon.draw("K", f2 + 8.0F, f3 + 11.0F, 6.5F, ColorUtil.client());
                    sf_regular.draw("Not enough", f2 + 19.0F, f3 + 10.0F, 6.5F, ColorUtil.getColor(200));
                    if (data2s.size() > i3) {
                        String text = i4 + 1 + "–" + Math.min(data2s.size(), i4 + i3) + " / " + data2s.size();
                        sf_regular.draw(
                            text, f2 + PANEL_WIDTH - 8.0F - sf_regular.getWidth(text, 5.5F), f3 + 10.5F, 5.5F, ColorUtil.getColor(255, 0.35F)
                        );
                    }

                    float f7 = f3 + 25.0F;
                    if (missingItems.isEmpty()) {
                        sf_regular.draw("All items found", f2 + 8.0F, f7 + 6.0F, 6.0F, ColorUtil.getColor(110, 220, 140, 1.0F));
                    } else {
                        for (int j = i4; j < Math.min(data2s.size(), i4 + i3); j++) {
                            InventoryPresetManager.MissingItem data = data2s.get(j);
                            boolean isInside2 = isInside(f5, f6, f2 + 4.0F, f7, 110.0F, 19.0F);
                            RenderUtil.Shapes.rect(f2 + 4.0F, f7, 110.0F, 19.0F, ColorUtil.getColor(40, isInside2 ? 0.3F : 0.15F), 5.0F);
                            if (isInside2) {
                                RenderUtil.Shapes.outline(
                                    f2 + 4.0F, f7, 110.0F, 19.0F, 0.5F, ColorUtil.replAlpha(ColorUtil.client(), 1.0F), 5.0F
                                );
                            }

                            ItemStack stack = data.stack();
                            if (!stack.isEmpty()) {
                                drawScaledItem(context, stack, f2 + 13.0F, f7 + 10.5F - 1.0F, f);
                            }

                            sf_regular.draw("x" + data.count(), f2 + 24.0F, f7 + 5.4F, 8.0F, ColorUtil.getColor(230));
                            f7 += 21.0F;
                        }
                    }

                    float f8 = f3 + f4 - 23.0F;
                    boolean isInside3 = isInside(f5, f6, f2 + 5.0F, f8, 108.0F, 18.0F);
                    boolean arranging = inventoryPresetManager.isArranging();
                    RenderUtil.Shapes.rect(
                        f2 + 5.0F,
                        f8,
                        108.0F,
                        18.0F,
                        arranging ? ColorUtil.getColor(200, 60, 60, 0.35F) : ColorUtil.replAlpha(ColorUtil.client(), isInside3 ? 0.35F : 0.2F),
                        5.0F
                    );
                    RenderUtil.Shapes.outline(
                        f2 + 5.0F,
                        f8,
                        108.0F,
                        18.0F,
                        0.5F,
                        arranging ? ColorUtil.getColor(200, 60, 60, 1.0F) : ColorUtil.replAlpha(ColorUtil.client(), isInside3 ? 1.0F : 0.4F),
                        5.0F
                    );
                    sf_regular.drawCentered(arranging ? "Stop" : "Apply all", f2 + 59.0F, f8 + 5.5F, 6.5F, ColorUtil.getColor(255, 0.9F));
                    Render2D.endOverlay();
                }
            }
        }
    }

    private static void drawScaledItem(DrawContext context, ItemStack item, float f, float f2, float f3) {
        Matrix3x2fStack matrices = context.getMatrices();
        matrices.pushMatrix();
        matrices.translate(f * f3, f2 * f3);
        matrices.scale(f3, f3);
        context.drawItem(item, -8, -8);
        matrices.popMatrix();
    }

    private static boolean isInside(float f, float f2, float f3, float f4, float f5, float f6) {
        return f >= f3 && f < f3 + f5 && f2 >= f4 && f2 < f4 + f6;
    }
}
