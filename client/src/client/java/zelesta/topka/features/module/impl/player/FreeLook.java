package zelesta.topka.features.module.impl.player;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.option.Perspective;
import org.lwjgl.glfw.GLFW;
import zelesta.topka.features.module.api.Category;
import zelesta.topka.features.module.api.Module;
import zelesta.topka.features.module.api.ModuleInfo;
import zelesta.topka.features.module.api.settings.impl.BindSetting;
import zelesta.topka.features.module.api.settings.impl.ModeSetting;
import zelesta.topka.features.module.impl.combat.AttackAura;
import zelesta.topka.other.manager.event_impl.EventKey;
import zelesta.topka.other.manager.event_impl.EventTick;
import zelesta.topka.other.manager.event_impl.WorldLoadEvent;
import zelesta.topka.other.manager.events.orbit.EventHandler;
import zelesta.topka.other.manager.rotation.FreeLookUtil;

@ModuleInfo(
    name = "Free Look",
    desc = "Free camera rotation",
    category = Category.PLAYER
)
@Environment(EnvType.CLIENT)
public class FreeLook extends Module {
    public final ModeSetting type = new ModeSetting(this, "Mode", "Toggle", "Hold");
    public final BindSetting bind = new BindSetting(this, "Key", -1);
    private boolean looking;
    private Perspective perspective = Perspective.FIRST_PERSON;

    @Override
    public void onEnable() {
        super.onEnable();
        if (this.bind.get() <= 0 || this.type.is("Toggle")) {
            this.startLooking();
        }
    }

    @Override
    public void onDisable() {
        super.onDisable();
        if (this.looking) {
            this.stopLooking();
        }
    }

    @EventHandler
    public void onWorldLoad(WorldLoadEvent event) {
        if (this.looking) {
            this.stopLooking();
        }
    }

    @EventHandler
    public void onKey(EventKey event) {
        if (mc.currentScreen == null && mc.player != null) {
            int bind = this.bind.get();
            if (bind >= 0 && event.getKey() == bind) {
                if (this.type.is("Toggle")) {
                    if (this.looking) {
                        this.stopLooking();
                    } else {
                        this.startLooking();
                    }
                } else if (!this.looking) {
                    this.startLooking();
                }
            }
        }
    }

    @EventHandler
    public void onTick(EventTick event) {
        if (mc.player != null) {
            int bind = this.bind.get();
            if (bind >= 0 && this.type.is("Hold")) {
                boolean flag2 = mc.currentScreen == null
                    && mc.getWindow() != null
                    && (
                        bind <= 7
                            ? GLFW.glfwGetMouseButton(mc.getWindow().getHandle(), bind) == 1
                            : GLFW.glfwGetKey(mc.getWindow().getHandle(), bind) == 1
                    );
                if (flag2 && !this.looking) {
                    this.startLooking();
                } else if (!flag2 && this.looking) {
                    this.stopLooking();
                }
            }

            if (this.looking) {
                FreeLookUtil.active = true;
            }
        }
    }

    private void startLooking() {
        if (mc.player != null) {
            this.looking = true;
            if (mc.options != null) {
                this.perspective = mc.options.getPerspective();
                mc.options.setPerspective(Perspective.THIRD_PERSON_BACK);
            }

            FreeLookUtil.freeYaw = mc.player.getYaw();
            FreeLookUtil.freePitch = mc.player.getPitch();
            FreeLookUtil.forced = true;
            FreeLookUtil.active = true;
        }
    }

    private void stopLooking() {
        this.looking = false;
        FreeLookUtil.forced = false;
        AttackAura attackAura = AttackAura.get();
        if (attackAura == null || !attackAura.isEnabled()) {
            FreeLookUtil.active = false;
        }

        if (mc.options != null) {
            mc.options.setPerspective(this.perspective != null ? this.perspective : Perspective.FIRST_PERSON);
        }
    }
}
