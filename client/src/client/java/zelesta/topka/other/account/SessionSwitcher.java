package zelesta.topka.other.account;

import com.mojang.authlib.GameProfile;
import com.mojang.authlib.exceptions.AuthenticationException;
import com.mojang.authlib.minecraft.UserApiService;
import com.mojang.authlib.minecraft.UserApiService.UserProperties;
import com.mojang.authlib.yggdrasil.ProfileResult;
import com.mojang.authlib.yggdrasil.YggdrasilAuthenticationService;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.SocialInteractionsManager;
import net.minecraft.client.session.ProfileKeys;
import net.minecraft.client.session.Session;
import net.minecraft.client.session.report.AbuseReportContext;
import net.minecraft.client.session.report.ReporterEnvironment;
import net.minecraft.client.session.telemetry.TelemetryManager;
import net.minecraft.util.ApiServices;
import net.minecraft.util.Util;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import zelesta.topka.inject.MinecraftClientInvoker;

@Environment(EnvType.CLIENT)
public final class SessionSwitcher {
    private static final Logger LOGGER = LoggerFactory.getLogger("client/Accounts");

    private SessionSwitcher() {
    }

    public static CompletableFuture<Void> apply(MinecraftClient client, Account account) {
        return client.world != null
            ? CompletableFuture.failedFuture(new IllegalStateException("Leave the world before switching accounts."))
            : CompletableFuture.<SessionBundle>supplyAsync(() -> prepare(client, account), Util.getDownloadWorkerExecutor())
                .thenAcceptAsync(data -> data.install(client), client);
    }

    private static SessionBundle prepare(MinecraftClient client, Account account) {
        boolean microsoft = account.microsoft();
        String accessToken = microsoft ? account.accessToken() : "0";
        Session session = new Session(account.name(), account.uuid(), accessToken, Optional.empty(), Optional.empty());
        YggdrasilAuthenticationService authenticationService = microsoft
            ? new YggdrasilAuthenticationService(client.getNetworkProxy())
            : YggdrasilAuthenticationService.createOffline(client.getNetworkProxy());
        ApiServices services = ApiServices.create(authenticationService, client.runDirectory);
        CompletableFuture<ProfileResult> profile = microsoft
            ? CompletableFuture.supplyAsync(() -> {
                ProfileResult profileResult = services.sessionService().fetchProfile(account.uuid(), true);
                return profileResult != null ? profileResult : new ProfileResult(new GameProfile(account.uuid(), account.name()));
            }, Util.getDownloadWorkerExecutor())
            : CompletableFuture.completedFuture(new ProfileResult(new GameProfile(account.uuid(), account.name())));
        UserApiService userApi = microsoft ? authenticationService.createUserApiService(accessToken) : UserApiService.OFFLINE;
        CompletableFuture<UserProperties> properties = CompletableFuture.supplyAsync(() -> {
            try {
                return userApi.fetchProperties();
            } catch (AuthenticationException exception) {
                LOGGER.error("Failed to fetch user properties", exception);
                return UserApiService.OFFLINE_PROPERTIES;
            }
        }, Util.getDownloadWorkerExecutor());
        return new SessionBundle(services, session, profile, userApi, properties);
    }

    @Environment(EnvType.CLIENT)
    private record SessionBundle(
        ApiServices services,
        Session session,
        CompletableFuture<ProfileResult> profile,
        UserApiService userApi,
        CompletableFuture<UserProperties> properties
    ) {
        void install(MinecraftClient client) {
            MinecraftClientInvoker minecraftClientAccessor = (MinecraftClientInvoker)client;
            minecraftClientAccessor.zelesta$setApiServices(this.services);
            minecraftClientAccessor.zelesta$setSession(this.session);
            minecraftClientAccessor.zelesta$setGameProfileFuture(this.profile);
            minecraftClientAccessor.zelesta$setUserApiService(this.userApi);
            minecraftClientAccessor.zelesta$setUserPropertiesFuture(this.properties);
            minecraftClientAccessor.zelesta$setSocialInteractionsManager(new SocialInteractionsManager(client, this.userApi));
            minecraftClientAccessor.zelesta$setTelemetryManager(new TelemetryManager(client, this.userApi, this.session));
            minecraftClientAccessor.zelesta$setProfileKeys(ProfileKeys.create(this.userApi, this.session, client.runDirectory.toPath()));
            minecraftClientAccessor.zelesta$setAbuseReportContext(AbuseReportContext.create(ReporterEnvironment.ofIntegratedServer(), this.userApi));
            SessionSwitcher.LOGGER.info("Switched session to {}", this.session.getUsername());
        }
    }
}
