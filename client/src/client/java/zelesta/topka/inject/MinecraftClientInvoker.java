package zelesta.topka.inject;

import com.mojang.authlib.minecraft.UserApiService;
import com.mojang.authlib.minecraft.UserApiService.UserProperties;
import com.mojang.authlib.yggdrasil.ProfileResult;
import java.util.concurrent.CompletableFuture;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.SocialInteractionsManager;
import net.minecraft.client.session.ProfileKeys;
import net.minecraft.client.session.Session;
import net.minecraft.client.session.report.AbuseReportContext;
import net.minecraft.client.session.telemetry.TelemetryManager;
import net.minecraft.util.ApiServices;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.gen.Accessor;

@Environment(EnvType.CLIENT)
@Mixin({MinecraftClient.class})
public interface MinecraftClientInvoker {
    @Mutable
    @Accessor("apiServices")
    void zelesta$setApiServices(ApiServices apiServices);

    @Mutable
    @Accessor("session")
    void zelesta$setSession(Session session);

    @Mutable
    @Accessor("gameProfileFuture")
    void zelesta$setGameProfileFuture(CompletableFuture<ProfileResult> completableFuture);

    @Mutable
    @Accessor("userApiService")
    void zelesta$setUserApiService(UserApiService userApiService);

    @Mutable
    @Accessor("userPropertiesFuture")
    void zelesta$setUserPropertiesFuture(CompletableFuture<UserProperties> completableFuture);

    @Mutable
    @Accessor("socialInteractionsManager")
    void zelesta$setSocialInteractionsManager(SocialInteractionsManager socialInteractionsManager);

    @Mutable
    @Accessor("telemetryManager")
    void zelesta$setTelemetryManager(TelemetryManager telemetryManager);

    @Mutable
    @Accessor("profileKeys")
    void zelesta$setProfileKeys(ProfileKeys profileKeys);

    @Accessor("abuseReportContext")
    void zelesta$setAbuseReportContext(AbuseReportContext abuseReportContext);
}
