package zelesta.topka.other.presence;

import com.google.gson.JsonArray;
import com.google.gson.JsonNull;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpRequest.BodyPublishers;
import java.net.http.HttpRequest.Builder;
import java.net.http.HttpResponse;
import java.net.http.HttpResponse.BodyHandlers;
import java.time.Duration;
import java.util.Comparator;
import java.util.HashSet;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.world.ClientWorld;
import zelesta.topka.features.module.impl.render.NameTag;

@Environment(EnvType.CLIENT)
public final class PlayerPresence {
    private static final URI URI = java.net.URI.create("https://zelesta.win/api/v1/launcher/presence");
    private static final int MAX_PLAYERS = 128;
    private static final long REQUEST_INTERVAL_NANOS = Duration.ofSeconds(6L).toNanos();
    private static final long ONLINE_TTL_NANOS = Duration.ofSeconds(12L).toNanos();
    private static final long PUBLICATION_TTL_NANOS = Duration.ofSeconds(28L).toNanos();
    private static PlayerPresence playerPresence;
    private final String sessionToken;
    private final HttpClient httpClient = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(3L)).build();
    private ClientWorld clientWorld;
    private boolean badgesActive;
    private UUID uuid;
    private Set<UUID> onlineUuids = Set.of();
    private long onlineExpiresAt;
    private long nextRequestAt;
    private long sequence;
    private long viewVersion;
    private long publicationExpiresAt;
    private PendingRequest pendingRequest;

    private PlayerPresence(String sessionToken) {
        this.sessionToken = sessionToken;
        this.publicationExpiresAt = System.nanoTime();
    }

    public static void register() {
        // Vendor presence reporting disabled (implementation kept below).
    }

    public static boolean isOnline(UUID uuid) {
        return false;
    }

    @SuppressWarnings("unused")
    private static void registerVendor() {
        String zlsPresenceSession = System.getenv("ZLS_PRESENCE_SESSION");
        if (zlsPresenceSession != null && !zlsPresenceSession.isBlank()) {
            playerPresence = new PlayerPresence(zlsPresenceSession);
            ClientTickEvents.END_CLIENT_TICK.register(playerPresence::onClientTick);
        }
    }

    private void onClientTick(MinecraftClient client) {
        NameTag nameTag = NameTag.get();
        boolean badgesActive = client.world != null && client.player != null && nameTag.isEnabled() && nameTag.zelestaBadges.getValue();
        UUID uuid = badgesActive && !nameTag.anonymous.getValue() ? client.player.getUuid() : null;
        long nanoTime = System.nanoTime();
        if (this.clientWorld != client.world || this.badgesActive != badgesActive) {
            this.clientWorld = client.world;
            this.badgesActive = badgesActive;
            this.onlineUuids = Set.of();
            this.viewVersion++;
            this.nextRequestAt = nanoTime;
        }

        if (!Objects.equals(this.uuid, uuid)) {
            this.uuid = uuid;
            this.nextRequestAt = nanoTime;
        }

        if (this.pendingRequest != null) {
            if (!this.pendingRequest.response().isDone()) {
                return;
            }

            Set<UUID> now = this.pendingRequest.response().getNow(null);
            if (now != null) {
                if (!this.pendingRequest.published()) {
                    this.publicationExpiresAt = nanoTime;
                }

                if (this.pendingRequest.viewVersion() == this.viewVersion) {
                    this.onlineUuids = now;
                    this.onlineExpiresAt = nanoTime + ONLINE_TTL_NANOS;
                }
            }

            this.pendingRequest = null;
        }

        if ((this.badgesActive || nanoTime - this.publicationExpiresAt < 0L) && nanoTime - this.nextRequestAt >= 0L) {
            this.nextRequestAt = nanoTime + REQUEST_INTERVAL_NANOS;
            this.pendingRequest = new PendingRequest(this.viewVersion, this.uuid != null, this.request(client));
            if (this.uuid != null) {
                this.publicationExpiresAt = nanoTime + PUBLICATION_TTL_NANOS;
            }
        }
    }

    private CompletableFuture<Set<UUID>> request(MinecraftClient client) {
        JsonArray jsonArray = new JsonArray();
        if (this.badgesActive && client.getNetworkHandler() != null) {
            this.clientWorld
                .getPlayers()
                .stream()
                .filter(player -> player != client.player && client.getNetworkHandler().getPlayerListEntry(player.getUuid()) != null)
                .sorted(Comparator.comparingDouble(player2 -> player2.squaredDistanceTo(client.player)))
                .limit(128L)
                .forEach(player3 -> jsonArray.add(player3.getUuid().toString()));
        }

        JsonObject json = new JsonObject();
        json.addProperty("sequence", ++this.sequence);
        if (this.uuid == null) {
            json.add("publish", JsonNull.INSTANCE);
        } else {
            json.addProperty("publish", this.uuid.toString());
        }

        json.add("nearby", jsonArray);
        HttpRequest httpRequest = HttpRequest.newBuilder(URI).timeout(Duration.ofSeconds(4L)).header("Content-Type", "application/json").header("Authorization", "Bearer " + this.sessionToken).POST(BodyPublishers.ofString(json.toString())).build();
        return this.httpClient.sendAsync(httpRequest, BodyHandlers.ofString()).thenApply(PlayerPresence::readOnline).exceptionally(throwable -> null);
    }

    private static Set<UUID> readOnline(HttpResponse<String> httpResponse) {
        if (httpResponse.statusCode() != 200) {
            return null;
        } else {
            try {
                JsonArray jsonArray = JsonParser.parseString(httpResponse.body()).getAsJsonObject().getAsJsonArray("online");
                if (jsonArray != null && jsonArray.size() <= MAX_PLAYERS) {
                    Set<UUID> set2 = new HashSet<>();
                    jsonArray.forEach(jsonElement -> set2.add(UUID.fromString(jsonElement.getAsString())));
                    return set2;
                } else {
                    return null;
                }
            } catch (IllegalStateException | IllegalArgumentException | UnsupportedOperationException | JsonParseException exception) {
                return null;
            }
        }
    }

    @Environment(EnvType.CLIENT)
    private record PendingRequest(long viewVersion, boolean published, CompletableFuture<Set<UUID>> response) {
    }
}
