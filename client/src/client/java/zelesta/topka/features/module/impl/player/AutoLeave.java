package zelesta.topka.features.module.impl.player;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.gui.screen.ingame.GenericContainerScreen;
import net.minecraft.entity.TntEntity;
import net.minecraft.entity.decoration.EndCrystalEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Items;
import net.minecraft.screen.GenericContainerScreenHandler;
import net.minecraft.screen.slot.Slot;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.text.Text;
import zelesta.engine.Client;
import zelesta.topka.features.module.api.Category;
import zelesta.topka.features.module.api.Module;
import zelesta.topka.features.module.api.ModuleInfo;
import zelesta.topka.features.module.api.settings.impl.BooleanSetting;
import zelesta.topka.features.module.api.settings.impl.ModeSetting;
import zelesta.topka.features.module.api.settings.impl.SliderSetting;
import zelesta.topka.features.module.api.settings.impl.StringSetting;
import zelesta.topka.other.manager.event_impl.EventTick;
import zelesta.topka.other.manager.event_impl.WorldLoadEvent;
import zelesta.topka.other.manager.events.orbit.EventHandler;
import zelesta.topka.other.utils.math.ChatUtil;
import zelesta.topka.other.utils.math.ServerUtil;
import zelesta.topka.other.utils.math.StopWatch;
import zelesta.topka.other.utils.other.Instance;

@ModuleInfo(
    name = "Auto Leave",
    desc = "Leaves on danger",
    category = Category.PLAYER
)
@Environment(EnvType.CLIENT)
public class AutoLeave extends Module {
    public final ModeSetting leaveMode = new ModeSetting(this, "Command", "/hub", "/spawn", "/darena", "Custom", "Disconnect");
    public final StringSetting customCommand = new StringSetting(this, "Custom command", "/warp pvp")
        .setVisible(() -> this.leaveMode.is("Custom"));
    public final BooleanSetting ignoreFriends = new BooleanSetting(this, "Ignore friends", true);
    public final BooleanSetting onLowHealth = new BooleanSetting(this, "Low health", false);
    public final SliderSetting healthThreshold = new SliderSetting(this, "Health threshold", 6.0F, 1.0F, 20.0F, 0.5F)
        .setVisible(this.onLowHealth::getValue);
    public final BooleanSetting onPlayerNearby = new BooleanSetting(this, "Nearby player", true);
    public final SliderSetting playerRange = new SliderSetting(this, "Player distance", 20.0F, 10.0F, 50.0F, 1.0F);
    public final BooleanSetting onPvpEnd = new BooleanSetting(this, "PvP ended", false);
    public final BooleanSetting onCrystal = new BooleanSetting(this, "End crystal nearby", false);
    public final SliderSetting crystalDistance = new SliderSetting(this, "Crystal distance", 4.0F, 1.0F, 16.0F, 0.5F)
        .setVisible(this.onCrystal::getValue);
    public final BooleanSetting onTnt = new BooleanSetting(this, "TNT nearby", false);
    public final SliderSetting tntDistance = new SliderSetting(this, "TNT distance", 6.0F, 1.0F, 16.0F, 0.5F)
        .setVisible(this.onTnt::getValue);
    public final SliderSetting tntFuse = new SliderSetting(this, "Max TNT fuse", 40.0F, 0.0F, 80.0F, 5.0F).setVisible(this.onTnt::getValue);
    private final StopWatch stopWatch = new StopWatch();
    private boolean awaitingArenaItem = false;
    private boolean awaitingTeleport = false;
    private int arenaWaitTicks = 0;
    private boolean wasInPvp = false;
    private static final long CHECK_DELAY_MILLIS = 5000L;
    private static final long LEAVE_COOLDOWN_MILLIS = 10000L;
    private long lastLeaveMillis = 0L;

    public static AutoLeave get() {
        return Instance.get(AutoLeave.class);
    }

    @EventHandler
    public void onWorldLoad(WorldLoadEvent event) {
        if (this.awaitingTeleport) {
            this.awaitingTeleport = false;
            this.setEnabled(false);
        }

        this.awaitingArenaItem = false;
        this.arenaWaitTicks = 0;
        this.wasInPvp = false;
    }

    @EventHandler
    public void onTick(EventTick event) {
        if (mc.player != null && mc.world != null) {
            if (this.awaitingTeleport && !this.leaveMode.is("/darena")) {
                double d = Math.abs(mc.player.getX());
                double d2 = Math.abs(mc.player.getZ());
                if (d <= 5.0 && d2 <= 5.0) {
                    ChatUtil.addChatMessage("§e[AutoLeave] §aTeleport successful, disabling.");
                    this.awaitingTeleport = false;
                    this.setEnabled(false);
                    return;
                }
            }

            if (this.awaitingArenaItem) {
                this.arenaWaitTicks++;
                if (mc.currentScreen instanceof GenericContainerScreen genericContainerScreen) {
                    GenericContainerScreenHandler screenHandler = genericContainerScreen.getScreenHandler();
                    int i = screenHandler.getRows() * 9;

                    for (int j = 0; j < i; j++) {
                        Slot slot = screenHandler.getSlot(j);
                        if (slot.hasStack() && slot.getStack().getItem() == Items.PUFFERFISH) {
                            mc.interactionManager.clickSlot(screenHandler.syncId, j, 0, SlotActionType.PICKUP, mc.player);
                            this.awaitingArenaItem = false;
                            this.arenaWaitTicks = 0;
                            return;
                        }
                    }

                    if (this.arenaWaitTicks > 40) {
                        this.awaitingArenaItem = false;
                        this.arenaWaitTicks = 0;
                    }
                } else if (this.arenaWaitTicks > 60) {
                    this.awaitingArenaItem = false;
                    this.arenaWaitTicks = 0;
                }
            } else if (System.currentTimeMillis() - this.lastLeaveMillis >= LEAVE_COOLDOWN_MILLIS) {
                if (this.stopWatch.hasTimePassed(CHECK_DELAY_MILLIS)) {
                    boolean flag4 = false;
                    String text = "";
                    if (this.onLowHealth.getValue()
                        && mc.player.getHealth() + mc.player.getAbsorptionAmount() <= this.healthThreshold.getValue()) {
                        flag4 = true;
                        text = "Low health";
                    }

                    if (this.onPlayerNearby.getValue()) {
                        float playerRange = this.playerRange.getValue();

                        for (PlayerEntity player : mc.world.getPlayers()) {
                            if (player != mc.player
                                && player.isAlive()
                                && (!this.ignoreFriends.getValue() || !Client.get().friendManager().isFriend(player.getName().getString()))) {
                                double distanceTo = mc.player.distanceTo(player);
                                if (distanceTo <= playerRange) {
                                    flag4 = true;
                                    text = "Player " + player.getName().getString() + " nearby (" + (int)distanceTo + "m)";
                                    break;
                                }
                            }
                        }
                    }

                    boolean pvp = ServerUtil.isPvp();
                    boolean flag5 = this.wasInPvp && !pvp;
                    this.wasInPvp = pvp;
                    if (!flag4 && this.onPvpEnd.getValue() && flag5) {
                        flag4 = true;
                        text = "PvP ended";
                    }

                    if (!flag4 && this.onCrystal.getValue()) {
                        double floatValue = this.crystalDistance.getValue().floatValue();

                        for (EndCrystalEntity entity : mc.world
                            .getEntitiesByClass(EndCrystalEntity.class, mc.player.getBoundingBox().expand(floatValue), endCrystalEntity -> true)) {
                            if (mc.player.distanceTo(entity) <= floatValue) {
                                flag4 = true;
                                text = "End crystal nearby";
                                break;
                            }
                        }
                    }

                    if (!flag4 && this.onTnt.getValue()) {
                        double tntDistance = this.tntDistance.getValue().floatValue();

                        for (TntEntity entity2 : mc.world
                            .getEntitiesByClass(TntEntity.class, mc.player.getBoundingBox().expand(tntDistance), tntEntity -> tntEntity.getFuse() >= 0)) {
                            if (mc.player.distanceTo(entity2) <= tntDistance && entity2.getFuse() <= this.tntFuse.getValue().intValue()) {
                                flag4 = true;
                                text = "TNT nearby";
                                break;
                            }
                        }
                    }

                    if (flag4) {
                        this.leave(text);
                    }
                }
            }
        }
    }

    private void leave(String text) {
        this.stopWatch.reset();
        this.lastLeaveMillis = System.currentTimeMillis();
        String leaveMode = this.leaveMode.getValue();
        ChatUtil.addChatMessage("§e[AutoLeave] §c" + text + " §7→ §a" + leaveMode);
        switch (leaveMode) {
            case "Disconnect" -> mc.world.disconnect(Text.literal("AutoLeave"));
            case "/hub" -> {
                mc.player.networkHandler.sendChatCommand("hub");
                this.awaitingTeleport = true;
            }
            case "/spawn" -> {
                mc.player.networkHandler.sendChatCommand("spawn");
                this.awaitingTeleport = true;
            }
            case "/darena" -> {
                mc.player.networkHandler.sendChatCommand("darena");
                this.awaitingArenaItem = true;
                this.arenaWaitTicks = 0;
            }
            case "Custom" -> {
                String content = this.customCommand.getValue().trim();
                if (content.startsWith("/")) {
                    mc.player.networkHandler.sendChatCommand(content.substring(1));
                } else if (!content.isEmpty()) {
                    mc.player.networkHandler.sendChatMessage(content);
                }

                this.awaitingTeleport = true;
            }
        }
    }

    @Override
    public void onDisable() {
        this.awaitingArenaItem = false;
        this.arenaWaitTicks = 0;
        this.awaitingTeleport = false;
        this.wasInPvp = false;
        super.onDisable();
    }
}
