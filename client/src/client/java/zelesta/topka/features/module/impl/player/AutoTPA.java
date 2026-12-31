package zelesta.topka.features.module.impl.player;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.regex.Pattern;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.PlayerInput;
import org.jspecify.annotations.Nullable;
import zelesta.hud.notify.Notifications;
import zelesta.topka.features.module.api.Category;
import zelesta.topka.features.module.api.Module;
import zelesta.topka.features.module.api.ModuleInfo;
import zelesta.topka.features.module.api.settings.impl.BooleanSetting;
import zelesta.topka.features.module.api.settings.impl.ModeSetting;
import zelesta.topka.features.module.api.settings.impl.SliderSetting;
import zelesta.topka.features.module.api.settings.impl.StringSetting;
import zelesta.topka.other.manager.event_impl.EventMoveInput;
import zelesta.topka.other.manager.event_impl.EventPacket;
import zelesta.topka.other.manager.event_impl.EventTick;
import zelesta.topka.other.manager.event_impl.WorldLoadEvent;
import zelesta.topka.other.manager.events.orbit.EventHandler;
import zelesta.topka.other.utils.roles.CommandBudget;
import zelesta.topka.other.utils.roles.PlayerRoles;
import zelesta.topka.other.utils.roles.TpaReplies;

@ModuleInfo(
    name = "Auto TPA",
    desc = "Auto TPA requester",
    category = Category.PLAYER
)
@Environment(EnvType.CLIENT)
public final class AutoTPA extends Module {
    private static final double ARRIVAL_DISTANCE = 5.0;
    private static final double NEARBY_DISTANCE = 32.0;
    private static final int ROLE_SCAN_INTERVAL_TICKS = 5;
    private static final int ROLE_SETTLE_TICKS = 40;
    private static final int MAX_REPEAT_COOLDOWN_TICKS = 6000;
    private static final int REQUESTS_OFF_SKIP_TICKS = 12000;
    private static final int OFFLINE_SKIP_TICKS = 3600;
    private static final int UNSAFE_SKIP_TICKS = 600;
    private static final int REPLY_TIMEOUT_TICKS = 100;
    private static final int FULL_SPEED_DELAY_TICKS = 8;
    private static final Pattern NAME_PATTERN = Pattern.compile("[A-Za-z0-9_]{3,16}");
    private final StringSetting players = new StringSetting(this, "Players", "");
    private final ModeSetting request = new ModeSetting(this, "Request", "TPA", "TPAHere");
    private final BooleanSetting media = new BooleanSetting(this, "Media", false);
    private final BooleanSetting staff = new BooleanSetting(this, "Staff", false);
    private final BooleanSetting fullSpeed = new BooleanSetting(this, "Full Speed", true).setVisible(this::hasRoleFilter);
    private final SliderSetting interval = new SliderSetting(this, "Interval", 3.0F, 1.0F, 60.0F, 0.5F)
        .setVisible(() -> !this.isFullSpeed());
    private final SliderSetting humanize = new SliderSetting(this, "Humanize", 0.25F, 0.0F, 0.5F, 0.05F)
        .setVisible(() -> !this.isFullSpeed());
    private final ModeSetting whileMoving = new ModeSetting(this, "While Moving", "Wait", "Pause");
    private final BooleanSetting stopWhenTogether = new BooleanSetting(this, "Stop When Together", true);
    private final BooleanSetting notify = new BooleanSetting(this, "Notify", false);
    private final Random random = new Random();
    private final PlayerRoles playerRoles = new PlayerRoles();
    private final CommandBudget commandBudget = new CommandBudget();
    private final Map<String, Integer> askOrder = new HashMap<>();
    private final Map<String, Integer> lastAskTicks = new HashMap<>();
    private final ArrayDeque<PendingRequest> pendingRequests = new ArrayDeque<>();
    private final Map<String, Integer> skippedUntil = new HashMap<>();
    private final Map<String, TpaReplies.Answer> answers = new HashMap<>();
    private final Map<String, Double> nearbyDistances = new HashMap<>();
    private final Set<String> arrived = new HashSet<>();
    private final Set<String> reportedInvalidNames = new HashSet<>();
    private int tickCount;
    private int delayTicks;
    private int askCounter;
    private int roleScanTicks;
    private int roleSettleTicks;
    private int serverCooldownUntil;
    private int repeatCooldownTicks;
    private int announcedRoleMask;
    private boolean summaryShown;
    private boolean holdingStill;
    private boolean movingNoticeShown;
    private boolean hiddenChatNoticeShown;

    public AutoTPA() {
        ClientReceiveMessageEvents.GAME.register(this::onGameMessage);
        ClientReceiveMessageEvents.GAME_CANCELED.register(this::onGameMessage);
    }

    @Override
    public void onEnable() {
        super.onEnable();
        this.delayTicks = 0;
        this.askCounter = 0;
        this.roleScanTicks = 0;
        this.roleSettleTicks = 0;
        this.serverCooldownUntil = 0;
        this.repeatCooldownTicks = 0;
        this.askOrder.clear();
        this.lastAskTicks.clear();
        this.pendingRequests.clear();
        this.skippedUntil.clear();
        this.answers.clear();
        this.arrived.clear();
        this.reportedInvalidNames.clear();
        this.announcedRoleMask = 0;
        this.summaryShown = false;
        this.movingNoticeShown = false;
        this.hiddenChatNoticeShown = false;
        if (this.listedNames().isEmpty() && !this.hasRoleFilter()) {
            this.notify("Choose players, Media or Staff first");
        }
    }

    @Override
    public void onDisable() {
        super.onDisable();
        this.holdingStill = false;
        this.playerRoles.clear();
        this.pendingRequests.clear();
    }

    @EventHandler
    public void onWorldLoad(WorldLoadEvent event) {
        this.holdingStill = false;
        this.delayTicks = 0;
        this.playerRoles.clear();
        this.roleScanTicks = 0;
        this.roleSettleTicks = ROLE_SETTLE_TICKS;
        this.announcedRoleMask = 0;
        this.pendingRequests.clear();
        this.skippedUntil.clear();
        this.serverCooldownUntil = 0;
        this.repeatCooldownTicks = 0;
        this.commandBudget.reset();
    }

    @EventHandler
    public void onPacket(EventPacket event) {
        if (event.isSend()) {
            this.commandBudget.packetSent(event.getPacket());
        } else {
            this.commandBudget.packetReceived(event.getPacket());
        }
    }

    @EventHandler
    public void onMoveInput(EventMoveInput event) {
        if (this.holdingStill) {
            event.setInput(new PlayerInput(false, false, false, false, false, false, false));
            event.setForward(0.0F);
            event.setStrafe(0.0F);
        }
    }

    @EventHandler
    public void onTick(EventTick event) {
        this.commandBudget.tick();
        this.tickCount++;
        ClientPlayerEntity player = mc.player;
        if (player != null && mc.world != null) {
            this.updateRoles();
            this.expirePendingRequests();
            this.updateNearbyPlayers(player);
            List<String> targets = this.collectTargets(player);
            if (targets.isEmpty()) {
                this.holdingStill = false;
            } else if (!this.checkArrivals(targets)) {
                this.announceSummary(targets);
                if (this.isFullSpeed() && this.delayTicks > 8) {
                    this.delayTicks = 8;
                }

                if (this.delayTicks > 0) {
                    this.delayTicks--;
                } else {
                    String text = this.tickCount < this.serverCooldownUntil ? null : this.pickNextTarget(targets);
                    if (text == null) {
                        this.holdingStill = false;
                    } else {
                        switch (this.commandBudget.status(mc)) {
                            case READY:
                                this.sendRequest(text);
                                this.holdingStill = false;
                                break;
                            case MOVING:
                                if (this.whileMoving.is("Pause")) {
                                    this.holdingStill = true;
                                } else if (!this.movingNoticeShown) {
                                    this.movingNoticeShown = true;
                                    this.notify("Sends once you stand still");
                                }
                                break;
                            case CHAT_HIDDEN:
                                if (!this.hiddenChatNoticeShown) {
                                    this.hiddenChatNoticeShown = true;
                                    this.notify("Can't send while your chat is hidden");
                                }
                                break;
                            default:
                                this.holdingStill = false;
                        }
                    }
                }
            }
        } else {
            this.holdingStill = false;
        }
    }

    private boolean hasRoleFilter() {
        return this.media.getValue() || this.staff.getValue();
    }

    private boolean isFullSpeed() {
        return this.hasRoleFilter() && this.fullSpeed.getValue();
    }

    private void notify(String text) {
        Notifications.show(Notifications.Kind.INFO, "Auto TPA", text);
    }

    private List<String> listedNames() {
        List<String> texts = new ArrayList<>();

        for (String text : this.players.getValue().split("[,;\\s]+")) {
            if (!text.isBlank()) {
                texts.add(text.strip());
            }
        }

        return texts;
    }

    private void sendRequest(String text) {
        String text2 = (this.request.is("TPAHere") ? "tpahere " : "tpa ") + text;
        if (this.commandBudget.send(mc, text2)) {
            String key = TpaReplies.key(text);
            Integer i = this.askOrder.put(key, this.askCounter++);
            Integer i2 = this.lastAskTicks.put(key, this.tickCount);
            this.pendingRequests.addLast(new PendingRequest(key, this.tickCount, i2 == null ? -1 : i2, i == null ? -1 : i));
            this.delayTicks = this.isFullSpeed() ? 8 : this.randomDelayTicks();
            if (this.notify.getValue()) {
                this.notify("Sent /" + text2);
            }
        }
    }

    private void onGameMessage(Text text, boolean flag5) {
        if (!flag5 && !this.pendingRequests.isEmpty() && this.isEnabled()) {
            TpaReplies.Entry entry = TpaReplies.read(text.getString());
            if (entry != null) {
                PendingRequest data = this.claim(entry);
                if (data != null) {
                    String key = data.key();
                    this.answers.put(key, entry.kind());
                    switch (entry.kind()) {
                        case SENT:
                        default:
                            break;
                        case OFF:
                            this.skippedUntil.put(key, this.tickCount + REQUESTS_OFF_SKIP_TICKS);
                            break;
                        case OFFLINE:
                            this.skippedUntil.put(key, this.tickCount + OFFLINE_SKIP_TICKS);
                            break;
                        case UNSAFE:
                            this.skippedUntil.put(key, this.tickCount + UNSAFE_SKIP_TICKS);
                            break;
                        case COOLDOWN:
                            this.revertRequest(data);
                            this.answers.remove(key);
                            this.lastAskTicks.put(key, this.tickCount);
                            int i = data.previousTick() >= 0 ? data.tick() - data.previousTick() : 1200;
                            this.repeatCooldownTicks = Math.min(MAX_REPEAT_COOLDOWN_TICKS, Math.max(this.repeatCooldownTicks, i * 3 / 2 + 100));
                            break;
                        case WAIT:
                            this.revertRequest(data);
                            this.answers.remove(key);
                            this.serverCooldownUntil = Math.max(this.serverCooldownUntil, this.tickCount + (int)Math.ceil(entry.seconds() * 20.0) + 2);
                    }
                }
            }
        }
    }

    private PendingRequest claim(TpaReplies.Entry entry) {
        if (entry.name() != null) {
            String text = TpaReplies.key(entry.name());
            PendingRequest data;
            if (this.pendingRequests.stream().anyMatch(data2 -> data2.key().equals(text))) {
                while ((data = this.pendingRequests.pollFirst()) != null) {
                    if (data.key().equals(text)) {
                        return data;
                    }
                }
            }
        }

        return this.pendingRequests.pollFirst();
    }

    private void revertRequest(PendingRequest data) {
        String key = data.key();
        if (data.previousTurn() < 0) {
            this.askOrder.remove(key);
        } else {
            this.askOrder.put(key, data.previousTurn());
        }

        if (data.previousTick() < 0) {
            this.lastAskTicks.remove(key);
        } else {
            this.lastAskTicks.put(key, data.previousTick());
        }
    }

    private void expirePendingRequests() {
        while (!this.pendingRequests.isEmpty() && this.tickCount - this.pendingRequests.peekFirst().tick() > 100) {
            this.pendingRequests.pollFirst();
        }
    }

    private void announceSummary(List<String> texts) {
        if (!this.summaryShown && !this.answers.isEmpty() && this.pendingRequests.isEmpty()) {
            for (String text : texts) {
                String text2 = TpaReplies.key(text);
                if (!this.answers.containsKey(text2) && !this.isWithin(text2, 32.0)) {
                    return;
                }
            }

            this.summaryShown = true;
            int i = 0;
            int i2 = 0;

            for (TpaReplies.Answer answer : this.answers.values()) {
                if (answer == TpaReplies.Answer.SENT) {
                    i++;
                } else if (answer == TpaReplies.Answer.OFF) {
                    i2++;
                }
            }

            this.notify("Everyone asked: " + i + " got it, " + i2 + " have requests off");
        }
    }

    private void updateRoles() {
        if (!this.hasRoleFilter()) {
            this.announcedRoleMask = 0;
        } else {
            if (--this.roleScanTicks <= 0) {
                this.roleScanTicks = ROLE_SCAN_INTERVAL_TICKS;
                this.playerRoles.read(mc, this.media.getValue(), this.staff.getValue());
            }

            if (this.roleSettleTicks > 0) {
                this.roleSettleTicks--;
            } else {
                int announcedRoleMask = (this.media.getValue() ? 1 : 0) | (this.staff.getValue() ? 2 : 0);
                if (announcedRoleMask != this.announcedRoleMask) {
                    this.announcedRoleMask = announcedRoleMask;
                    this.notify(this.describeRoles(announcedRoleMask));
                }
            }
        }
    }

    private String describeRoles(int i) {
        if (this.playerRoles.names().isEmpty()) {
            return "Nobody with that role is online yet";
        }

        return switch (i) {
            case 1 -> "Found " + this.playerRoles.media() + " media";
            case 2 -> "Found " + this.playerRoles.staff() + " staff";
            default -> "Found " + this.playerRoles.staff() + " staff and " + this.playerRoles.media() + " media";
        };
    }

    private List<String> collectTargets(ClientPlayerEntity player) {
        String name = player.getGameProfile().name();
        Map<String, String> map6 = new LinkedHashMap<>();

        for (String listedName : this.listedNames()) {
            if (!NAME_PATTERN.matcher(listedName).matches()) {
                if (this.reportedInvalidNames.add(TpaReplies.key(listedName))) {
                    this.notify(listedName + ": use 3-16 letters, digits or _");
                }
            } else if (this.isAskable(listedName, name)) {
                map6.put(TpaReplies.key(listedName), listedName);
            }
        }

        if (this.hasRoleFilter()) {
            for (String name2 : this.playerRoles.names()) {
                if (NAME_PATTERN.matcher(name2).matches() && this.isAskable(name2, name)) {
                    map6.putIfAbsent(TpaReplies.key(name2), name2);
                }
            }
        }

        return new ArrayList<>(map6.values());
    }

    private boolean isAskable(String text, String text2) {
        String text3 = TpaReplies.key(text);
        if (!text.equalsIgnoreCase(text2) && !this.arrived.contains(text3)) {
            Integer i = this.skippedUntil.get(text3);
            if (i == null) {
                return true;
            } else if (this.tickCount < i) {
                return false;
            } else {
                this.skippedUntil.remove(text3);
                return true;
            }
        } else {
            return false;
        }
    }

    @Nullable
    private String pickNextTarget(List<String> texts) {
        String text = null;
        int maxValue = Integer.MAX_VALUE;

        for (String text2 : texts) {
            String text3 = TpaReplies.key(text2);
            int i = this.askOrder.getOrDefault(text3, -1);
            if (i < maxValue) {
                Integer lastAskTick = this.lastAskTicks.get(text3);
                if ((lastAskTick == null || this.tickCount - lastAskTick >= this.repeatCooldownTicks) && !this.isWithin(text3, 32.0)) {
                    text = text2;
                    maxValue = i;
                }
            }
        }

        return text;
    }

    private boolean checkArrivals(List<String> texts) {
        boolean flag5 = this.request.is("TPAHere");

        for (String text : texts) {
            String text2 = TpaReplies.key(text);
            if (this.askOrder.containsKey(text2) && this.isWithin(text2, flag5 ? 32.0 : ARRIVAL_DISTANCE)) {
                this.arrived.add(text2);
                this.askOrder.remove(text2);
                if (!flag5) {
                    this.notify("You're with " + text);
                    if (this.stopWhenTogether.getValue()) {
                        this.setEnabled(false);
                        return true;
                    }
                } else {
                    if (this.stopWhenTogether.getValue() && texts.size() - this.countArrived(texts) == 0) {
                        this.notify(texts.size() == 1 && this.arrived.size() == 1 ? "You're with " + text : "Everyone is with you");
                        this.setEnabled(false);
                        return true;
                    }

                    this.notify(text + " is with you");
                }
            }
        }

        return false;
    }

    private int countArrived(List<String> texts) {
        int i = 0;

        for (String text : texts) {
            if (this.arrived.contains(TpaReplies.key(text))) {
                i++;
            }
        }

        return i;
    }

    private void updateNearbyPlayers(ClientPlayerEntity entity) {
        this.nearbyDistances.clear();

        for (PlayerEntity player : mc.world.getPlayers()) {
            if (player != entity) {
                double squaredDistanceTo = player.squaredDistanceTo(entity);
                if (squaredDistanceTo <= 1024.0) {
                    this.nearbyDistances.put(TpaReplies.key(player.getGameProfile().name()), squaredDistanceTo);
                }
            }
        }
    }

    private boolean isWithin(String text, double d) {
        Double nearbyDistance = this.nearbyDistances.get(text);
        return nearbyDistance != null && nearbyDistance <= d * d;
    }

    private int randomDelayTicks() {
        double d = 1.0 + (this.random.nextDouble() * 2.0 - 1.0) * this.humanize.getValue().floatValue();
        return (int)Math.max(1L, Math.round(this.interval.getValue().floatValue() * 20.0 * d));
    }

    @Environment(EnvType.CLIENT)
    private record PendingRequest(String key, int tick, int previousTick, int previousTurn) {
    }
}
