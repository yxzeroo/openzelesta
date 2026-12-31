package zelesta.topka.features.module.impl.combat;

import java.nio.charset.StandardCharsets;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Pattern;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.network.PlayerListEntry;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.player.PlayerEntity;
import zelesta.topka.features.module.api.Category;
import zelesta.topka.features.module.api.Module;
import zelesta.topka.features.module.api.ModuleInfo;
import zelesta.topka.features.module.api.settings.impl.BooleanSetting;
import zelesta.topka.other.manager.event_impl.EventTick;
import zelesta.topka.other.manager.event_impl.WorldLoadEvent;
import zelesta.topka.other.manager.events.orbit.EventHandler;
import zelesta.topka.other.utils.other.Instance;

@ModuleInfo(
    name = "Anti Bot",
    desc = "Ignores anticheat bots",
    category = Category.COMBAT
)
@Environment(EnvType.CLIENT)
public class AntiBot extends Module {
    private static final Pattern VALID_NAME = Pattern.compile("[A-Za-z0-9_]{3,16}");
    private static final EquipmentSlot[] EQUIPMENT_SLOTS = new EquipmentSlot[]{
        EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET
    };
    private static final int NEW_PLAYER_MAX_AGE = 3;
    private static final double SPAWN_DISTANCE = 6.0;
    private final BooleanSetting tabList = new BooleanSetting(this, "Tab list", true);
    private final BooleanSetting invalidName = new BooleanSetting(this, "Invalid name", true);
    private final BooleanSetting zeroPing = new BooleanSetting(this, "Zero ping", false);
    private final BooleanSetting offlineUuid = new BooleanSetting(this, "Offline UUID", false);
    private final BooleanSetting armoredSpawn = new BooleanSetting(this, "Armored spawn", true);
    private final Set<UUID> bots = new HashSet<>();

    public static AntiBot get() {
        return Instance.get(AntiBot.class);
    }

    public static boolean isBot(PlayerEntity player) {
        AntiBot antiBot = get();
        return antiBot != null && antiBot.isEnabled() && antiBot.detectBot(player);
    }

    @Override
    public void onDisable() {
        super.onDisable();
        this.bots.clear();
    }

    @EventHandler
    public void onWorldLoad(WorldLoadEvent event) {
        this.bots.clear();
    }

    @EventHandler
    public void onTick(EventTick event) {
        if (mc.player != null && mc.world != null && this.armoredSpawn.getValue()) {
            for (PlayerEntity player : mc.world.getPlayers()) {
                if (player != mc.player && player.age <= NEW_PLAYER_MAX_AGE && mc.player.squaredDistanceTo(player) <= 36.0 && isFullyEquipped(player)) {
                    this.bots.add(player.getUuid());
                }
            }
        }
    }

    private boolean detectBot(PlayerEntity player) {
        if (player != mc.player && mc.getNetworkHandler() != null) {
            if (this.bots.contains(player.getUuid())) {
                return true;
            } else {
                String string = player.getName().getString();
                if (this.invalidName.getValue() && !VALID_NAME.matcher(string).matches()) {
                    return true;
                } else {
                    PlayerListEntry playerListEntry = mc.getNetworkHandler().getPlayerListEntry(player.getUuid());
                    if (this.tabList.getValue() && playerListEntry == null) {
                        return true;
                    } else {
                        return this.zeroPing.getValue() && playerListEntry != null && playerListEntry.getLatency() == 0
                            ? true
                            : this.offlineUuid.getValue()
                                && !player.getUuid()
                                    .equals(UUID.nameUUIDFromBytes(("OfflinePlayer:" + string).getBytes(StandardCharsets.UTF_8)));
                    }
                }
            }
        } else {
            return false;
        }
    }

    private static boolean isFullyEquipped(PlayerEntity player) {
        for (EquipmentSlot slot : EQUIPMENT_SLOTS) {
            if (player.getEquippedStack(slot).isEmpty()) {
                return false;
            }
        }

        return true;
    }
}
