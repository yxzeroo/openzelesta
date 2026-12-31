package zelesta.hud.module.impl.hud;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import zelesta.hud.hud.Anchor;
import zelesta.hud.hud.HudContext;
import zelesta.hud.hud.HudElement;
import zelesta.hud.hud.PieceLayout;
import zelesta.hud.hud.PieceSize;
import zelesta.hud.hud.ZelestaHud;
import zelesta.hud.render.style.CornerRadius;
import zelesta.hud.render.style.Corners;

@Environment(EnvType.CLIENT)
public final class ArmorModule extends HudElement {
    private static final float MERGED_LENGTH = 121.0F;
    private static final float MERGED_THICKNESS = 34.0F;
    private static final EquipmentSlot[] EQUIPMENT_SLOTS = new EquipmentSlot[]{
        EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET
    };
    private static final int[] PREVIEW_DURABILITY_PERCENTS = new int[]{92, 74, 48, 20};
    private static final int[] PREVIEW_DURABILITY_COLORS = new int[]{-10497185, -10497185, -1653942, -1547697};
    private final PieceLayout pieceLayout = this.pieces().merge().missing().orient().build();
    private static final float SLOT_SIZE = 26.0F;
    private static final float ITEM_SIZE = 18.0F;
    private static final float MERGED_SLOT_STEP = 29.0F;
    private static final float SEPARATE_LENGTH = 116.0F;

    public ArmorModule() {
        super("armor", false, Anchor.BOTTOM, 199.5F, -8.0F);
    }

    @Override
    public int icon() {
        return 57688;
    }

    @Override
    protected boolean drawsBackground() {
        return false;
    }

    private void drawFusedGlass(HudContext hudContext, float[] floats, float[] floats2, float f, float f2, boolean flag, float f3) {
        float f4 = ZelestaHud.glassRadius(26.0F, 26.0F);

        for (int i = 0; i < 4; i++) {
            float f5 = i == 0 ? 0.0F : (floats[i - 1] + 26.0F + floats[i]) / 2.0F;
            float f6 = i == 3 ? f : (floats[i] + 26.0F + floats[i + 1]) / 2.0F;
            float f7 = floats[i] + (f5 - floats[i]) * f3;
            float f8 = floats[i] + 26.0F + (f6 - floats[i] - 26.0F) * f3;
            float f9 = floats2[i] * (1.0F - f3);
            float f10 = floats2[i] + 26.0F + (f2 - floats2[i] - 26.0F) * f3;
            float f11 = f4 + (ZelestaHud.glassRadius(f8 - f7, f10 - f9) - f4) * f3;
            float f12 = i == 0 ? 0.0F : f3;
            float f13 = i == 3 ? 0.0F : f3;
            Corners corners = flag
                ? new Corners(
                    CornerRadius.round(f11 * (1.0F - f12)),
                    CornerRadius.round(f11 * (1.0F - f12)),
                    CornerRadius.round(f11 * (1.0F - f13)),
                    CornerRadius.round(f11 * (1.0F - f13))
                )
                : new Corners(
                    CornerRadius.round(f11 * (1.0F - f12)),
                    CornerRadius.round(f11 * (1.0F - f13)),
                    CornerRadius.round(f11 * (1.0F - f13)),
                    CornerRadius.round(f11 * (1.0F - f12))
                );
            if (flag) {
                ZelestaHud.drawHudGlass(hudContext, f9, f7, f10 - f9, f8 - f7, corners);
            } else {
                ZelestaHud.drawHudGlass(hudContext, f7, f9, f8 - f7, f10 - f9, corners);
            }
        }
    }

    private float barLength() {
        return this.pieceLayout.merged() ? MERGED_LENGTH : SEPARATE_LENGTH;
    }

    private float barThickness() {
        return this.pieceLayout.merged() ? MERGED_THICKNESS : 26.0F;
    }

    @Override
    protected PieceSize measure(HudContext hudContext) {
        boolean vertical = this.pieceLayout.vertical();
        return new PieceSize(vertical ? this.barThickness() : this.barLength(), vertical ? this.barLength() : this.barThickness());
    }

    @Override
    protected void render(HudContext hudContext, float f, float f2) {
        boolean merged = this.pieceLayout.merged();
        boolean vertical = this.pieceLayout.vertical();
        boolean liquidGlass = ZelestaHud.isLiquidGlass();
        float f3 = liquidGlass ? Math.clamp(hudContext.animate("armor:merge", merged ? 1.0F : 0.0F, 0.34, 0.9), 0.0F, 1.0F) : (merged ? 1.0F : 0.0F);
        float getAlpha = hudContext.getAlpha;
        float f4 = vertical ? this.barThickness() : this.barLength();
        float f5 = vertical ? this.barLength() : this.barThickness();
        if (!liquidGlass && f3 > 0.004F) {
            hudContext.getAlpha = getAlpha * f3;
            ZelestaHud.drawHudGlass(hudContext, 0.0F, 0.0F, liquidGlass ? f : f4, liquidGlass ? f2 : f5, 8.0F);
            hudContext.getAlpha = getAlpha;
            if (!liquidGlass) {
                ZelestaHud.rr(hudContext.penalizedPathLength, 0.0F, 0.0F, f4, f5, 8.0F, ZelestaHud.tileFill());
            }
        }

        MinecraftClient client = MinecraftClient.getInstance();
        ClientPlayerEntity player = client.player;
        int[] order = this.pieceLayout.order(4);
        this.pieceLayout.items(4);
        float[] floats = new float[4];
        float[] floats2 = new float[4];

        for (int i = 0; i < 4; i++) {
            int i2 = order[i];
            float f6 = merged ? 4.0F + i * MERGED_SLOT_STEP : i * 30.0F;
            float f7 = merged ? 4.0F : 0.0F;
            float f8 = hudContext.animate("armor:x" + i2, vertical ? f7 : f6, 0.34, 0.9);
            float f9 = hudContext.animate("armor:y" + i2, vertical ? f6 : f7, 0.34, 0.9);
            floats[i] = vertical ? f9 : f8;
            floats2[i] = vertical ? f8 : f9;
        }

        if (liquidGlass) {
            this.drawFusedGlass(hudContext, floats, floats2, vertical ? f2 : f, vertical ? f : f2, vertical, f3);
        }

        for (int j = 0; j < 4; j++) {
            int i3 = order[j];
            float f10 = vertical ? floats2[j] : floats[j];
            float f11 = vertical ? floats[j] : floats2[j];
            if (!liquidGlass && f3 < 0.996F) {
                hudContext.getAlpha = getAlpha * (1.0F - f3);
                ZelestaHud.drawHudGlass(hudContext, f10, f11, 26.0F, 26.0F, 6.0F);
                hudContext.getAlpha = getAlpha;
            }

            if (!liquidGlass) {
                ZelestaHud.rr(
                    hudContext.penalizedPathLength, f10, f11, 26.0F, 26.0F, 6.0F, merged ? ZelestaHud.slotFill() : ZelestaHud.tileFill()
                );
            }

            this.pieceLayout.piece(hudContext, "item" + i3, f10, f11, 26.0F, 26.0F);
            ItemStack stack = player != null ? player.getEquippedStack(EQUIPMENT_SLOTS[i3]) : ItemStack.EMPTY;
            if (!stack.isEmpty()) {
                hudContext.item(stack, f10 + 4.0F, f11 + 2.0F, 18.0F);
                if (stack.isDamageable()) {
                    float f12 = 1.0F - (float)stack.getDamage() / stack.getMaxDamage();
                    int i4 = f12 > 0.5F ? -10497185 : (f12 > 0.25F ? -1653942 : -1547697);
                    ZelestaHud.rr(hudContext.penalizedPathLength, f10 + 4.0F, f11 + 21.0F, 18.0F, 2.0F, 1.0F, ZelestaHud.trackFill());
                    ZelestaHud.rr(
                        hudContext.penalizedPathLength, f10 + 4.0F, f11 + 21.0F, 18.0F * Math.clamp(f12, 0.0F, 1.0F), 2.0F, 1.0F, i4
                    );
                }
            } else if (hudContext != null && hudContext.preview && player == null) {
                ItemStack stack2 = switch (i3) {
                    case 0 -> new ItemStack(Items.NETHERITE_HELMET);
                    case 1 -> new ItemStack(Items.NETHERITE_CHESTPLATE);
                    case 2 -> new ItemStack(Items.NETHERITE_LEGGINGS);
                    default -> new ItemStack(Items.NETHERITE_BOOTS);
                };
                hudContext.item(stack2, f10 + 4.0F, f11 + 2.0F, 18.0F);
                ZelestaHud.rr(hudContext.penalizedPathLength, f10 + 4.0F, f11 + 21.0F, 18.0F, 2.0F, 1.0F, ZelestaHud.trackFill());
                ZelestaHud.rr(hudContext.penalizedPathLength, f10 + 4.0F, f11 + 21.0F, 18.0F * PREVIEW_DURABILITY_PERCENTS[i3] / 100.0F, 2.0F, 1.0F, PREVIEW_DURABILITY_COLORS[i3]);
            } else {
                ZelestaHud.missing(hudContext, this.pieceLayout, f10, f11, 26.0F, 26.0F);
            }
        }
    }
}
