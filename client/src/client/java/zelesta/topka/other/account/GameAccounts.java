package zelesta.topka.other.account;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.sun.jna.platform.win32.Crypt32Util;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.UUID;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import zelesta.topka.other.config.ZelestaPaths;

@Environment(EnvType.CLIENT)
public final class GameAccounts {
    private static final Logger LOGGER = LoggerFactory.getLogger("client/Accounts");
    private static final Object FILE_LOCK = new Object();

    private GameAccounts() {
    }

    public static State load() {
        synchronized (FILE_LOCK) {
            Path accounts = ZelestaPaths.ACCOUNTS;
            List<Account> accounts2 = new ArrayList<>();
            String selected = "";

            try {
                if (Files.exists(accounts)) {
                    String text = new String(Crypt32Util.cryptUnprotectData(Files.readAllBytes(accounts)), StandardCharsets.UTF_8);
                    JsonObject json = JsonParser.parseString(text).getAsJsonObject();
                    selected = stringOf(json, "selected");
                    if (json.has("accounts") && json.get("accounts").isJsonArray()) {
                        for (JsonElement jsonElement : json.getAsJsonArray("accounts")) {
                            Account account = readAccount(jsonElement.getAsJsonObject());
                            if (account != null) {
                                accounts2.add(account);
                            }
                        }
                    }
                }
            } catch (RuntimeException | IOException exception) {
                LOGGER.warn("Accounts file unreadable: {}", exception.getClass().getSimpleName());
            }

            return new State(accounts2, selected);
        }
    }

    public static void save(List<Account> accounts, Account account) {
        synchronized (FILE_LOCK) {
            JsonObject json = new JsonObject();
            json.addProperty("selected", account == null ? "" : account.id());
            JsonArray jsonArray = new JsonArray();

            for (Account account2 : accounts) {
                jsonArray.add(toJson(account2));
            }

            json.add("accounts", jsonArray);
            Path accounts2 = ZelestaPaths.ACCOUNTS;

            try {
                Files.createDirectories(accounts2.getParent());
                Path path = accounts2.resolveSibling(accounts2.getFileName() + ".tmp");
                Files.write(path, Crypt32Util.cryptProtectData(json.toString().getBytes(StandardCharsets.UTF_8)));
                Files.move(path, accounts2, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            } catch (RuntimeException | IOException exception) {
                LOGGER.error("Unable to save accounts", exception);
            }
        }
    }

    private static Account readAccount(JsonObject json) {
        String name = stringOf(json, "name");
        String text = stringOf(json, "uuid").replace("-", "");
        if (!name.isBlank() && text.length() == 32) {
            UUID uuid = new UUID(Long.parseUnsignedLong(text.substring(0, 16), 16), Long.parseUnsignedLong(text.substring(16), 16));
            boolean microsoft = "MICROSOFT".equals(stringOf(json, "type"));
            long accessExpiresAt = json.has("accessExpiresAt") ? json.get("accessExpiresAt").getAsLong() : 0L;
            boolean slim = json.has("slim") && json.get("slim").getAsBoolean();
            return new Account(
                microsoft,
                name,
                uuid,
                stringOf(json, "refreshToken"),
                stringOf(json, "accessToken"),
                accessExpiresAt,
                stringOf(json, "skinUrl"),
                slim
            );
        } else {
            return null;
        }
    }

    private static JsonObject toJson(Account account) {
        JsonObject json = new JsonObject();
        json.addProperty("type", account.microsoft() ? "MICROSOFT" : "OFFLINE");
        json.addProperty("name", account.name());
        json.addProperty("uuid", account.id());
        json.addProperty("refreshToken", account.refreshToken());
        json.addProperty("accessToken", account.accessToken());
        json.addProperty("accessExpiresAt", account.accessExpiresAt());
        json.addProperty("skinUrl", account.skinUrl());
        json.addProperty("slim", account.slim());
        return json;
    }

    private static String stringOf(JsonObject json, String text) {
        return json.has(text) && json.get(text).isJsonPrimitive() ? json.get(text).getAsString() : "";
    }

    @Environment(EnvType.CLIENT)
    public record State(List<Account> accounts, String selected) {
    }
}
