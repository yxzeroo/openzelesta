package zelesta.topka.features.module.impl.player.basefinder;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.item.Items;

@Environment(EnvType.CLIENT)
public final class BaseRations {
    private static final int RIPTIDE_CHARGE_TICKS = 13;
    private static final int RELAUNCH_DELAY_TICKS = 24;
    private static final int MAX_HOLD_TICKS = 80;
    private static final int USE_START_GRACE_TICKS = 4;
    private boolean holding;
    private int ticks;
    private int holdTicks;
    private int nextUseTick;

    public boolean can(ClientPlayerEntity player, BaseKit baseKit) {
        return baseKit.trident != -1 && baseKit.riptide > 0 && player.isTouchingWaterOrRain() && !player.hasVehicle();
    }

    public boolean holding() {
        return this.holding;
    }

    public void stop(MinecraftClient client) {
        if (this.holding) {
            this.holding = false;
            client.options.useKey.setPressed(false);
        }
    }

    public boolean tick(MinecraftClient client, ClientPlayerEntity player, BaseKit baseKit, boolean flag) {
        this.ticks++;
        if (!this.holding) {
            if (!flag || this.ticks < this.nextUseTick || !this.can(player, baseKit) || client.currentScreen != null) {
                return false;
            } else if (baseKit.trident >= 9) {
                BaseInventory.toHotbar(client, player, baseKit.trident, baseKit.hotbarRoom(player));
                this.nextUseTick = this.ticks + 6;
                return false;
            } else if (player.getInventory().getSelectedSlot() != baseKit.trident) {
                BaseInventory.select(player, baseKit.trident);
                return true;
            } else {
                this.holding = true;
                this.holdTicks = 0;
                client.options.useKey.setPressed(true);
                return true;
            }
        } else {
            this.holdTicks++;
            boolean flag2 = player.isUsingItem() && player.getActiveItem().isOf(Items.TRIDENT);
            if (!flag2 && this.holdTicks > USE_START_GRACE_TICKS) {
                this.stop(client);
                this.nextUseTick = this.ticks + 24;
                return true;
            } else if (this.holdTicks >= RIPTIDE_CHARGE_TICKS && player.isTouchingWaterOrRain()) {
                this.stop(client);
                this.nextUseTick = this.ticks + 24;
                return true;
            } else if (this.holdTicks > 80) {
                this.stop(client);
                this.nextUseTick = this.ticks + 80;
                return false;
            } else {
                client.options.useKey.setPressed(true);
                return true;
            }
        }
    }
}
