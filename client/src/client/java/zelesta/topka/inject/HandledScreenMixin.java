package zelesta.topka.inject;

import java.util.HashMap;
import java.util.Map;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.client.gui.screen.ingame.InventoryScreen;
import net.minecraft.item.ItemStack;
import net.minecraft.screen.ScreenHandler;
import net.minecraft.screen.slot.Slot;
import net.minecraft.util.math.MathHelper;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import zelesta.engine.Client;
import zelesta.topka.features.module.impl.render.Animations;
import zelesta.topka.other.inventorypreset.InventoryPreset;
import zelesta.topka.other.inventorypreset.InventoryPresetManager;

@Environment(EnvType.CLIENT)
@Mixin({HandledScreen.class})
public abstract class HandledScreenMixin {
    @Shadow
    @Final
    protected ScreenHandler handler;
    @Shadow
    protected Slot focusedSlot;
    @Unique
    private final Map<Slot, Float> zelesta$slotScale = new HashMap<>();

    @Shadow
    public abstract ScreenHandler getScreenHandler();

    @Inject(method = "drawSlot(Lnet/minecraft/client/gui/DrawContext;Lnet/minecraft/screen/slot/Slot;II)V", at = @At("HEAD"), require = 0)
    private void zelesta$itemScaleHead(DrawContext context, Slot slot, int i, int i2, CallbackInfo ci) {
        Animations animations = Client.get() != null ? Client.get().moduleManager().get(Animations.class) : null;
        if (animations != null && animations.isEnabled() && animations.items.getValue()) {
            boolean flag = slot == this.focusedSlot && slot.hasStack();
            float start = this.zelesta$slotScale.getOrDefault(slot, 1.0F);
            float end = flag ? 1.25F : 1.0F;
            start = MathHelper.lerp(MathHelper.clamp(animations.itemSpeed(), 0.0F, 1.0F), start, end);
            this.zelesta$slotScale.put(slot, start);
            context.getMatrices().pushMatrix();
            context.getMatrices().translate(slot.x + 8, slot.y + 8);
            context.getMatrices().scale(start, start);
            context.getMatrices().translate(-(slot.x + 8), -(slot.y + 8));
        }
    }

    @Inject(method = "drawSlot(Lnet/minecraft/client/gui/DrawContext;Lnet/minecraft/screen/slot/Slot;II)V", at = @At("TAIL"), require = 0)
    private void zelesta$itemScaleTail(DrawContext context, Slot slot, int i, int i2, CallbackInfo ci) {
        Animations animations = Client.get() != null ? Client.get().moduleManager().get(Animations.class) : null;
        if (animations != null && animations.isEnabled() && animations.items.getValue()) {
            context.getMatrices().popMatrix();
        }
    }

    @Inject(
        method = {"drawSlot(Lnet/minecraft/client/gui/DrawContext;Lnet/minecraft/screen/slot/Slot;II)V"},
        at = {@At("TAIL")}
    )
    private void onDrawPresetSlot(DrawContext context, Slot slot, int i, int i2, CallbackInfo ci) {
        if ((Object)this instanceof InventoryScreen && Client.get() != null && Client.get().inventoryPresetManager() != null) {
            InventoryPresetManager inventoryPresetManager = Client.get().inventoryPresetManager();
            InventoryPreset inventoryPreset = inventoryPresetManager.activePreset().orElse(null);
            if (inventoryPreset != null) {
                int screenToLogicalSlot = InventoryPresetManager.screenToLogicalSlot(slot.id);
                if (screenToLogicalSlot >= 0) {
                    InventoryPreset.Entry slot2 = inventoryPreset.slot(screenToLogicalSlot);
                    if (!slot2.isEmpty()) {
                        InventoryPresetManager.SlotState slotState = inventoryPresetManager.stateFor(screenToLogicalSlot);

                        int color = switch (slotState) {
                            case CORRECT -> -12400277;
                            case WRONG_SLOT -> -1787569;
                            case MISSING -> -2073503;
                            default -> 0;
                        };
                        ItemStack stack = slot2.toStack();
                        if (slotState != InventoryPresetManager.SlotState.CORRECT && !stack.isEmpty()) {
                            context.drawItem(stack, slot.x, slot.y);
                            context.fill(slot.x, slot.y, slot.x + 16, slot.y + 16, 1695156746);
                            context.drawStackOverlay(MinecraftClient.getInstance().textRenderer, stack, slot.x, slot.y);
                        }

                        if (color != 0) {
                            context.fill(slot.x, slot.y, slot.x + 16, slot.y + 1, color);
                            context.fill(slot.x, slot.y + 15, slot.x + 16, slot.y + 16, color);
                            context.fill(slot.x, slot.y, slot.x + 1, slot.y + 16, color);
                            context.fill(slot.x + 15, slot.y, slot.x + 16, slot.y + 16, color);
                        }
                    }
                }
            }
        }
    }

    @Unique
    private boolean isAuctionScreen(String text) {
        return text.contains("Аукцион")
            || text.contains("Auction")
            || text.contains("Маркет")
            || text.contains("ꈁꀀꈂꌲꈂꀁ")
            || text.contains("Аукционы")
            || text.contains("Поиск:")
            || text.contains("Аукцион")
            || text.contains("Аукционы ")
            || text.equals("☃️ Аукцион")
            || text.startsWith("☃️ П:")
            || text.startsWith("☃️ Поиск:")
            || text.startsWith("0A2z")
            || text.contains("Поиск: ");
    }
}
