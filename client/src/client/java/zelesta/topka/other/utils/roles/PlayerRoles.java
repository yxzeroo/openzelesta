package zelesta.topka.other.utils.roles;

import com.mojang.authlib.GameProfile;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Pattern;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayNetworkHandler;
import net.minecraft.client.network.PlayerListEntry;
import net.minecraft.scoreboard.Team;
import net.minecraft.text.Text;
import net.minecraft.world.GameMode;
import org.jspecify.annotations.Nullable;

@Environment(EnvType.CLIENT)
public final class PlayerRoles {
    private static final Pattern PLAYER_NAME = Pattern.compile("[.*]?[A-Za-z0-9_]{3,16}");
    private static final ClassifyHelper.Line DEFAULT_LINE = new ClassifyHelper.Line(
        "Star + rank", Map.of(), ClassifyHelper.WORDS, "★☆✦✧✪✩✫✬✭✮✯⭐✰❂⚝✴✵✶✷✸✹⍟", true
    );
    private final Map<UUID, CachedRole> cache = new HashMap<>();
    private List<String> names = List.of();
    private int media;
    private int staff;
    private int entries;
    private int listed;

    public List<String> names() {
        return this.names;
    }

    public int media() {
        return this.media;
    }

    public int staff() {
        return this.staff;
    }

    public int entries() {
        return this.entries;
    }

    public int listed() {
        return this.listed;
    }

    public void clear() {
        this.cache.clear();
        this.names = List.of();
        this.media = 0;
        this.staff = 0;
        this.entries = 0;
        this.listed = 0;
    }

    public void read(MinecraftClient client, boolean flag, boolean flag2) {
        ClientPlayNetworkHandler networkHandler = client.getNetworkHandler();
        if (networkHandler != null && client.player != null) {
            UUID uuid = client.player.getUuid();
            Collection<PlayerListEntry> listedPlayerListEntries = networkHandler.getListedPlayerListEntries();
            List<PlayerListEntry> playerListEntries = new ArrayList<>();
            List<CachedRole> datas = new ArrayList<>();
            int entries = 0;
            int listed = 0;
            int i = 0;

            for (PlayerListEntry playerListEntry : networkHandler.getPlayerList()) {
                UUID uuid2 = playerListEntry.getProfile().id();
                if (uuid2 != null && !uuid2.equals(uuid)) {
                    entries++;
                    listed += listedPlayerListEntries.contains(playerListEntry) ? 1 : 0;
                    CachedRole data = this.classifyEntry(uuid2, playerListEntry);
                    if ((data.media() || data.staff() != null) && playerListEntry.getGameMode() != GameMode.SPECTATOR) {
                        playerListEntries.add(playerListEntry);
                        datas.add(data);
                        i += data.staff() != null && data.staff().iconOnly() ? 1 : 0;
                    }
                }
            }

            if (this.cache.size() > entries) {
                Set<UUID> set = new HashSet<>();

                for (PlayerListEntry playerListEntry2 : networkHandler.getPlayerList()) {
                    set.add(playerListEntry2.getProfile().id());
                }

                this.cache.keySet().retainAll(set);
            }

            boolean flag3 = i <= Math.max(6.0F, entries * 0.3F);
            List<String> names = new ArrayList<>();
            int media = 0;
            int staff = 0;

            for (int j = 0; j < playerListEntries.size(); j++) {
                CachedRole data2 = datas.get(j);
                boolean flag4 = data2.staff() != null && (flag3 || !data2.staff().iconOnly());
                media += data2.media() ? 1 : 0;
                staff += flag4 ? 1 : 0;
                if (flag && data2.media() || flag2 && flag4) {
                    names.add(playerListEntries.get(j).getProfile().name());
                }
            }

            this.names = names;
            this.media = media;
            this.staff = staff;
            this.entries = entries;
            this.listed = listed;
        } else {
            this.clear();
        }
    }

    private CachedRole classifyEntry(UUID uuid, PlayerListEntry playerListEntry) {
        Text displayName = playerListEntry.getDisplayName();
        Team scoreboardTeam = playerListEntry.getScoreboardTeam();
        Text prefix = scoreboardTeam == null ? null : scoreboardTeam.getPrefix();
        Text suffix = scoreboardTeam == null ? null : scoreboardTeam.getSuffix();
        CachedRole data = this.cache.get(uuid);
        if (data != null && data.display() == displayName && data.team() == scoreboardTeam && data.prefix() == prefix && data.suffix() == suffix) {
            return data;
        } else {
            String name = playerListEntry.getProfile().name();
            String text = scoreboardTeam == null ? null : scoreboardTeam.getName();
            boolean realPlayer = isRealPlayer(playerListEntry.getProfile());
            CachedRole data2 = new CachedRole(
                displayName,
                scoreboardTeam,
                prefix,
                suffix,
                realPlayer && ClassifyHelper.media(name, displayName, prefix, text),
                realPlayer ? ClassifyHelper.classify(name, displayName, prefix, suffix, text, DEFAULT_LINE) : null
            );
            this.cache.put(uuid, data2);
            return data2;
        }
    }

    public static boolean isRealPlayer(@Nullable GameProfile gameProfile) {
        return gameProfile != null
            && gameProfile.id() != null
            && gameProfile.id().version() != 2
            && gameProfile.name() != null
            && PLAYER_NAME.matcher(gameProfile.name()).matches();
    }

    @Environment(EnvType.CLIENT)
    private record CachedRole(
        @Nullable Text display,
        @Nullable Team team,
        @Nullable Text prefix,
        @Nullable Text suffix,
        boolean media,
        ClassifyHelper.@Nullable Better staff
    ) {
    }
}
