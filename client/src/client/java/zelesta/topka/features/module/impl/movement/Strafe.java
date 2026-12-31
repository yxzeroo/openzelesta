package zelesta.topka.features.module.impl.movement;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.util.math.Vec3d;
import zelesta.topka.features.module.api.Category;
import zelesta.topka.features.module.api.Module;
import zelesta.topka.features.module.api.ModuleInfo;
import zelesta.topka.features.module.api.settings.impl.BooleanSetting;
import zelesta.topka.features.module.api.settings.impl.ModeSetting;
import zelesta.topka.features.module.api.settings.impl.SliderSetting;
import zelesta.topka.features.module.impl.combat.AttackAura;
import zelesta.topka.other.manager.event_impl.EventMoveInput;
import zelesta.topka.other.manager.event_impl.EventUpdate;
import zelesta.topka.other.manager.events.orbit.EventHandler;
import zelesta.topka.other.manager.rotation.Rotation;
import zelesta.topka.other.manager.rotation.RotationComponent;
import zelesta.topka.other.utils.other.Instance;
import zelesta.topka.other.utils.player.MoveUtil;

@ModuleInfo(
    name = "Strafe",
    desc = "Omnidirectional sprint",
    category = Category.MOVEMENT
)
@Environment(EnvType.CLIENT)
public class Strafe extends Module {
    public final ModeSetting mode = new ModeSetting(this, "Mode", "Legit", "Matrix");
    public final SliderSetting speed = new SliderSetting(this, "Speed", 0.42F, 0.0F, 1.0F, 0.01F).setVisible(() -> this.mode.is("Matrix"));
    public final BooleanSetting damageBoost = new BooleanSetting(this, "Damage boost", true).setVisible(() -> this.mode.is("Matrix"));
    public final SliderSetting boostPower = new SliderSetting(this, "Boost power", 0.7F, 0.1F, 3.0F, 0.1F)
        .setVisible(() -> this.mode.is("Matrix") && this.damageBoost.getValue());
    private boolean legitFixPending;
    private float strafeCameraYaw;

    public static Strafe get() {
        return Instance.get(Strafe.class);
    }

    @Override
    public void onDisable() {
        super.onDisable();
        this.legitFixPending = false;
    }

    @EventHandler
    public void onUpdate(EventUpdate event) {
        if (mc.player != null && mc.world != null) {
            if (!this.mode.is("Matrix")) {
                this.legitFixPending = false;
                if (AttackAura.target == null && !mc.player.isGliding()) {
                    float f = movementAxis(mc.options.forwardKey.isPressed(), mc.options.backKey.isPressed());
                    float f2 = movementAxis(mc.options.leftKey.isPressed(), mc.options.rightKey.isPressed());
                    if (f != 0.0F || f2 != 0.0F) {
                        if (!(f > 0.0F) || f2 != 0.0F) {
                            this.strafeCameraYaw = Rotation.cameraYaw();
                            float yaw = MoveUtil.calcMoveYaw(this.strafeCameraYaw, f, f2);
                            RotationComponent.update(new Rotation(yaw, Rotation.cameraPitch()), 180.0F, 45.0F, 0, 15);
                            this.legitFixPending = true;
                        }
                    }
                }
            } else {
                boolean flag2 = this.damageBoost.getValue() && mc.player.hurtTime > 0;
                if (MoveUtil.isMoving()) {
                    MoveUtil.setSpeed(this.speed.getValue() * 1.5F * (flag2 ? 1.0F + this.boostPower.getValue() * 0.5F : 1.0F));
                } else {
                    Vec3d velocity = mc.player.getVelocity();
                    mc.player.setVelocity(0.0, velocity.y, 0.0);
                }
            }
        }
    }

    @EventHandler(
        priority = 250
    )
    public void onMoveInput(EventMoveInput event) {
        if (this.legitFixPending && mc.player != null && this.mode.is("Legit")) {
            this.legitFixPending = false;
            MoveFix.get().apply(event, mc.player.getYaw(), this.strafeCameraYaw);
        }
    }

    private static float movementAxis(boolean flag2, boolean flag3) {
        return flag2 == flag3 ? 0.0F : (flag2 ? 1.0F : -1.0F);
    }
}
