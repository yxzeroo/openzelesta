package zelesta.topka.features.module.impl.movement;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.item.Items;
import net.minecraft.network.packet.c2s.play.PlayerInteractItemC2SPacket;
import net.minecraft.network.packet.c2s.play.UpdateSelectedSlotC2SPacket;
import net.minecraft.util.Hand;
import zelesta.topka.features.module.api.Category;
import zelesta.topka.features.module.api.Module;
import zelesta.topka.features.module.api.ModuleInfo;
import zelesta.topka.features.module.api.settings.impl.BindSetting;
import zelesta.topka.features.module.api.settings.impl.BooleanSetting;
import zelesta.topka.features.module.api.settings.impl.ModeSetting;
import zelesta.topka.features.module.api.settings.impl.SliderSetting;
import zelesta.topka.other.manager.event_impl.EventJump;
import zelesta.topka.other.manager.event_impl.EventKey;
import zelesta.topka.other.manager.event_impl.EventUpdate;
import zelesta.topka.other.manager.events.orbit.EventHandler;
import zelesta.topka.other.manager.rotation.Rotation;
import zelesta.topka.other.manager.rotation.RotationComponent;
import zelesta.topka.other.utils.aura.ReloadTimer;
import zelesta.topka.other.utils.math.InvUtil;
import zelesta.topka.other.utils.notification.NotificationManager;
import zelesta.topka.other.utils.other.Instance;

@ModuleInfo(
    name = "Wind Hop",
    desc = "Wind charge jumps",
    category = Category.MOVEMENT
)
@Environment(EnvType.CLIENT)
public class WindHop extends Module {
    public final ModeSetting mode = new ModeSetting(this, "Mode", "Landing", "Jump boost", "Manual");
    public final SliderSetting minFall = new SliderSetting(this, "Min fall distance", 4.0F, 1.0F, 20.0F, 0.5F)
        .setVisible(() -> this.mode.is("Landing"));
    public final BooleanSetting lookDown = new BooleanSetting(this, "Look down", true).setVisible(() -> this.mode.is("Landing"));
    public final BooleanSetting jumpPrediction = new BooleanSetting(this, "Jump prediction", true)
        .setVisible(() -> this.mode.is("Jump boost"));
    public final BindSetting throwKey = new BindSetting(this, "Throw bind").setVisible(() -> this.mode.is("Manual"));
    public final SliderSetting cooldown = new SliderSetting(this, "Cooldown", 1.0F, 0.2F, 5.0F, 0.1F);
    private final ReloadTimer reloadTimer = new ReloadTimer();
    private final ReloadTimer warningTimer = new ReloadTimer();
    private boolean chargeThrown;
    private int jumpCount;
    private int predictedJumpCount;
    private int throwTicks;
    private boolean throwPending;

    public static WindHop get() {
        return Instance.get(WindHop.class);
    }

    @Override
    public void onDisable() {
        super.onDisable();
        this.resetJumpState();
        this.throwPending = false;
        this.throwTicks = 0;
    }

    private void resetJumpState() {
        this.chargeThrown = false;
        this.jumpCount = 0;
        this.predictedJumpCount = 0;
    }

    @EventHandler
    public void onKey(EventKey event) {
        if (this.mode.is("Manual") && mc.player != null && mc.world != null) {
            if (this.throwKey.get() != -1 && event.getKey() == this.throwKey.get()) {
                if (!this.throwPending) {
                    if (this.reloadTimer.finished(100.0)) {
                        if (InvUtil.getItemIndex(Items.WIND_CHARGE) == -1 && this.windChargeSlot() == -1) {
                            if (this.warningTimer.every(5000.0)) {
                                NotificationManager.send("Wind Hop: no wind charges in inventory", NotificationManager.Type.WARNING, 3000L);
                            }
                        } else {
                            this.throwPending = true;
                            this.throwTicks = 0;
                            this.reloadTimer.reset();
                        }
                    }
                }
            }
        }
    }

    @EventHandler
    public void onJump(EventJump event) {
        if (this.mode.is("Jump boost") && mc.player != null) {
            this.resetJumpState();
            if (this.jumpPrediction.getValue()) {
                this.predictedJumpCount = 1 + (int)(Math.random() * 3.0);
            } else if (this.windChargeSlot() != -1) {
                this.useWindChargeDown(mc.player.getYaw());
                this.chargeThrown = true;
            }
        }
    }

    @EventHandler
    public void onUpdate(EventUpdate event) {
        if (mc.player != null && mc.world != null && mc.interactionManager != null) {
            if (this.mode.is("Manual")) {
                this.tickManualThrow();
            } else if (this.mode.is("Jump boost")) {
                if (mc.player.isOnGround()) {
                    this.resetJumpState();
                } else if (!this.chargeThrown && this.reloadTimer.finished(this.cooldown.getValue() * 1000.0F)) {
                    if (this.windChargeSlot() != -1) {
                        this.jumpCount++;
                        if (this.predictedJumpCount <= 0 || this.jumpCount >= this.predictedJumpCount) {
                            this.useWindChargeDown(mc.player.getYaw() + (float)((Math.random() * 2.0 - 1.0) * 4.0));
                            this.chargeThrown = true;
                        }
                    }
                }
            } else if (!mc.player.isOnGround()
                && !mc.player.isGliding()
                && !mc.player.isClimbing()
                && !mc.player.isSubmergedInWater()
                && !mc.player.hasVehicle()) {
                if (!(mc.player.fallDistance < this.minFall.getValue().floatValue())) {
                    if (this.reloadTimer.finished(this.cooldown.getValue() * 1000.0F)) {
                        int selectedSlot = this.windChargeSlot();
                        if (selectedSlot == -1) {
                            if (this.warningTimer.every(5000.0)) {
                                NotificationManager.send("Wind Hop: no wind charges in hotbar", NotificationManager.Type.WARNING, 3000L);
                            }
                        } else {
                            boolean lookDown = this.lookDown.getValue();
                            if (lookDown) {
                                RotationComponent.update(new Rotation(mc.player.getYaw(), 90.0F), 180.0F, 180.0F, 0, 16);
                            }

                            float pitch = lookDown ? 90.0F : mc.player.getPitch();
                            int selectedSlot2 = mc.player.getInventory().getSelectedSlot();
                            if (selectedSlot != selectedSlot2) {
                                mc.player.networkHandler.sendPacket(new UpdateSelectedSlotC2SPacket(selectedSlot));
                            }

                            InvUtil.sendSequencedPacket(
                                sequence -> new PlayerInteractItemC2SPacket(Hand.MAIN_HAND, sequence, mc.player.getYaw(), pitch)
                            );
                            if (selectedSlot != selectedSlot2) {
                                mc.player.networkHandler.sendPacket(new UpdateSelectedSlotC2SPacket(selectedSlot2));
                            }

                            this.reloadTimer.reset();
                        }
                    }
                }
            }
        }
    }

    private void tickManualThrow() {
        if (this.throwPending) {
            this.throwTicks++;
            RotationComponent.update(new Rotation(mc.player.getYaw(), 90.0F), 360.0F, 360.0F, 2, 200);
            boolean flag3 = mc.player.getPitch() >= 80.0F && this.throwTicks >= 2;
            if (flag3) {
                InvUtil.inventorySwapClick(Items.WIND_CHARGE, true);
                this.throwPending = false;
            } else {
                if (this.throwTicks > 10) {
                    this.throwPending = false;
                    RotationComponent.resetParentTimeout();
                }
            }
        }
    }

    private void useWindChargeDown(float yaw) {
        int selectedSlot = this.windChargeSlot();
        if (selectedSlot != -1) {
            int selectedSlot2 = mc.player.getInventory().getSelectedSlot();
            if (selectedSlot != selectedSlot2) {
                mc.player.networkHandler.sendPacket(new UpdateSelectedSlotC2SPacket(selectedSlot));
            }

            float pitch = 78.0F + (float)(Math.random() * 12.0);
            InvUtil.sendSequencedPacket(sequence -> new PlayerInteractItemC2SPacket(Hand.MAIN_HAND, sequence, yaw, pitch));
            if (selectedSlot != selectedSlot2) {
                mc.player.networkHandler.sendPacket(new UpdateSelectedSlotC2SPacket(selectedSlot2));
            }

            this.reloadTimer.reset();
        }
    }

    private int windChargeSlot() {
        for (int i = 0; i < 9; i++) {
            if (mc.player.getInventory().getStack(i).isOf(Items.WIND_CHARGE)) {
                return i;
            }
        }

        return -1;
    }
}
