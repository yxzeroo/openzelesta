package zelesta.topka.features.module.impl.movement;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.util.math.MathHelper;
import zelesta.topka.features.module.api.Category;
import zelesta.topka.features.module.api.Module;
import zelesta.topka.features.module.api.ModuleInfo;
import zelesta.topka.features.module.api.settings.impl.BooleanSetting;
import zelesta.topka.features.module.api.settings.impl.ModeSetting;
import zelesta.topka.other.manager.event_impl.EventMoveInput;
import zelesta.topka.other.manager.event_impl.WorldLoadEvent;
import zelesta.topka.other.manager.events.orbit.EventHandler;
import zelesta.topka.other.manager.rotation.RotationComponent;
import zelesta.topka.other.utils.aura.CombatUtil;
import zelesta.topka.other.utils.other.Instance;

@ModuleInfo(
    name = "MoveFix",
    desc = "Camera-relative move",
    category = Category.MOVEMENT
)
@Environment(EnvType.CLIENT)
public class MoveFix extends Module {
    private static final float MIN_YAW_DIFFERENCE = 2.0F;
    private static final float MAX_YAW_CORRECTION = 30.0F;
    private static final float MAX_SPRINT_ANGLE = 50.0F;
    public final ModeSetting mode = new ModeSetting(this, "Mode", "Free", "Strict");
    public final BooleanSetting global = new BooleanSetting(this, "Global", true);
    public final BooleanSetting keepSprint = new BooleanSetting(this, "Keep sprint", true);
    private float yawCorrection;

    public static MoveFix get() {
        return Instance.get(MoveFix.class);
    }

    @Override
    public void onDisable() {
        super.onDisable();
        this.yawCorrection = 0.0F;
    }

    @EventHandler
    public void onWorldLoad(WorldLoadEvent event) {
        this.yawCorrection = 0.0F;
    }

    @EventHandler(
        priority = -500
    )
    public void onMoveInput(EventMoveInput event) {
        if (mc.player != null && this.global.getValue() && RotationComponent.isRotating()) {
            this.apply(event, mc.player.getYaw(), mc.gameRenderer.getCamera().getYaw());
        }
    }

    public void apply(EventMoveInput event, float f, float f2) {
        if (!event.isFixed() && mc.player != null) {
            event.setFixed(true);
            float forward = event.getForward();
            float strafe = event.getStrafe();
            if (forward == 0.0F && strafe == 0.0F) {
                this.yawCorrection = 0.0F;
            } else if (!mc.player.isGliding() && !(Math.abs(MathHelper.wrapDegrees(f - f2)) < 2.0F)) {
                boolean flag = this.mode.is("Strict");
                float f3 = MathHelper.wrapDegrees(
                    (float)Math.toDegrees(CombatUtil.direction(f2, forward, strafe)) + (flag ? 0.0F : this.yawCorrection)
                );
                boolean flag2 = this.keepSprint.getValue() && forward > 0.0F && (mc.player.isSprinting() || mc.options.sprintKey.isPressed());
                float forward2 = 0.0F;
                float strafe2 = 0.0F;
                float maxValue = Float.MAX_VALUE;
                float f6 = 0.0F;
                float f7 = 0.0F;
                float maxValue2 = Float.MAX_VALUE;

                for (float f8 = -1.0F; f8 <= 1.0F; f8++) {
                    for (float f9 = -1.0F; f9 <= 1.0F; f9++) {
                        if (f8 != 0.0F || f9 != 0.0F) {
                            float degrees = (float)Math.toDegrees(CombatUtil.direction(f, f8, f9));
                            float f10 = Math.abs(MathHelper.wrapDegrees(f3 - degrees));
                            if (f10 < maxValue) {
                                maxValue = f10;
                                forward2 = f8;
                                strafe2 = f9;
                            }

                            if (f8 > 0.0F && f10 < maxValue2) {
                                maxValue2 = f10;
                                f6 = f8;
                                f7 = f9;
                            }
                        }
                    }
                }

                if (flag2 && forward2 <= 0.0F && maxValue2 <= MAX_SPRINT_ANGLE) {
                    forward2 = f6;
                    strafe2 = f7;
                }

                float degrees2 = (float)Math.toDegrees(CombatUtil.direction(f, forward2, strafe2));
                this.yawCorrection = flag ? 0.0F : MathHelper.clamp(MathHelper.wrapDegrees(f3 - degrees2), -30.0F, MAX_YAW_CORRECTION);
                event.setForward(forward2);
                event.setStrafe(strafe2);
            } else {
                this.yawCorrection = 0.0F;
            }
        }
    }
}
