package zelesta.topka.features.module.impl.utils;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Map.Entry;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.regex.Pattern;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.network.PlayerListEntry;
import net.minecraft.client.util.BufferAllocator;
import net.minecraft.network.packet.s2c.play.PlaySoundS2CPacket;
import net.minecraft.scoreboard.Team;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.GameMode;
import zelesta.hud.notify.Notifications;
import zelesta.topka.features.module.api.Category;
import zelesta.topka.features.module.api.Module;
import zelesta.topka.features.module.api.ModuleInfo;
import zelesta.topka.features.module.api.settings.impl.BooleanSetting;
import zelesta.topka.features.module.api.settings.impl.ButtonSetting;
import zelesta.topka.features.module.api.settings.impl.ColorSetting;
import zelesta.topka.features.module.api.settings.impl.ModeSetting;
import zelesta.topka.features.module.api.settings.impl.SliderSetting;
import zelesta.topka.features.module.api.settings.impl.StringSetting;
import zelesta.topka.other.manager.event_impl.EventPacket;
import zelesta.topka.other.manager.event_impl.EventRender3D;
import zelesta.topka.other.manager.event_impl.EventUpdate;
import zelesta.topka.other.manager.event_impl.WorldLoadEvent;
import zelesta.topka.other.manager.events.orbit.EventHandler;
import zelesta.topka.other.theme.ThemeProvider;
import zelesta.topka.other.utils.colors.ColorUtil;
import zelesta.topka.other.utils.math.ChatUtil;
import zelesta.topka.other.utils.other.Instance;
import zelesta.topka.other.utils.render.BoxRenderer;

@ModuleInfo(
    name = "AntiVanish",
    desc = "Detects vanished players",
    category = Category.OTHER
)
@Environment(EnvType.CLIENT)
public class AntiVanish extends Module {
    private static final Pattern VALID_NAME = Pattern.compile("^[a-zA-Z0-9_]{3,16}$");
    private static final long MARKER_LIFETIME_MS = 12000L;
    private static final long JOIN_GRACE_MS = 3000L;
    private static final long BATCH_QUIET_MS = 450L;
    private static final long BATCH_MAX_WAIT_MS = 1200L;
    private static final long ALERT_COOLDOWN_MS = 20000L;
    public final BooleanSetting detectScoreboard = new BooleanSetting(this, "Scoreboard Desync", true);
    public final BooleanSetting watchSpectators = new BooleanSetting(this, "Spectator Watch", true);
    public final ModeSetting spectatorFilter = new ModeSetting(this, "Spectator Filter", "Everyone", "Staff list")
        .setVisible(this.watchSpectators::getValue);
    public final StringSetting staffNames = new StringSetting(this, "Staff Names", "")
        .setVisible(() -> this.watchSpectators.getValue() && this.spectatorFilter.is("Staff list"));
    public final BooleanSetting spectatorLeaveAlert = new BooleanSetting(this, "Spectator Leave Alert", true)
        .setVisible(this.watchSpectators::getValue);
    public final BooleanSetting detectSounds = new BooleanSetting(this, "Ghost Sounds", true);
    public final SliderSetting soundMaxDistance = new SliderSetting(this, "Sound Range", 48.0F, 10.0F, 96.0F, 2.0F);
    public final BooleanSetting soundAlert = new BooleanSetting(this, "Sound Alert", true);
    public final BooleanSetting chatAlert = new BooleanSetting(this, "Chat Alert", true);
    public final BooleanSetting renderGhostEsp = new BooleanSetting(this, "Ghost ESP", true);
    public final ModeSetting colorMode = new ModeSetting(this, "Color mode", "Red", "Theme", "Custom");
    public final ColorSetting customColor = new ColorSetting(this, "Custom color", -56764).setVisible(() -> this.colorMode.is("Custom"));
    public final ButtonSetting clearList = new ButtonSetting(this, "Clear List", this::clearList);
    public final ButtonSetting showList = new ButtonSetting(this, "Show List", this::printList);
    private final Set<String> vanishedNames = ConcurrentHashMap.newKeySet();
    private final List<GhostMarker> ghostMarkers = new CopyOnWriteArrayList<>();
    private final BufferAllocator bufferAllocator = new BufferAllocator(32768);
    private final Map<UUID, SeenPlayer> seenPlayers = new HashMap<>();
    private final Map<UUID, Long> lastAlertAt = new HashMap<>();
    private final Set<UUID> alertedSpectators = new HashSet<>();
    private final Set<UUID> presentPlayers = new HashSet<>();
    private final List<String> pendingNames = new ArrayList<>();
    private String pendingReason = "Switched to spectator";
    private String cachedStaffText = "";
    private Set<String> cachedStaffNames = Set.of();
    private long graceUntil = 0L;
    private long batchStartedAt = 0L;
    private long lastQueuedAt = 0L;
    private long lastSpectatorScanAt = 0L;
    private long lastTabScanAt = 0L;

    public static AntiVanish get() {
        return Instance.get(AntiVanish.class);
    }

    @Override
    public void onDisable() {
        super.onDisable();
        this.resetTracking();
    }

    @EventHandler
    public void onWorldLoad(WorldLoadEvent event) {
        this.resetTracking();
        this.lastTabScanAt = 0L;
    }

    private void resetTracking() {
        this.vanishedNames.clear();
        this.ghostMarkers.clear();
        this.seenPlayers.clear();
        this.lastAlertAt.clear();
        this.alertedSpectators.clear();
        this.pendingNames.clear();
        this.graceUntil = System.currentTimeMillis() + JOIN_GRACE_MS;
    }

    private void clearList() {
        this.resetTracking();
        ChatUtil.addChatMessage("AntiVanish list cleared.");
    }

    private void printList() {
        if (this.vanishedNames.isEmpty()) {
            ChatUtil.addChatMessage("§c[AntiVanish] §7List is empty.");
        } else {
            ChatUtil.addChatMessage("§c[AntiVanish] §e" + this.vanishedNames.size() + " vanished: §f" + String.join("§7, §f", this.vanishedNames));
        }
    }

    @Override
    public void onEnable() {
        super.onEnable();
        this.resetTracking();
    }

    @EventHandler
    public void onUpdate(EventUpdate event) {
        if (mc.player != null && mc.world != null) {
            if (this.watchSpectators.getValue()) {
                this.scanSpectators();
            }

            if (this.detectScoreboard.getValue()) {
                this.scanTabList();
            }
        }
    }

    private Set<String> staffNameSet() {
        String staffNames = this.staffNames.getValue();
        if (!staffNames.equals(this.cachedStaffText)) {
            Set<String> cachedStaffNames = new HashSet<>();

            for (String text4 : staffNames.split("[,;\\s]+")) {
                if (!text4.isBlank()) {
                    cachedStaffNames.add(text4.strip().toLowerCase(Locale.ROOT));
                }
            }

            this.cachedStaffText = staffNames;
            this.cachedStaffNames = cachedStaffNames;
        }

        return this.cachedStaffNames;
    }

    private boolean isWatched(String text3) {
        return this.spectatorFilter.is("Everyone") || this.staffNameSet().contains(text3.toLowerCase(Locale.ROOT));
    }

    private void scanSpectators() {
        long currentTimeMillis = System.currentTimeMillis();
        if (currentTimeMillis - this.lastSpectatorScanAt >= 200L && mc.getNetworkHandler() != null) {
            this.lastSpectatorScanAt = currentTimeMillis;
            UUID uuid = mc.player.getUuid();
            this.presentPlayers.clear();

            for (PlayerListEntry playerListEntry : mc.getNetworkHandler().getPlayerList()) {
                if (playerListEntry.getProfile() != null) {
                    UUID uuid2 = playerListEntry.getProfile().id();
                    String name = playerListEntry.getProfile().name();
                    if (uuid2 != null && name != null && !uuid2.equals(uuid) && VALID_NAME.matcher(name).matches()) {
                        this.presentPlayers.add(uuid2);
                        boolean spectator = playerListEntry.getGameMode() == GameMode.SPECTATOR;
                        SeenPlayer helper = this.seenPlayers.get(uuid2);
                        if (helper == null) {
                            this.seenPlayers.put(uuid2, new SeenPlayer(name, spectator));
                            if (spectator) {
                                this.queueSpectator(uuid2, name, currentTimeMillis < this.graceUntil ? "Already in spectator" : "Joined in spectator", currentTimeMillis);
                            }
                        } else if (helper.spectator != spectator) {
                            helper.spectator = spectator;
                            if (spectator) {
                                this.queueSpectator(uuid2, name, "Switched to spectator", currentTimeMillis);
                            } else {
                                this.onSpectatorGone(uuid2, name, false);
                            }
                        }
                    }
                }
            }

            Iterator<Entry<UUID, SeenPlayer>> iterator = this.seenPlayers.entrySet().iterator();

            while (iterator.hasNext()) {
                Entry<UUID, SeenPlayer> entry = (Entry)iterator.next();
                if (!this.presentPlayers.contains(entry.getKey())) {
                    if (entry.getValue().spectator) {
                        this.onSpectatorGone(entry.getKey(), entry.getValue().name, true);
                    }

                    iterator.remove();
                }
            }

            if (!this.pendingNames.isEmpty() && (currentTimeMillis - this.lastQueuedAt >= BATCH_QUIET_MS || currentTimeMillis - this.batchStartedAt >= BATCH_MAX_WAIT_MS)) {
                this.flushAlerts();
            }
        }
    }

    private void queueSpectator(UUID uuid, String text3, String pendingReason, long batchStartedAt) {
        if (this.isWatched(text3)) {
            this.alertedSpectators.add(uuid);
            Long l2 = this.lastAlertAt.get(uuid);
            if (l2 == null || batchStartedAt - l2 >= ALERT_COOLDOWN_MS) {
                this.lastAlertAt.put(uuid, batchStartedAt);
                if (this.pendingNames.isEmpty()) {
                    this.batchStartedAt = batchStartedAt;
                    this.pendingReason = pendingReason;
                } else if (pendingReason.equals("Switched to spectator")
                    || pendingReason.equals("Joined in spectator") && this.pendingReason.equals("Already in spectator")) {
                    this.pendingReason = pendingReason;
                }

                this.lastQueuedAt = batchStartedAt;
                if (!this.pendingNames.contains(text3)) {
                    this.pendingNames.add(text3);
                }
            }
        }
    }

    private void onSpectatorGone(UUID uuid, String text3, boolean flag) {
        boolean flag2 = this.alertedSpectators.remove(uuid);
        this.pendingNames.remove(text3);
        if (flag2 && this.spectatorLeaveAlert.getValue()) {
            String text4 = text3 + (flag ? " left the server" : " left spectator");
            ChatUtil.addChatMessage("§c[AntiVanish] §7" + text4);
            Notifications.show(Notifications.Kind.NEUTRAL, "AntiVanish", text4);
        }
    }

    private void flushAlerts() {
        String text6 = this.pendingReason + ": " + String.join(", ", this.pendingNames);
        this.pendingNames.clear();
        if (this.chatAlert.getValue()) {
            ChatUtil.addChatMessage("§c[AntiVanish] §e" + text6);
        }

        Notifications.show(Notifications.Kind.INFO, "AntiVanish", text6);
        if (this.soundAlert.getValue()) {
            mc.player.playSound(SoundEvents.ENTITY_ENDER_EYE_DEATH, 1.0F, 1.0F);
        }
    }

    private void scanTabList() {
        if (System.currentTimeMillis() - this.lastTabScanAt >= 1500L) {
            this.lastTabScanAt = System.currentTimeMillis();
            if (mc.getNetworkHandler() != null) {
                Collection<PlayerListEntry> playerList = mc.getNetworkHandler().getPlayerList();
                Collection<Team> teams = mc.world.getScoreboard().getTeams();

                for (Team team : teams) {
                    for (String text3 : team.getPlayerList()) {
                        if (VALID_NAME.matcher(text3).matches()) {
                            boolean flag = false;

                            for (PlayerListEntry playerListEntry : playerList) {
                                if (playerListEntry.getProfile() != null && text3.equalsIgnoreCase(playerListEntry.getProfile().name())) {
                                    flag = true;
                                    break;
                                }
                            }

                            if (!flag && !this.vanishedNames.contains(text3) && !this.isPlayerLoaded(text3)) {
                                this.vanishedNames.add(text3);
                                if (this.chatAlert.getValue()) {
                                    ChatUtil.addChatMessage(
                                        "§c[AntiVanish] §ePlayer §f" + text3 + " §e(Team: " + team.getName() + ") is in §cVanish§e!"
                                    );
                                }

                                if (this.soundAlert.getValue()) {
                                    mc.player.playSound(SoundEvents.ENTITY_ENDER_EYE_DEATH, 1.0F, 1.0F);
                                }
                            }
                        }
                    }
                }

                Iterator<String> iterator = this.vanishedNames.iterator();

                while (iterator.hasNext()) {
                    String text4 = iterator.next();
                    boolean flag2 = false;

                    for (PlayerListEntry playerListEntry2 : playerList) {
                        if (playerListEntry2.getProfile() != null && text4.equalsIgnoreCase(playerListEntry2.getProfile().name())) {
                            flag2 = true;
                            break;
                        }
                    }

                    boolean flag3 = false;

                    for (Team team2 : teams) {
                        if (team2.getPlayerList().contains(text4)) {
                            flag3 = true;
                            break;
                        }
                    }

                    if (flag2 || !flag3 && !this.isInAnyTeam(text4, teams)) {
                        iterator.remove();
                        if (this.chatAlert.getValue() && flag2) {
                            ChatUtil.addChatMessage("§c[AntiVanish] §ePlayer §f" + text4 + " §ereturned to tab.");
                        }
                    }
                }
            }
        }
    }

    private boolean isPlayerLoaded(String text3) {
        for (AbstractClientPlayerEntity player : mc.world.getPlayers()) {
            if (text3.equalsIgnoreCase(player.getGameProfile().name())) {
                return true;
            }
        }

        return false;
    }

    private boolean isInAnyTeam(String text3, Collection<Team> teams) {
        for (Team team : teams) {
            for (String text4 : team.getPlayerList()) {
                if (text4.equalsIgnoreCase(text3)) {
                    return true;
                }
            }
        }

        return false;
    }

    @EventHandler
    public void onPacket(EventPacket event) {
        if (this.detectSounds.getValue() && !event.isSend() && event.getPacket() instanceof PlaySoundS2CPacket playSoundS2CPacket) {
            String toLowerCase = playSoundS2CPacket.getSound().value().id().getPath().toLowerCase();
            if (isRevealingSound(toLowerCase)) {
                Vec3d vec = new Vec3d(playSoundS2CPacket.getX(), playSoundS2CPacket.getY(), playSoundS2CPacket.getZ());
                mc.execute(() -> this.onSound(vec, toLowerCase));
            }
        }
    }

    private static boolean isRevealingSound(String text3) {
        return text3.startsWith("entity.player.") && !text3.contains("hurt") && !text3.contains("death")
            || text3.startsWith("block.chest.")
            || text3.startsWith("block.barrel.")
            || text3.startsWith("block.shulker_box.")
            || text3.startsWith("block.ender_chest.")
            || text3.startsWith("item.armor.equip");
    }

    private void onSound(Vec3d pos, String sound) {
        if (this.isEnabled() && mc.player != null && mc.world != null) {
            double distanceTo = mc.player.getEyePos().distanceTo(pos);
            if (!(distanceTo > this.soundMaxDistance.getValue().floatValue()) && !(distanceTo < 3.2)) {
                for (AbstractClientPlayerEntity player : mc.world.getPlayers()) {
                    if (player != mc.player && player.squaredDistanceTo(pos) < 25.0) {
                        return;
                    }
                }

                long currentTimeMillis = System.currentTimeMillis();

                for (GhostMarker spot : this.ghostMarkers) {
                    if (currentTimeMillis - spot.timestamp < 4000L && spot.pos.squaredDistanceTo(pos) < 16.0) {
                        return;
                    }
                }

                this.ghostMarkers.add(new GhostMarker(pos, sound, currentTimeMillis));
                BlockPos ofFloored = BlockPos.ofFloored(pos);
                if (this.chatAlert.getValue()) {
                    ChatUtil.addChatMessage(
                        "§c[AntiVanish] §eGhost activity at §f" + ofFloored.getX() + ", " + ofFloored.getY() + ", " + ofFloored.getZ() + " §7(" + sound + ")"
                    );
                }

                if (this.soundAlert.getValue()) {
                    mc.player.playSound(SoundEvents.BLOCK_NOTE_BLOCK_PLING.value(), 1.0F, 0.5F);
                }
            }
        }
    }

    private int markerColor() {
        return switch (this.colorMode.getValue()) {
            case "Theme" -> ThemeProvider.getVisualColor();
            case "Custom" -> this.customColor.getValue();
            default -> -56764;
        };
    }

    @EventHandler
    public void onRender3D(EventRender3D event) {
        if (this.renderGhostEsp.getValue() && mc.player != null && !this.ghostMarkers.isEmpty()) {
            int markerColor = this.markerColor();
            long currentTimeMillis = System.currentTimeMillis();

            for (GhostMarker spot : this.ghostMarkers) {
                long l = currentTimeMillis - spot.timestamp;
                if (l > MARKER_LIFETIME_MS) {
                    this.ghostMarkers.remove(spot);
                } else {
                    float f = 1.0F - (float)l / 12000.0F;
                    int i2 = ColorUtil.replAlpha(markerColor, f);
                    Box box = new Box(
                        spot.pos.x - 0.4, spot.pos.y, spot.pos.z - 0.4, spot.pos.x + 0.4, spot.pos.y + 1.8, spot.pos.z + 0.4
                    );
                    BoxRenderer.draw(event, this.bufferAllocator, box, i2, true, true, true, 0.35F, 1.2F, 40, 220);
                }
            }
        }
    }

    @Environment(EnvType.CLIENT)
    private static final class SeenPlayer {
        final String name;
        boolean spectator;

        SeenPlayer(String name, boolean spectator) {
            this.name = name;
            this.spectator = spectator;
        }
    }

    @Environment(EnvType.CLIENT)
    private record GhostMarker(Vec3d pos, String sound, long timestamp) {
    }
}
