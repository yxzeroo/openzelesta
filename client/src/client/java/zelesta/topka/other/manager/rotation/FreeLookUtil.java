package zelesta.topka.other.manager.rotation;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.util.math.MathHelper;
import zelesta.engine.Client;
import zelesta.topka.features.module.impl.player.FreeLook;
import zelesta.topka.other.manager.event_impl.EventLook;
import zelesta.topka.other.manager.event_impl.EventPacket;
import zelesta.topka.other.manager.event_impl.EventRotation;
import zelesta.topka.other.manager.event_impl.EventTick;
import zelesta.topka.other.manager.event_impl.WorldLoadEvent;
import zelesta.topka.other.manager.events.orbit.EventHandler;
import zelesta.topka.other.utils.math.ServerUtil;
import zelesta.topka.other.utils.player.TimerSpeed;

@Environment(EnvType.CLIENT)
public class FreeLookUtil extends Component {
    public static boolean active;
    public static boolean forced;
    public static float freeYaw;
    public static float freePitch;
    private static boolean freeLookActive;

    public static void setActive(boolean active2) {
        if (!active2 && forced) {
            FreeLook freeLook = Client.get() != null && Client.get().moduleManager() != null
                ? Client.get().moduleManager().get(FreeLook.class)
                : null;
            if (freeLook != null && freeLook.isEnabled()) {
                return;
            }

            forced = false;
        }

        active = active2;
    }

    public static void lock(float freeYaw2, float freePitch2) {
        freeYaw = freeYaw2;
        freePitch = freePitch2;
        active = true;
        freeLookActive = true;
    }

    @EventHandler
    public void onEvent(EventLook event) {
        if (active) {
            this.updateLook(event.getYaw(), event.getPitch());
            event.cancel();
        }
    }

    @EventHandler
    public void onEvent(EventRotation event) {
        boolean active2 = active;
        if (active2 && !freeLookActive) {
            freeYaw = event.getYaw();
            freePitch = event.getPitch();
        }

        freeLookActive = active2;
        if (active2) {
            event.setYaw(freeYaw);
            event.setPitch(freePitch);
        } else {
            freeYaw = event.getYaw();
            freePitch = event.getPitch();
        }
    }

    @EventHandler
    public void onEvent(EventTick event) {
        ServerUtil.tick();
    }

    @EventHandler
    public void onPacket(EventPacket event) {
        ServerUtil.packet(event);
    }

    @EventHandler
    public void onWorldLoad(WorldLoadEvent event) {
        forced = false;
        active = false;
        freeLookActive = false;
        freeYaw = 0.0F;
        freePitch = 0.0F;
        TimerSpeed.resetSpeed();
        ServerUtil.reset();
    }

    private void updateLook(double d, double d2) {
        freePitch = MathHelper.clamp((float)(freePitch + d2 * 0.15), -90.0F, 90.0F);
        freeYaw = (float)(freeYaw + d * 0.15);
    }
}
