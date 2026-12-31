package zelesta.hud.module.impl.hud;

import java.util.HashMap;
import java.util.Map;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.MinecraftClient;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import zelesta.hud.hud.Anchor;
import zelesta.hud.hud.HudContext;
import zelesta.hud.hud.HudElement;
import zelesta.hud.hud.PieceSize;
import zelesta.hud.hud.ZelestaHud;
import zelesta.hud.setting.BooleanSetting;
import zelesta.hud.util.ArgbUtil;

@Environment(EnvType.CLIENT)
public final class InventoryModule extends HudElement {
    private static final float PANEL_WIDTH = 230.0F;
    private static final float PANEL_HEIGHT = 86.0F;
    private static final ItemStack PREVIEW_OFFHAND = new ItemStack(Items.SHIELD);
    private static final Map<Integer, ItemStack> PREVIEW_ITEMS = new HashMap<>();
    private final BooleanSetting showOffhand = this.add(new BooleanSetting("show_offhand", true));
    private float offhandReveal = 0.0F;
    private boolean revealInitialized = false;
    private long lastFrameMillis = 0L;

    public InventoryModule() {
        super("inventory", false, Anchor.TOP_LEFT, 8.0F, 206.0F);
    }

    @Override
    public int icon() {
        return 57641;
    }

    @Override
    protected boolean drawsBackground() {
        return false;
    }

    @Override
    protected PieceSize measure(HudContext hudContext) {
        float f = this.offhandReveal > 0.005F ? 40.0F * this.offhandReveal : 0.0F;
        return new PieceSize(230.0F + f, 86.0F);
    }

    @Override
    protected void render(HudContext hudContext, float f, float f2) {
        MinecraftClient client = MinecraftClient.getInstance();
        long currentTimeMillis = System.currentTimeMillis();
        float f3 = this.lastFrameMillis > 0L ? Math.clamp((float)(currentTimeMillis - this.lastFrameMillis) / 1000.0F, 0.001F, 0.1F) : 0.016F;
        this.lastFrameMillis = currentTimeMillis;
        ItemStack stack = client.player != null ? client.player.getOffHandStack() : ItemStack.EMPTY;
        boolean flag2 = this.showOffhand.isOn() && (!stack.isEmpty() || hudContext != null && hudContext.preview && client.player == null);
        float offhandReveal = flag2 ? 1.0F : 0.0F;
        if (!this.revealInitialized) {
            this.offhandReveal = offhandReveal;
            this.revealInitialized = true;
        } else {
            this.offhandReveal = this.offhandReveal + (offhandReveal - this.offhandReveal) * Math.min(1.0F, f3 * 14.0F);
        }

        boolean glass = ZelestaHud.isGlass();
        boolean liquidGlass = ZelestaHud.isLiquidGlass();
        ZelestaHud.drawHudGlass(hudContext, 0.0F, 0.0F, 230.0F, 86.0F, 8.0F);
        if (!liquidGlass) {
            ZelestaHud.rr(hudContext.penalizedPathLength, 0.0F, 0.0F, 230.0F, 86.0F, 8.0F, ZelestaHud.tileFill());
        }

        for (int i = 0; i < 27; i++) {
            float f5 = 7.0F + i % 9 * 24.0F;
            float f6 = 7.0F + i / 9 * 24.0F;
            int i2 = liquidGlass ? 150994943 : ZelestaHud.slotFill();
            ZelestaHud.rr(hudContext.penalizedPathLength, f5, f6, 23.0F, 23.0F, 2.0F, i2);
            ItemStack empty = ItemStack.EMPTY;
            if (client.player != null) {
                int i3 = 9 + i;
                if (i3 < client.player.getInventory().size()) {
                    empty = client.player.getInventory().getStack(i3);
                }
            } else if (hudContext != null && hudContext.preview) {
                empty = PREVIEW_ITEMS.getOrDefault(i, ItemStack.EMPTY);
            }

            if (!empty.isEmpty()) {
                hudContext.slotItem(empty, f5, f6, 23.0F);
                if (empty.getCount() > 1) {
                    String text = String.valueOf(empty.getCount());
                    ZelestaHud.txt(hudContext.penalizedPathLength, hudContext, text, f5 + 21.0F, f6 + 18.0F, 8.5F, -1, true, 1);
                }
            }
        }

        if (this.offhandReveal > 0.005F) {
            float f7 = 236.0F;
            float f8 = 26.0F;
            float f9 = 0.72F + 0.28F * this.offhandReveal;
            float offhandReveal2 = this.offhandReveal;
            hudContext.penalizedPathLength.getMatrices().pushMatrix();
            hudContext.penalizedPathLength.getMatrices().translate(f7 + 17.0F, f8 + 17.0F);
            hudContext.penalizedPathLength.getMatrices().scale(f9, f9);
            hudContext.penalizedPathLength.getMatrices().translate(-(f7 + 17.0F), -(f8 + 17.0F));
            if (glass) {
                float getAlpha = hudContext.getAlpha;
                hudContext.getAlpha *= offhandReveal2;
                ZelestaHud.drawHudGlass(hudContext, f7, f8, 34.0F, 34.0F, 8.0F);
                hudContext.getAlpha = getAlpha;
            }

            if (!liquidGlass) {
                int i4 = ArgbUtil.fade(ZelestaHud.tileFill(), offhandReveal2);
                ZelestaHud.rr(hudContext.penalizedPathLength, f7, f8, 34.0F, 34.0F, 8.0F, i4);
            }

            ZelestaHud.rr(hudContext.penalizedPathLength, f7 + 4.0F, f8 + 4.0F, 26.0F, 26.0F, 6.0F, ZelestaHud.slotFill());
            if (!stack.isEmpty()) {
                hudContext.slotItem(stack, f7, f8, 34.0F);
                if (stack.getCount() > 1) {
                    String text2 = String.valueOf(stack.getCount());
                    ZelestaHud.txt(hudContext.penalizedPathLength, hudContext, text2, f7 + 27.0F, f8 + 23.0F, 7.5F, -1, true, 1);
                }
            } else if (hudContext.preview && client.player == null) {
                hudContext.slotItem(PREVIEW_OFFHAND, f7, f8, 34.0F);
            }

            hudContext.penalizedPathLength.getMatrices().popMatrix();
        }
    }

    static {
        PREVIEW_ITEMS.put(0, new ItemStack(Items.OBSIDIAN, 64));
        PREVIEW_ITEMS.put(1, new ItemStack(Items.COOKED_BEEF, 32));
        PREVIEW_ITEMS.put(2, new ItemStack(Items.GOLDEN_APPLE, 8));
        PREVIEW_ITEMS.put(3, new ItemStack(Items.ENDER_PEARL, 16));
        PREVIEW_ITEMS.put(4, new ItemStack(Items.SPLASH_POTION, 1));
        PREVIEW_ITEMS.put(5, new ItemStack(Items.TOTEM_OF_UNDYING, 1));
        PREVIEW_ITEMS.put(6, new ItemStack(Items.ENCHANTED_GOLDEN_APPLE, 2));
        PREVIEW_ITEMS.put(9, new ItemStack(Items.POTION, 1));
        PREVIEW_ITEMS.put(10, new ItemStack(Items.OBSIDIAN, 48));
        PREVIEW_ITEMS.put(13, new ItemStack(Items.COOKED_BEEF, 16));
        PREVIEW_ITEMS.put(14, new ItemStack(Items.DIAMOND_SWORD, 1));
        PREVIEW_ITEMS.put(16, new ItemStack(Items.SPLASH_POTION, 1));
        PREVIEW_ITEMS.put(18, new ItemStack(Items.ENDER_PEARL, 8));
        PREVIEW_ITEMS.put(20, new ItemStack(Items.GOLDEN_APPLE, 4));
        PREVIEW_ITEMS.put(22, new ItemStack(Items.SHIELD, 1));
        PREVIEW_ITEMS.put(25, new ItemStack(Items.OBSIDIAN, 64));
    }
}
