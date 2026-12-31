package zelesta.topka.features.module.impl.movement;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.util.PlayerInput;
import zelesta.topka.features.module.api.Category;
import zelesta.topka.features.module.api.Module;
import zelesta.topka.features.module.api.ModuleInfo;
import zelesta.topka.features.module.api.settings.impl.BooleanSetting;
import zelesta.topka.features.module.api.settings.impl.ModeSetting;
import zelesta.topka.other.manager.event_impl.EventUpdate;
import zelesta.topka.other.manager.events.orbit.EventHandler;
import zelesta.topka.other.utils.other.Instance;

@ModuleInfo(
    name = "Auto Walk",
    desc = "Auto walks forward",
    category = Category.MOVEMENT
)
@Environment(EnvType.CLIENT)
public class AutoWalk extends Module {
    private final ModeSetting direction = new ModeSetting(this, "Direction", "Forward", "Backward", "Left", "Right");
    private final BooleanSetting disableOnInput = new BooleanSetting(this, "Disable on input", true);

    public static AutoWalk get() {
        return Instance.get(AutoWalk.class);
    }

    @Override
    public void onDisable() {
        super.onDisable();
        if (mc.player != null) {
            mc.options.forwardKey.setPressed(false);
            mc.options.backKey.setPressed(false);
            mc.options.leftKey.setPressed(false);
            mc.options.rightKey.setPressed(false);
        }
    }

    @EventHandler
    public void onUpdate(EventUpdate event) {
        if (mc.player != null && mc.world != null) {
            if (this.disableOnInput.getValue() && this.isManualOverride()) {
                this.setEnabled(false);
            } else {
                mc.options.forwardKey.setPressed(this.direction.is("Forward"));
                mc.options.backKey.setPressed(this.direction.is("Backward"));
                mc.options.leftKey.setPressed(this.direction.is("Left"));
                mc.options.rightKey.setPressed(this.direction.is("Right"));
            }
        }
    }

    private boolean isManualOverride() {
        PlayerInput playerInput = mc.player.input.playerInput;
        switch (this.direction.getValue()) {
            case "Backward" -> {
                if (playerInput.forward() || playerInput.left() || playerInput.right()) {
                    return true;
                }
            }
            case "Left" -> {
                if (playerInput.forward() || playerInput.backward() || playerInput.right()) {
                    return true;
                }
            }
            case "Right" -> {
                if (playerInput.forward() || playerInput.backward() || playerInput.left()) {
                    return true;
                }
            }
            case "Forward" -> {
                if (playerInput.backward() || playerInput.left() || playerInput.right()) {
                    return true;
                }
            }
        }

        return false;
    }
}
