package zelesta.topka.features.module.impl.utils;

import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.Map;
import java.util.Map.Entry;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.RespawnAnchorBlock;
import net.minecraft.client.sound.SoundInstance;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.decoration.EndCrystalEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.network.message.MessageType;
import net.minecraft.network.packet.c2s.play.PlayerInteractBlockC2SPacket;
import net.minecraft.network.packet.s2c.play.ChatMessageS2CPacket;
import net.minecraft.network.packet.s2c.play.EntityStatusS2CPacket;
import net.minecraft.network.packet.s2c.play.GameMessageS2CPacket;
import net.minecraft.network.packet.s2c.play.ProfilelessChatMessageS2CPacket;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import zelesta.topka.features.module.api.Category;
import zelesta.topka.features.module.api.Module;
import zelesta.topka.features.module.api.ModuleInfo;
import zelesta.topka.features.module.api.settings.impl.BooleanSetting;
import zelesta.topka.features.module.api.settings.impl.SliderSetting;
import zelesta.topka.other.boot.BootState;
import zelesta.topka.other.manager.event_impl.AttackEvent;
import zelesta.topka.other.manager.event_impl.EventPacket;
import zelesta.topka.other.manager.event_impl.EventUpdate;
import zelesta.topka.other.manager.event_impl.WorldLoadEvent;
import zelesta.topka.other.manager.events.orbit.EventHandler;

@ModuleInfo(
    name = "Voice Assistant",
    desc = "Voice event callouts",
    category = Category.OTHER
)
@Environment(EnvType.CLIENT)
public class VoiceAssistant extends Module {
    private static final String[] KILL_LINES = new String[]{"kill1", "kill2", "kill3", "kill4"};
    private static final EquipmentSlot[] EQUIPMENT_SLOTS = new EquipmentSlot[]{
        EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET
    };
    private static final long ATTACK_KILL_WINDOW_MILLIS = 4000L;
    private static final long EXPLOSION_KILL_WINDOW_MILLIS = 2500L;
    private static final double EXPLOSION_KILL_RANGE_SQUARED = 144.0;
    private static final long KILL_LINE_COOLDOWN_MILLIS = 2500L;
    private static final long CHAT_ALERT_COOLDOWN_MILLIS = 2500L;
    private static final long VOICE_GAP_MILLIS = 300L;
    private static final int PRIORITY_MODULE_TOGGLE = 0;
    private static final int PRIORITY_CONFIG = 1;
    private static final int PRIORITY_CHAT = 2;
    private static final int PRIORITY_ARMOR = 3;
    private static final int PRIORITY_KILL = 4;
    private static final int PRIORITY_TOTEM_POP = 5;
    private static final Pattern PRIVATE_ARROW_PATTERN = Pattern.compile("([\\w*.]{2,16})\\s*(?:->|→|»|>>|➜)\\s*([^\\s\\]):]+)\\s*[\\]):]");
    private static final Pattern WHISPER_PATTERN = Pattern.compile(
        "whispers to you|whispers:|шепчет (?:вам|тебе)|szepcze do ciebie|\\[(?:лс|л\\.с\\.|pm|pw|msg|priv)\\]", 66
    );
    private static final Set<String> SELF_ALIASES = Set.of("me", "я", "мне", "вам", "тебе", "ty", "ja", "mnie", "you");
    private static VoiceAssistant voiceAssistant;
    private final SliderSetting volume = new SliderSetting(this, "Volume", 100.0F, 0.0F, 200.0F, 5.0F);
    private final BooleanSetting kills = new BooleanSetting(this, "Kills", true);
    private final BooleanSetting crystalAndAnchorKills = new BooleanSetting(this, "Crystal and anchor kills", true);
    private final BooleanSetting totemPops = new BooleanSetting(this, "Totem pops", true);
    private final BooleanSetting armorAlert = new BooleanSetting(this, "Armor alert", true);
    private final BooleanSetting moduleToggles = new BooleanSetting(this, "Module toggles", true);
    private final BooleanSetting configSaveAndLoad = new BooleanSetting(this, "Config save and load", true);
    private final BooleanSetting privateMessages = new BooleanSetting(this, "Private messages", true);
    private final BooleanSetting chatMentions = new BooleanSetting(this, "Chat mentions", true);
    private final Map<Integer, Long> attackedPlayers = new HashMap<>();
    private final Set<Integer> reportedDeaths = new HashSet<>();
    private final boolean[] armorAlerted = new boolean[EQUIPMENT_SLOTS.length];
    private String lastKillLine = "";
    private long lastCrystalMillis;
    private Vec3d entityPos;
    private long lastAnchorMillis;
    private Vec3d lastAnchorPos;
    private SoundInstance soundInstance;
    private int currentPriority;
    private long lastVoiceMillis;
    private long lastKillLineMillis;
    private long lastChatAlertMillis;

    public VoiceAssistant() {
        voiceAssistant = this;
    }

    public static float volume() {
        return voiceAssistant == null ? 1.0F : voiceAssistant.volume.getValue() / 100.0F;
    }

    public static boolean isOn() {
        return voiceAssistant != null && voiceAssistant.isEnabled();
    }

    public static void moduleToggled(boolean flag) {
        VoiceAssistant active = getActive();
        if (active != null && active.moduleToggles.getValue()) {
            active.playVoiceLine(flag ? "enable" : "disable", 0);
        }
    }

    public static void configChanged(boolean flag) {
        VoiceAssistant active = getActive();
        if (active != null && active.configSaveAndLoad.getValue()) {
            active.playVoiceLine(flag ? "config_save" : "config_load", 1);
        }
    }

    private static VoiceAssistant getActive() {
        VoiceAssistant voiceAssistant2 = voiceAssistant;
        return voiceAssistant2 != null && voiceAssistant2.isEnabled() && mc.player != null ? voiceAssistant2 : null;
    }

    private boolean playVoiceLine(String text2, int currentPriority) {
        long currentTimeMillis = System.currentTimeMillis();
        if (this.soundInstance != null && (currentTimeMillis - this.lastVoiceMillis < VOICE_GAP_MILLIS || mc.getSoundManager().isPlaying(this.soundInstance))) {
            if (currentPriority < this.currentPriority || currentPriority == this.currentPriority && currentPriority != 0) {
                return false;
            }

            mc.getSoundManager().stop(this.soundInstance);
        }

        this.soundInstance = BootState.play(text2);
        this.currentPriority = currentPriority;
        this.lastVoiceMillis = currentTimeMillis;
        return this.soundInstance != null;
    }

    @Override
    protected void onDisable() {
        this.attackedPlayers.clear();
        this.reportedDeaths.clear();
    }

    @EventHandler
    public void onWorld(WorldLoadEvent event) {
        this.attackedPlayers.clear();
        this.reportedDeaths.clear();
        this.lastCrystalMillis = 0L;
        this.lastAnchorMillis = 0L;
        Arrays.fill(this.armorAlerted, false);
    }

    @EventHandler
    public void onAttack(AttackEvent event) {
        if (event.getTarget() instanceof EndCrystalEntity endCrystalEntity) {
            this.lastCrystalMillis = System.currentTimeMillis();
            this.entityPos = endCrystalEntity.getEntityPos();
        } else if (this.kills.getValue() && event.getTarget() instanceof LivingEntity entity && entity.isAlive()) {
            this.attackedPlayers.put(entity.getId(), System.currentTimeMillis());
        }
    }

    @EventHandler
    public void onPacket(EventPacket event) {
        if (event.isSend()) {
            if (event.getPacket() instanceof PlayerInteractBlockC2SPacket playerInteractBlockC2SPacket) {
                this.onBlockInteract(playerInteractBlockC2SPacket);
            }
        } else {
            if (event.getPacket() instanceof EntityStatusS2CPacket entityStatusS2CPacket && entityStatusS2CPacket.getStatus() == 35 && this.totemPops.getValue()) {
                mc.execute(() -> {
                    if (mc.player != null && mc.world != null && entityStatusS2CPacket.getEntity(mc.world) == mc.player) {
                        this.playVoiceLine("totem_pop", PRIORITY_TOTEM_POP);
                    }
                });
            } else if (event.getPacket() instanceof ChatMessageS2CPacket chatMessageS2CPacket) {
                boolean matchesKey = chatMessageS2CPacket.serializedParameters().type().matchesKey(MessageType.MSG_COMMAND_INCOMING);
                UUID sender = chatMessageS2CPacket.sender();
                String content = chatMessageS2CPacket.body().content();
                mc.execute(() -> {
                    if (mc.player != null && (matchesKey || !sender.equals(mc.player.getUuid()))) {
                        this.handleChatMessage(content, matchesKey, true);
                    }
                });
            } else if (event.getPacket() instanceof ProfilelessChatMessageS2CPacket profilelessChatMessageS2CPacket) {
                boolean matchesKey2 = profilelessChatMessageS2CPacket.chatType().type().matchesKey(MessageType.MSG_COMMAND_INCOMING);
                String string = profilelessChatMessageS2CPacket.message().getString();
                String string2 = profilelessChatMessageS2CPacket.chatType().name().getString();
                mc.execute(() -> {
                    if (mc.player != null && (matchesKey2 || !string2.equalsIgnoreCase(mc.player.getName().getString()))) {
                        this.handleChatMessage(string, matchesKey2, true);
                    }
                });
            } else if (event.getPacket() instanceof GameMessageS2CPacket gameMessageS2CPacket && !gameMessageS2CPacket.overlay()) {
                String string3 = gameMessageS2CPacket.content().getString();
                mc.execute(() -> {
                    if (mc.player != null) {
                        this.handleChatMessage(string3, false, false);
                    }
                });
            }
        }
    }

    @EventHandler
    public void onUpdate(EventUpdate event) {
        if (mc.player != null && mc.world != null) {
            long currentTimeMillis = System.currentTimeMillis();
            if (this.crystalAndAnchorKills.getValue()) {
                this.checkKills(currentTimeMillis);
            }

            Iterator<Entry<Integer, Long>> iterator = this.attackedPlayers.entrySet().iterator();

            while (iterator.hasNext()) {
                Entry<Integer, Long> entry = (Entry)iterator.next();
                Entity entityById = mc.world.getEntityById(entry.getKey());
                if (entityById instanceof LivingEntity entity && isDeadEntity(entity)) {
                    iterator.remove();
                    if (currentTimeMillis - entry.getValue() <= 4000L) {
                        this.playRandomKillLine(currentTimeMillis);
                    }
                } else if (entityById == null || currentTimeMillis - entry.getValue() > 4000L) {
                    iterator.remove();
                }
            }

            if (this.armorAlert.getValue()) {
                this.checkArmorDurability();
            }
        }
    }

    private void onBlockInteract(PlayerInteractBlockC2SPacket playerInteractBlockC2SPacket) {
        if (mc.player != null && mc.world != null) {
            BlockPos blockPos = playerInteractBlockC2SPacket.getBlockHitResult().getBlockPos();
            BlockState blockState = mc.world.getBlockState(blockPos);
            if (blockState.isOf(Blocks.RESPAWN_ANCHOR)) {
                int i = blockState.get(RespawnAnchorBlock.CHARGES);
                boolean flag = mc.player.getStackInHand(playerInteractBlockC2SPacket.getHand()).isOf(Items.GLOWSTONE) && i < 4;
                if (i > 0 && !flag) {
                    this.lastAnchorMillis = System.currentTimeMillis();
                    this.lastAnchorPos = Vec3d.ofCenter(blockPos);
                }
            }
        }
    }

    private void checkKills(long lastKillLineMillis) {
        boolean flag = this.entityPos != null && lastKillLineMillis - this.lastCrystalMillis <= 2500L;
        boolean flag2 = this.lastAnchorPos != null && lastKillLineMillis - this.lastAnchorMillis <= 2500L;
        if (!flag && !flag2) {
            this.reportedDeaths.clear();
        } else {
            for (PlayerEntity player : mc.world.getPlayers()) {
                if (player != mc.player && isDeadEntity(player) && this.reportedDeaths.add(player.getId())) {
                    boolean flag3 = flag2 && player.squaredDistanceTo(this.lastAnchorPos) <= EXPLOSION_KILL_RANGE_SQUARED && (!flag || this.lastAnchorMillis >= this.lastCrystalMillis);
                    boolean flag4 = flag && player.squaredDistanceTo(this.entityPos) <= EXPLOSION_KILL_RANGE_SQUARED;
                    if (flag3 || flag4) {
                        this.attackedPlayers.remove(player.getId());
                        this.playKillLine(flag3 ? "anchor_kill" : "crystal_kill", lastKillLineMillis);
                        return;
                    }
                }
            }
        }
    }

    private void handleChatMessage(String text2, boolean flag, boolean flag2) {
        String name = mc.player.getName().getString();
        boolean privateMessage = flag || !flag2 && isPrivateMessage(text2, name);
        String message = flag2 ? text2 : extractMessageBody(text2, name);
        boolean mention = !privateMessage
            && message != null
            && Pattern.compile("(?<![\\w])" + Pattern.quote(name) + "(?![\\w])", Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE).matcher(message).find();
        if (privateMessage ? this.privateMessages.getValue() : mention && this.chatMentions.getValue()) {
            long now = System.currentTimeMillis();
            if (now - this.lastChatAlertMillis >= 2500L) {
                this.lastChatAlertMillis = now;
                this.playVoiceLine(privateMessage ? "private_message" : "chat_mention", 2);
            }
        }
    }

    private static boolean isPrivateMessage(String text2, String text3) {
        Matcher matcher = PRIVATE_ARROW_PATTERN.matcher(text2);
        if (matcher.find()) {
            String text4 = matcher.group(1);
            String toLowerCase = matcher.group(2).toLowerCase();
            if (!text4.equalsIgnoreCase(text3) && (SELF_ALIASES.contains(toLowerCase) || toLowerCase.equalsIgnoreCase(text3))) {
                return true;
            }
        }

        return WHISPER_PATTERN.matcher(text2).find();
    }

    private static String extractMessageBody(String text2, String text3) {
        int i = -1;

        for (String text4 : new String[]{": ", "» ", "> "}) {
            int i2 = text2.indexOf(text4);
            if (i2 >= 0 && (i < 0 || i2 < i)) {
                i = i2 + text4.length();
            }
        }

        if (i < 0) {
            return null;
        } else {
            String text5 = text2.substring(0, i);
            return text5.toLowerCase().contains(text3.toLowerCase()) ? null : text2.substring(i);
        }
    }

    private static boolean isDeadEntity(LivingEntity entity) {
        return entity.isDead() || entity.getHealth() <= 0.0F;
    }

    private void playKillLine(String text2, long lastKillLineMillis) {
        if (lastKillLineMillis - this.lastKillLineMillis >= 2500L && this.playVoiceLine(text2, 4)) {
            this.lastKillLineMillis = lastKillLineMillis;
        }
    }

    private void playRandomKillLine(long lastKillLineMillis) {
        String lastKillLine;
        do {
            lastKillLine = KILL_LINES[ThreadLocalRandom.current().nextInt(KILL_LINES.length)];
        } while (lastKillLine.equals(this.lastKillLine));

        this.lastKillLine = lastKillLine;
        this.playKillLine(lastKillLine, lastKillLineMillis);
    }

    private void checkArmorDurability() {
        for (int i = 0; i < EQUIPMENT_SLOTS.length; i++) {
            ItemStack equippedStack = mc.player.getEquippedStack(EQUIPMENT_SLOTS[i]);
            boolean flag = equippedStack.isDamageable()
                && equippedStack.getMaxDamage() > 0
                && (float)(equippedStack.getMaxDamage() - equippedStack.getDamage()) / equippedStack.getMaxDamage() < 0.1F;
            this.armorAlerted[i] = flag && (this.armorAlerted[i] || this.playVoiceLine("armor_alert", PRIORITY_ARMOR));
        }
    }
}
