package zelesta.topka.features.module.impl.player;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.gui.screen.ChatScreen;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.ingame.AbstractSignEditScreen;
import net.minecraft.client.gui.screen.ingame.BookEditScreen;
import net.minecraft.client.gui.screen.ingame.GenericContainerScreen;
import net.minecraft.client.gui.screen.ingame.InventoryScreen;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.network.packet.Packet;
import net.minecraft.network.packet.c2s.play.ClickSlotC2SPacket;
import net.minecraft.network.packet.c2s.play.ClientCommandC2SPacket;
import net.minecraft.network.packet.c2s.play.ClientCommandC2SPacket.Mode;
import net.minecraft.network.packet.c2s.play.CraftRequestC2SPacket;
import net.minecraft.network.packet.c2s.play.PlayerMoveC2SPacket.PositionAndOnGround;
import zelesta.topka.features.module.api.Category;
import zelesta.topka.features.module.api.Module;
import zelesta.topka.features.module.api.ModuleInfo;
import zelesta.topka.features.module.api.settings.impl.BooleanSetting;
import zelesta.topka.features.module.api.settings.impl.ModeSetting;
import zelesta.topka.other.manager.event_impl.EventPacket;
import zelesta.topka.other.manager.event_impl.EventUpdate;
import zelesta.topka.other.manager.event_impl.ScreenCloseEvent;
import zelesta.topka.other.manager.event_impl.WorldLoadEvent;
import zelesta.topka.other.manager.events.orbit.EventHandler;
import zelesta.topka.other.screen.ClickGuiScreen;
import zelesta.topka.other.utils.other.TimerUtil;
import zelesta.topka.other.utils.player.KeyUtil;

@ModuleInfo(
    name = "Inventory Move",
    desc = "Move inside GUIs",
    category = Category.MOVEMENT
)
@Environment(EnvType.CLIENT)
public class InventoryMove extends Module {
    private static final double STRICT_NCP_OFFSET = 0.0656;
    private static final double STRICT_NCP_2_OFFSET = 2.71875E-7;
    public final ModeSetting mode = new ModeSetting(
        this, "Type", "Normal", "Legit", "FunTime", "Strict NCP", "Strict NCP 2", "Matrix NCP", "Disable Clicks"
    );
    public final BooleanSetting rotateOnArrows = new BooleanSetting(this, "Rotate on arrows", true);
    public final BooleanSetting sneak = new BooleanSetting(this, "Sneak", false);
    private final List<Packet<?>> heldClicks = new ArrayList<>();
    private final Set<Packet<?>> resentClicks = new HashSet<>();
    private final TimerUtil timerUtil = new TimerUtil();
    private boolean closePending = false;
    private long closeAt = 0L;
    private int legitStopTicks = 0;
    private boolean resumeSprint = false;

    @Override
    public void onDisable() {
        super.onDisable();
        this.resumeSprint = false;
        this.setMovementKeys(false);
        this.heldClicks.clear();
        this.resentClicks.clear();
        this.closePending = false;
    }

    @EventHandler
    public void onWorldLoad(WorldLoadEvent event) {
        this.resumeSprint = false;
        this.heldClicks.clear();
        this.resentClicks.clear();
        this.closePending = false;
        this.legitStopTicks = 0;
    }

    @EventHandler
    public void onUpdate(EventUpdate event) {
        if (mc.player != null) {
            if (this.resumeSprint && mc.player.networkHandler != null) {
                this.resumeSprint = false;
                mc.player.networkHandler.sendPacket(new ClientCommandC2SPacket(mc.player, Mode.START_SPRINTING));
            }

            if (this.closePending && System.currentTimeMillis() >= this.closeAt) {
                this.closePending = false;
                if (mc.getNetworkHandler() != null) {
                    for (Packet packet : this.heldClicks) {
                        this.resentClicks.add(packet);
                        mc.getNetworkHandler().getConnection().send(packet, null);
                    }
                }

                this.heldClicks.clear();
                if (mc.player != null) {
                    mc.execute(
                        () -> {
                            if (mc.player != null) {
                                KeyBinding[] keyBindings = new KeyBinding[]{
                                    mc.options.forwardKey,
                                    mc.options.backKey,
                                    mc.options.leftKey,
                                    mc.options.rightKey,
                                    mc.options.jumpKey,
                                    mc.options.sprintKey
                                };
                                this.syncKeys(keyBindings);
                                mc.player.closeHandledScreen();
                            }
                        }
                    );
                }
            }

            if (this.legitStopTicks > 0) {
                this.legitStopTicks--;
                this.setMovementKeys(false);
            } else {
                if (this.isScreenAllowed(mc.currentScreen)) {
                    KeyBinding[] keyBindings2 = new KeyBinding[]{
                        mc.options.forwardKey,
                        mc.options.backKey,
                        mc.options.leftKey,
                        mc.options.rightKey,
                        mc.options.jumpKey,
                        mc.options.sprintKey
                    };
                    this.syncKeys(keyBindings2);
                    if (this.sneak.getValue()) {
                        mc.options.sneakKey.setPressed(KeyUtil.isDown(mc.options.sneakKey));
                    }

                    if (this.rotateOnArrows.getValue()) {
                        float cursorDeltaX = 0.0F;
                        float cursorDeltaY = 0.0F;
                        if (InputUtil.isKeyPressed(mc.getWindow(), 264)) {
                            cursorDeltaY += 30.0F;
                        }

                        if (InputUtil.isKeyPressed(mc.getWindow(), 265)) {
                            cursorDeltaY -= 30.0F;
                        }

                        if (InputUtil.isKeyPressed(mc.getWindow(), 262)) {
                            cursorDeltaX += 30.0F;
                        }

                        if (InputUtil.isKeyPressed(mc.getWindow(), 263)) {
                            cursorDeltaX -= 30.0F;
                        }

                        if (cursorDeltaX != 0.0F || cursorDeltaY != 0.0F) {
                            mc.player.changeLookDirection(cursorDeltaX, cursorDeltaY);
                        }
                    }
                }
            }
        }
    }

    private void sendRaisedPosition(double y) {
        if (mc.player.isOnGround() && mc.world.isSpaceEmpty(mc.player, mc.player.getBoundingBox().offset(0.0, y, 0.0))) {
            if (mc.player.isSprinting()) {
                mc.player.networkHandler.sendPacket(new ClientCommandC2SPacket(mc.player, Mode.STOP_SPRINTING));
                this.resumeSprint = true;
            }

            mc.player
                .networkHandler
                .sendPacket(
                    new PositionAndOnGround(
                        mc.player.getX(), mc.player.getY() + y, mc.player.getZ(), false, mc.player.horizontalCollision
                    )
                );
        }
    }

    public boolean isScreenAllowed(Screen screen) {
        if (screen == null) {
            return false;
        } else if (screen instanceof ChatScreen) {
            return false;
        } else if (screen instanceof AbstractSignEditScreen) {
            return false;
        } else {
            return screen instanceof BookEditScreen ? false : !(screen instanceof ClickGuiScreen) || !ClickGuiScreen.searchActive;
        }
    }

    public boolean isMoving() {
        return mc.player == null ? false : mc.player.input.getMovementInput().y != 0.0F || mc.player.input.getMovementInput().x != 0.0F;
    }

    @EventHandler
    public void onPacket(EventPacket event) {
        if (!(event.getPacket() instanceof CraftRequestC2SPacket)) {
            if (event.getPacket() instanceof ClickSlotC2SPacket clickSlotC2SPacket) {
                if (this.resentClicks.contains(clickSlotC2SPacket)) {
                    this.resentClicks.remove(clickSlotC2SPacket);
                } else {
                    if (event.isSend()) {
                        if (mc.player != null && (this.isMoving() || mc.options.jumpKey.isPressed()) && !mc.player.isGliding()) {
                            if (this.mode.is("Disable Clicks")) {
                                event.cancel();
                                return;
                            }

                            if (this.mode.is("Strict NCP") || this.mode.is("Strict NCP 2")) {
                                this.sendRaisedPosition(this.mode.is("Strict NCP") ? STRICT_NCP_OFFSET : STRICT_NCP_2_OFFSET);
                            }

                            if (this.mode.is("Matrix NCP") && mc.player.networkHandler != null) {
                                mc.player.networkHandler.sendPacket(new ClientCommandC2SPacket(mc.player, Mode.STOP_SPRINTING));
                                mc.options.forwardKey.setPressed(false);
                            }
                        }

                        if (this.mode.is("Legit")) {
                            this.legitStopTicks = 2;
                        }

                        if (this.mode.is("FunTime") && (this.isMoving() || mc.options.jumpKey.isPressed())) {
                            boolean flag3 = mc.currentScreen instanceof InventoryScreen
                                || mc.currentScreen instanceof GenericContainerScreen;
                            if (flag3) {
                                this.heldClicks.add(clickSlotC2SPacket);
                                event.cancel();
                            }
                        }
                    }
                }
            }
        }
    }

    @EventHandler
    public void onClose(ScreenCloseEvent event) {
        if (this.mode.is("FunTime")) {
            boolean flag3 = mc.currentScreen instanceof InventoryScreen || mc.currentScreen instanceof GenericContainerScreen;
            if (flag3 && !this.heldClicks.isEmpty()) {
                event.cancel();
                this.timerUtil.reset();
                this.closeAt = System.currentTimeMillis() + 60L;
                this.closePending = true;
            }
        }
    }

    private void syncKeys(KeyBinding[] pressedInternal) {
        for (KeyBinding keyBinding : pressedInternal) {
            keyBinding.setPressed(KeyUtil.isDown(keyBinding));
        }
    }

    private void setMovementKeys(boolean movementKeys) {
        KeyBinding[] keyBindings = new KeyBinding[]{
            mc.options.forwardKey, mc.options.backKey, mc.options.leftKey, mc.options.rightKey, mc.options.jumpKey, mc.options.sprintKey
        };

        for (KeyBinding keyBinding : keyBindings) {
            keyBinding.setPressed(movementKeys);
        }
    }
}
