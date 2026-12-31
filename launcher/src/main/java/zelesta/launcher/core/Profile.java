package zelesta.launcher.core;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.time.Instant;
import java.time.OffsetDateTime;

public record Profile(String username, String role, String planType, boolean lifetime, Instant expiresAt, boolean betaChannel) {
    public boolean isExpired() {
        return !this.lifetime && this.expiresAt != null && this.expiresAt.isBefore(Instant.now());
    }

    public String plan() {
        return this.planType;
    }

    public static Profile from(JsonObject json) {
        JsonElement jsonElement = json.get("expiresAt");
        return new Profile(
            json.get("username").getAsString(),
            json.get("role").getAsString(),
            json.get("planType").getAsString(),
            json.get("isLifetime").getAsBoolean(),
            jsonElement != null && !jsonElement.isJsonNull() ? OffsetDateTime.parse(jsonElement.getAsString()).toInstant() : null,
            json.get("betaChannel").getAsBoolean()
        );
    }
}
