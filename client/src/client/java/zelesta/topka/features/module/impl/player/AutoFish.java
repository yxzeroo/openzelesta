package zelesta.topka.features.module.impl.player;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.entity.projectile.FishingBobberEntity;
import net.minecraft.item.Items;
import net.minecraft.network.packet.c2s.play.UpdateSelectedSlotC2SPacket;
import net.minecraft.network.packet.s2c.play.PlaySoundS2CPacket;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.Hand;
import net.minecraft.util.math.Vec3d;
import zelesta.topka.features.module.api.Category;
import zelesta.topka.features.module.api.Module;
import zelesta.topka.features.module.api.ModuleInfo;
import zelesta.topka.other.manager.event_impl.EventPacket;
import zelesta.topka.other.manager.event_impl.EventUpdate;
import zelesta.topka.other.manager.event_impl.WorldLoadEvent;
import zelesta.topka.other.manager.events.orbit.EventHandler;
import zelesta.topka.other.utils.aura.ReloadTimer;
import zelesta.topka.other.utils.other.Instance;

@ModuleInfo(
    name = "AutoFish",
    desc = "Auto fishing helper",
    category = Category.PLAYER
)
@Environment(EnvType.CLIENT)
public class AutoFish extends Module {
    private static final long CAST_DELAY_MILLIS = 350L;
    private static final long REEL_DELAY_MILLIS = 500L;
    private final ReloadTimer reloadTimer = new ReloadTimer();
    private final ReloadTimer reelTimer = new ReloadTimer();
    private boolean bitePending;
    private int selectedSlot = -1;
    private Hand rodHand = Hand.MAIN_HAND;

    public static AutoFish get() {
        return Instance.get(AutoFish.class);
    }

    @Override
    public void onEnable() {
        super.onEnable();
        this.resetState();
    }

    @Override
    public void onDisable() {
        this.restoreSlot();
        this.resetState();
        super.onDisable();
    }

    @EventHandler
    public void onUpdate(EventUpdate event) {
        if (mc.player == null || mc.world == null) {
            this.resetState();
        } else if (!this.isHoldingRod() && !this.selectRod()) {
            this.resetState();
        } else {
            FishingBobberEntity fishHook = mc.player.fishHook;
            if (this.bitePending) {
                if (this.reelTimer.finished(500.0)) {
                    this.useRod();
                    this.bitePending = false;
                    this.reloadTimer.reset();
                }
            } else {
                if (fishHook == null && this.reloadTimer.finished(350.0)) {
                    this.useRod();
                }
            }
        }
    }

    @EventHandler
    public void onPacket(EventPacket event) {
        if (!event.isSend()) {
            if (event.getPacket() instanceof PlaySoundS2CPacket playSoundS2CPacket) {
                if (!playSoundS2CPacket.getSound().value().id().equals(SoundEvents.ENTITY_FISHING_BOBBER_SPLASH.id())) {
                    return;
                }

                Vec3d vec = new Vec3d(playSoundS2CPacket.getX(), playSoundS2CPacket.getY(), playSoundS2CPacket.getZ());
                mc.execute(() -> {
                    if (this.isEnabled() && mc.player != null && mc.player.fishHook != null) {
                        if (vec.distanceTo(mc.player.fishHook.getEntityPos()) <= 1.2) {
                            this.bitePending = true;
                            this.reelTimer.reset();
                        }
                    }
                });
            }
        }
    }

    @EventHandler
    public void onWorldLoad(WorldLoadEvent event) {
        this.resetState();
    }

    private boolean isHoldingRod() {
        return mc.player.getMainHandStack().getItem() == Items.FISHING_ROD || mc.player.getOffHandStack().getItem() == Items.FISHING_ROD;
    }

    private boolean selectRod() {
        if (mc.player.getMainHandStack().getItem() == Items.FISHING_ROD) {
            this.rodHand = Hand.MAIN_HAND;
            return true;
        } else if (mc.player.getOffHandStack().getItem() == Items.FISHING_ROD) {
            this.rodHand = Hand.OFF_HAND;
            return true;
        } else {
            int rodSlot = this.rodSlot();
            if (rodSlot == -1) {
                return false;
            } else {
                if (mc.player.getInventory().getSelectedSlot() != rodSlot) {
                    this.selectedSlot = mc.player.getInventory().getSelectedSlot();
                    this.selectSlot(rodSlot);
                }

                this.rodHand = Hand.MAIN_HAND;
                return true;
            }
        }
    }

    private int rodSlot() {
        for (int i = 0; i < 9; i++) {
            if (mc.player.getInventory().getStack(i).getItem() == Items.FISHING_ROD) {
                return i;
            }
        }

        return -1;
    }

    private void useRod() {
        mc.interactionManager.interactItem(mc.player, this.rodHand);
        mc.player.swingHand(this.rodHand);
        this.reloadTimer.reset();
        this.reelTimer.reset();
    }

    private void selectSlot(int selectedSlot) {
        mc.player.getInventory().setSelectedSlot(selectedSlot);
        mc.player.networkHandler.sendPacket(new UpdateSelectedSlotC2SPacket(selectedSlot));
    }

    private void restoreSlot() {
        if (mc.player != null) {
            if (this.selectedSlot >= 0 && mc.player.getInventory().getSelectedSlot() != this.selectedSlot) {
                this.selectSlot(this.selectedSlot);
            }
        }
    }

    private void resetState() {
        this.reloadTimer.reset();
        this.reelTimer.reset();
        this.bitePending = false;
        this.selectedSlot = -1;
        this.rodHand = Hand.MAIN_HAND;
    }
}
