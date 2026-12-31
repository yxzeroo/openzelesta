package zelesta.topka.features.module.impl.utils;

import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.TimeUnit;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.network.ClientConnection;
import net.minecraft.network.packet.c2s.common.ResourcePackStatusC2SPacket;
import net.minecraft.network.packet.c2s.common.ResourcePackStatusC2SPacket.Status;
import net.minecraft.network.packet.s2c.common.ResourcePackSendS2CPacket;
import zelesta.topka.features.module.api.Category;
import zelesta.topka.features.module.api.Module;
import zelesta.topka.features.module.api.ModuleInfo;
import zelesta.topka.features.module.api.settings.impl.BooleanSetting;
import zelesta.topka.other.utils.other.Instance;

@ModuleInfo(
    name = "No Server Pack",
    desc = "Blocks server packs",
    category = Category.OTHER
)
@Environment(EnvType.CLIENT)
public class NoServerPack extends Module {
    public final BooleanSetting onlyRequired = new BooleanSetting(this, "Only required packs", false);
    public final BooleanSetting spoofStatus = new BooleanSetting(this, "Spoof load status", true);
    public final BooleanSetting delayedConfirm = new BooleanSetting(this, "Delayed confirm", false);

    public static NoServerPack get() {
        return Instance.get(NoServerPack.class);
    }

    public boolean block(ResourcePackSendS2CPacket resourcePackSendS2CPacket, ClientConnection clientConnection, boolean flag) {
        if (!this.isEnabled()) {
            return false;
        }

        if (this.onlyRequired.getValue() && !resourcePackSendS2CPacket.required()) {
            return false;
        }

        UUID uuid = resourcePackSendS2CPacket.id();
        if (!this.spoofStatus.getValue()) {
            if (!flag) {
                return true;
            }

            sendStatuses(clientConnection, uuid, Status.DECLINED);
            return true;
        }

        if (!this.delayedConfirm.getValue()) {
            sendStatuses(clientConnection, uuid, Status.ACCEPTED, Status.DOWNLOADED, Status.SUCCESSFULLY_LOADED);
            return true;
        }

        long l = ThreadLocalRandom.current().nextLong(750L, 1550L);
        long l2 = ThreadLocalRandom.current().nextLong(2000L, 3050L);
        runLater(l, ()->sendStatuses(clientConnection, uuid, Status.ACCEPTED));
        runLater(l2 + l, ()->sendStatuses(clientConnection, uuid, Status.DOWNLOADED, Status.SUCCESSFULLY_LOADED));
        return true;
    }

    private static void runLater(long l, Runnable action) {
        CompletableFuture.delayedExecutor(l, TimeUnit.MILLISECONDS).execute(action);
    }

    private static void sendStatuses(ClientConnection clientConnection, UUID uuid, Status... status) {
        if (clientConnection.isOpen()) {
            int length = status.length;

            for (int i = 0; i < length; i++) {
                clientConnection.send(new ResourcePackStatusC2SPacket(uuid, status[i]));
            }
        }
    }
}
