package zelesta.topka.features.module.impl.utils;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.PrintStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpResponse.BodyHandlers;
import java.time.Duration;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.locks.LockSupport;
import javax.imageio.ImageIO;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.SharedConstants;
import net.minecraft.client.network.ServerInfo;
import zelesta.topka.features.module.api.Category;
import zelesta.topka.features.module.api.Module;
import zelesta.topka.features.module.api.ModuleInfo;
import zelesta.topka.features.module.api.settings.impl.BooleanSetting;
import zelesta.topka.other.profile.ClientAccount;
import zelesta.topka.other.utils.other.DiscordIpc;
import zelesta.topka.other.utils.other.Instance;

@ModuleInfo(
    name = "Discord RPC",
    desc = "Discord Rich Presence",
    category = Category.OTHER
)
@Environment(EnvType.CLIENT)
public class DiscordRPC extends Module {
    private static final long UPDATE_INTERVAL_MILLIS = 5000L;
    private static final long RETRY_DELAY_MILLIS = 20000L;
    private static final long START_EPOCH_SECONDS = System.currentTimeMillis() / 1000L;
    private static final boolean launcherAllows = !"0".equals(System.getenv("ZLS_DISCORD_RPC"));
    private static final HttpClient HTTP_CLIENT = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10L)).build();
    private final Thread presenceThread;
    private final BooleanSetting showServer = new BooleanSetting(this, "Show server", false);
    private DiscordIpc discordIpc;
    private String lastActivityJson;
    private String lastStatus;
    private String avatarUrl;
    private long nextAttemptMillis;

    public DiscordRPC() {
        this.presenceThread = Thread.ofPlatform().daemon().name("Zelesta Discord RPC").start(this::runPresenceLoop);
    }

    public static DiscordRPC get() {
        return Instance.get(DiscordRPC.class);
    }

    private void runPresenceLoop() {
        for (; !Thread.currentThread().isInterrupted(); LockSupport.parkNanos(TimeUnit.MILLISECONDS.toNanos(UPDATE_INTERVAL_MILLIS))) {
            if (this.isEnabled() && launcherAllows) {
                this.updatePresence();
            } else {
                this.disconnect();
                if (launcherAllows && !Panic.isPanicActive() && this.avatarUrl == null) {
                    this.fetchAccount();
                }
            }
        }

        this.disconnect();
    }

    private void updatePresence() {
        long currentTimeMillis = System.currentTimeMillis();
        if (this.discordIpc != null || currentTimeMillis >= this.nextAttemptMillis) {
            try {
                if (this.discordIpc == null) {
                    this.discordIpc = DiscordIpc.open("1571320796738097294");
                }

                JsonObject jsonObject = this.buildActivity();
                String toString = jsonObject.toString();
                if (!toString.equals(this.lastActivityJson)) {
                    this.discordIpc.setActivity(jsonObject);
                    this.lastActivityJson = toString;
                }

                this.lastStatus = null;
            } catch (IOException exception) {
                this.logStatus(exception.getMessage());
                this.nextAttemptMillis = currentTimeMillis + 20000L;
                this.disconnect();
                return;
            }

            this.loadAvatar(this.discordIpc.user());
        }
    }

    public static boolean launcherAllows() {
        return launcherAllows;
    }

    private void fetchAccount() {
        long currentTimeMillis = System.currentTimeMillis();
        if (currentTimeMillis >= this.nextAttemptMillis) {
            JsonObject json;
            try (DiscordIpc discordIpc = DiscordIpc.open("1571320796738097294")) {
                json = discordIpc.user();
            } catch (IOException exception) {
                this.nextAttemptMillis = currentTimeMillis + 20000L;
                return;
            }

            this.loadAvatar(json);
            if (this.avatarUrl == null) {
                this.nextAttemptMillis = currentTimeMillis + 20000L;
            }
        }
    }

    private void logStatus(String text4) {
        if (!String.valueOf(text4).equals(this.lastStatus)) {
            System.err.println("[zelesta] Discord RPC: " + text4);
        }

        this.lastStatus = String.valueOf(text4);
    }

    private void loadAvatar(JsonObject json) {
        try {
            String string = getAvatarUrl(json);
            if (string == null || string.equals(this.avatarUrl)) {
                return;
            }

            HttpResponse<byte[]> httpResponse = HTTP_CLIENT.send(
                HttpRequest.newBuilder(URI.create(string)).timeout(Duration.ofSeconds(10L)).build(), BodyHandlers.ofByteArray()
            );
            if (httpResponse.statusCode() != 200) {
                throw new IOException("avatar download returned HTTP " + httpResponse.statusCode());
            }

            BufferedImage bufferedImage = ImageIO.read(new ByteArrayInputStream(httpResponse.body()));
            if (bufferedImage == null) {
                throw new IOException("avatar is not a readable image");
            }

            mc.execute(() -> ClientAccount.get().setDiscordAvatar(bufferedImage));
            this.avatarUrl = string;
        } catch (IOException exception) {
            this.logStatus(exception.getMessage());
        } catch (InterruptedException exception2) {
            Thread.currentThread().interrupt();
        }
    }

    private static String getAvatarUrl(JsonObject json) throws IOException {
        if (json == null) {
            return null;
        } else {
            JsonElement jsonElement = json.get("id");
            if (jsonElement != null && jsonElement.isJsonPrimitive() && jsonElement.getAsJsonPrimitive().isString()) {
                String text4 = jsonElement.getAsString();
                if (!text4.matches("[1-9][0-9]{0,19}")) {
                    throw new IOException("Invalid Discord user id");
                } else {
                    long l;
                    try {
                        l = Long.parseUnsignedLong(text4);
                    } catch (NumberFormatException exception) {
                        throw new IOException("Discord user id exceeds unsigned 64-bit range", exception);
                    }

                    JsonElement avatar = json.get("avatar");
                    if (avatar != null && !avatar.isJsonNull()) {
                        if (avatar.isJsonPrimitive()
                            && avatar.getAsJsonPrimitive().isString()
                            && avatar.getAsString().matches("(?:a_)?[0-9a-f]{32}")) {
                            return "https://cdn.discordapp.com/avatars/" + text4 + "/" + avatar.getAsString() + ".png?size=256";
                        } else {
                            throw new IOException("Invalid Discord avatar hash");
                        }
                    } else {
                        return "https://cdn.discordapp.com/embed/avatars/" + ((l >>> 22) % 6L) + ".png";
                    }
                }
            } else {
                throw new IOException("Invalid Discord user id");
            }
        }
    }

    private void disconnect() {
        if (this.discordIpc != null) {
            try {
                this.discordIpc.close();
            } catch (IOException exception) {
                System.err.println("[zelesta] Discord RPC close failed: " + exception.getMessage());
            }

            this.discordIpc = null;
            this.lastActivityJson = null;
        }
    }

    private JsonObject buildActivity() {
        JsonObject json = new JsonObject();
        json.addProperty("start", START_EPOCH_SECONDS);
        JsonObject json2 = new JsonObject();
        json2.addProperty("large_image", "https://zelesta.win/brand/logo-chrome.png");
        json2.addProperty("large_text", "Zelesta Client");
        JsonArray jsonArray = new JsonArray();
        jsonArray.add(createButton("Discord", "https://discord.gg/SBhNesHcrM"));
        jsonArray.add(createButton("Website", "https://zelesta.win"));
        JsonObject json3 = new JsonObject();
        json3.addProperty("type", 0);
        json3.addProperty("details", this.describeLocation());
        json3.addProperty("state", "Minecraft " + SharedConstants.getGameVersion().name());
        json3.add("timestamps", json);
        json3.add("assets", json2);
        json3.add("buttons", jsonArray);
        return json3;
    }

    private String describeLocation() {
        if (mc.world == null) {
            return "In the main menu";
        } else if (mc.isInSingleplayer()) {
            return "Playing singleplayer";
        } else {
            ServerInfo currentServerEntry = mc.getCurrentServerEntry();
            if (this.showServer.getValue() && currentServerEntry != null) {
                return "Playing on " + currentServerEntry.address;
            } else {
                return "Playing multiplayer";
            }
        }
    }

    private static JsonObject createButton(String text4, String text5) {
        JsonObject json = new JsonObject();
        json.addProperty("label", text4);
        json.addProperty("url", text5);
        return json;
    }
}
