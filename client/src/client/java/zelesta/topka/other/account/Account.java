package zelesta.topka.other.account;

import java.nio.charset.StandardCharsets;
import java.util.UUID;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;

@Environment(EnvType.CLIENT)
public record Account(
    boolean microsoft, String name, UUID uuid, String refreshToken, String accessToken, long accessExpiresAt, String skinUrl, boolean slim
) {
    public static Account offline(String name) {
        return new Account(false, name, offlineUuid(name), "", "", 0L, "", false);
    }

    public static UUID offlineUuid(String text) {
        return UUID.nameUUIDFromBytes(("OfflinePlayer:" + text).getBytes(StandardCharsets.UTF_8));
    }

    public boolean accessValid() {
        return this.microsoft && !this.accessToken.isBlank() && System.currentTimeMillis() < this.accessExpiresAt - 60000L;
    }

    public boolean sameAs(Account account) {
        return account != null && this.microsoft == account.microsoft && this.uuid.equals(account.uuid);
    }

    public String id() {
        return this.uuid.toString().replace("-", "");
    }
}
