package zelesta.topka.inject;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.Element;
import net.minecraft.client.gui.screen.ingame.InventoryScreen;
import net.minecraft.client.input.KeyInput;
import net.minecraft.screen.slot.SlotActionType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import zelesta.engine.Client;
import zelesta.topka.other.inventorypreset.InventoryPresetManager;
import zelesta.topka.other.utils.dialog.PopupManager;

@Environment(EnvType.CLIENT)
@Mixin({Element.class})
public interface ElementMixin {
    @Inject(method = "mouseScrolled(DDDD)Z", at = @At("HEAD"), cancellable = true)
    default void zelesta$dialogMouseScrolled(double d, double d2, double d3, double d4, CallbackInfoReturnable<Boolean> cir) {
        if (PopupManager.isActive()) {
            cir.setReturnValue(true);
        }
    }

    @Inject(method = "keyPressed(Lnet/minecraft/client/input/KeyInput;)Z", at = @At("HEAD"), cancellable = true)
    default void zelesta$dialogKeyPressed(KeyInput keyInput, CallbackInfoReturnable<Boolean> cir) {
        if (PopupManager.isActive()) {
            if (keyInput.key() == 256) {
                PopupManager.onEsc();
            }

            cir.setReturnValue(true);
        }
    }

    @Inject(method = "mouseReleased(Lnet/minecraft/client/gui/Click;)Z", at = @At("HEAD"), cancellable = true)
    default void zelesta$dropAllMouseReleased(Click click, CallbackInfoReturnable<Boolean> cir) {
        if (this instanceof InventoryScreen && click.button() == 0) {
            MinecraftClient client = MinecraftClient.getInstance();
            if (client.player != null && client.interactionManager != null) {
                HandledScreenAccessor thisValue = (HandledScreenAccessor)this;
                int i = thisValue.getScreenX() + 3;
                int i2 = thisValue.getScreenY() - 15;
                if (!(click.x() < i) && !(click.x() > i + 52) && !(click.y() < i2) && !(click.y() > i2 + 12)) {
                    int syncId = client.player.currentScreenHandler.syncId;
                    int i3 = client.player.currentScreenHandler.slots.size();

                    for (int j = 0; j < i3; j++) {
                        if (client.player.currentScreenHandler.slots.get(j).hasStack()) {
                            client.interactionManager.clickSlot(syncId, j, 1, SlotActionType.THROW, client.player);
                        }
                    }

                    cir.setReturnValue(true);
                }
            }
        }
    }

    @Inject(method = "mouseClicked(Lnet/minecraft/client/gui/Click;Z)Z", at = @At("HEAD"), cancellable = true)
    default void zelesta$clickPresetUi(Click click, boolean flag, CallbackInfoReturnable<Boolean> cir) {
        if (this instanceof InventoryScreen && MinecraftClient.getInstance() != null && click.button() == 0 && Client.get() != null) {
            InventoryPresetManager inventoryPresetManager = Client.get().inventoryPresetManager();
            if (inventoryPresetManager != null && !inventoryPresetManager.activePreset().isEmpty()) {
                HandledScreenAccessor thisValue = (HandledScreenAccessor)this;
                int screenX = thisValue.getScreenX();
                int screenY = thisValue.getScreenY();
                double d = click.x();
                double d2 = click.y();
                Map<String, InventoryPresetManager.MissingItem> missingItems = inventoryPresetManager.missingItems();
                List<InventoryPresetManager.MissingItem> data2s = new ArrayList<>(missingItems.values());
                int i = Math.min(8, Math.max(1, data2s.size()));
                int i2 = inventoryPresetManager.missingScroll(data2s.size(), i);
                int i3 = screenX + 182;
                int i4 = screenY + 8;
                int i5 = 118;
                int i6 = 21;
                int i7 = i4 + 25;

                for (int j = i2; j < Math.min(data2s.size(), i2 + i); j++) {
                    InventoryPresetManager.MissingItem data = data2s.get(j);
                    if (zelesta$inside(d, d2, i3 + 4, i7, i5 - 8, i6 - 2)) {
                        inventoryPresetManager.searchAuction(data);
                        cir.setReturnValue(true);
                        return;
                    }

                    i7 += i6;
                }

                if (missingItems.isEmpty()) {
                    i7 += i6;
                }

                int i8 = 31 + i * i6 + 27;
                int i9 = i4 + i8 - 23;
                if (zelesta$inside(d, d2, i3 + 5, i9, i5 - 10, 18)) {
                    if (inventoryPresetManager.isArranging()) {
                        inventoryPresetManager.cancelArrange(true);
                    } else {
                        inventoryPresetManager.startArrange();
                    }

                    cir.setReturnValue(true);
                }
            }
        }
    }

    @Inject(method = "mouseScrolled(DDDD)Z", at = @At("HEAD"), cancellable = true)
    default void zelesta$scrollPresetMissing(double d, double d2, double d3, double d4, CallbackInfoReturnable<Boolean> cir) {
        if (this instanceof InventoryScreen && Client.get() != null) {
            InventoryPresetManager inventoryPresetManager = Client.get().inventoryPresetManager();
            if (inventoryPresetManager != null && !inventoryPresetManager.activePreset().isEmpty()) {
                int i = inventoryPresetManager.missingItems().size();
                if (i > 8) {
                    HandledScreenAccessor thisValue = (HandledScreenAccessor)this;
                    int i2 = thisValue.getScreenX() + 182;
                    int i3 = thisValue.getScreenY() + 8;
                    int i4 = 226;
                    if (zelesta$inside(d, d2, i2, i3, 118, i4)) {
                        inventoryPresetManager.scrollMissing(d4 < 0.0 ? 1 : -1, i, 8);
                        cir.setReturnValue(true);
                    }
                }
            }
        }
    }

    @Unique
    private static boolean zelesta$inside(double d, double d2, int i, int i2, int i3, int i4) {
        return d >= i && d < i + i3 && d2 >= i2 && d2 < i2 + i4;
    }
}
