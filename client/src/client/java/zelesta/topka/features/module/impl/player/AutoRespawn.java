package zelesta.topka.features.module.impl.player;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import zelesta.topka.features.module.api.Category;
import zelesta.topka.features.module.api.Module;
import zelesta.topka.features.module.api.ModuleInfo;
import zelesta.topka.features.module.api.settings.impl.BooleanSetting;
import zelesta.topka.features.module.api.settings.impl.SliderSetting;
import zelesta.topka.features.module.api.settings.impl.StringSetting;
import zelesta.topka.features.module.impl.combat.AttackAura;
import zelesta.topka.other.manager.event_impl.EventTick;
import zelesta.topka.other.manager.event_impl.WorldLoadEvent;
import zelesta.topka.other.manager.events.orbit.EventHandler;
import zelesta.topka.other.utils.math.TimerUtil;
import zelesta.topka.other.utils.other.Instance;

@ModuleInfo(
    name = "Auto Respawn",
    category = Category.PLAYER,
    desc = "Auto respawns after death"
)
@Environment(EnvType.CLIENT)
public class AutoRespawn extends Module {
    private final SliderSetting delay = new SliderSetting(this, "Delay", 500.0F, 0.0F, 3000.0F, 50.0F);
    private final BooleanSetting disableAttackAura = new BooleanSetting(this, "Disable Attack Aura", false);
    private final StringSetting commandAfterRespawn = new StringSetting(this, "Command after respawn", "");
    private final TimerUtil timerUtil = new TimerUtil();
    private boolean deathSeen;
    private boolean respawnRequested;
    private boolean commandPending;

    public static AutoRespawn get() {
        return Instance.get(AutoRespawn.class);
    }

    @Override
    protected void onDisable() {
        this.deathSeen = false;
        this.respawnRequested = false;
        this.commandPending = false;
    }

    @EventHandler
    public void onWorldLoad(WorldLoadEvent event) {
        this.deathSeen = false;
        this.respawnRequested = false;
        this.commandPending = false;
    }

    @EventHandler
    public void onTick(EventTick event) {
        if (mc.player != null && mc.world != null) {
            if (mc.player.isAlive()) {
                if (this.deathSeen && this.respawnRequested) {
                    this.deathSeen = false;
                    this.respawnRequested = false;
                    String commandAfterRespawn = this.commandAfterRespawn.getValue().trim();
                    if (!commandAfterRespawn.isEmpty()) {
                        this.commandPending = true;
                    }

                    if (this.disableAttackAura.getValue()) {
                        AttackAura attackAura = AttackAura.get();
                        if (attackAura != null && attackAura.isEnabled()) {
                            attackAura.setEnabled(false);
                        }
                    }
                } else {
                    this.deathSeen = false;
                    this.respawnRequested = false;
                }
            } else if (!this.deathSeen) {
                this.deathSeen = true;
                this.respawnRequested = false;
                this.timerUtil.reset();
            } else if (!this.respawnRequested && this.timerUtil.isReached(this.delay.getValue().longValue())
                || this.respawnRequested && this.timerUtil.isReached(1000L)) {
                mc.player.requestRespawn();
                this.respawnRequested = true;
                this.timerUtil.reset();
            }

            if (this.commandPending && mc.player.isAlive() && mc.player.networkHandler != null) {
                this.commandPending = false;
                String content = this.commandAfterRespawn.getValue().trim();
                if (content.startsWith("/")) {
                    mc.player.networkHandler.sendChatCommand(content.substring(1));
                } else {
                    mc.player.networkHandler.sendChatMessage(content);
                }
            }
        } else {
            this.deathSeen = false;
            this.respawnRequested = false;
        }
    }
}
