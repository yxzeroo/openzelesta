package zelesta.topka.features.module.impl.movement;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.network.packet.s2c.play.PlayerPositionLookS2CPacket;
import net.minecraft.util.math.MathHelper;
import zelesta.topka.features.module.api.Category;
import zelesta.topka.features.module.api.Module;
import zelesta.topka.features.module.api.ModuleInfo;
import zelesta.topka.features.module.api.settings.impl.BooleanSetting;
import zelesta.topka.features.module.api.settings.impl.ModeSetting;
import zelesta.topka.features.module.api.settings.impl.SliderSetting;
import zelesta.topka.other.manager.event_impl.EventPacket;
import zelesta.topka.other.manager.event_impl.EventTick;
import zelesta.topka.other.manager.events.orbit.EventHandler;
import zelesta.topka.other.utils.other.Instance;
import zelesta.topka.other.utils.player.MoveUtil;
import zelesta.topka.other.utils.player.TimerSpeed;

@ModuleInfo(
    name = "Timer",
    category = Category.MOVEMENT,
    desc = "Manipulates game tick speed"
)
@Environment(EnvType.CLIENT)
public class Timer extends Module {
    private final ModeSetting mode = new ModeSetting(this, "Mode", "Normal", "Smart", "Matrix");
    private final SliderSetting speed = new SliderSetting(this, "Speed", 1.5F, 0.1F, 5.0F, 0.1F).setVisible(() -> !this.mode.is("Matrix"));
    private final BooleanSetting smart = new BooleanSetting(this, "Smart", true).setVisible(() -> this.mode.is("Smart"));
    private final ModeSetting onFlag = new ModeSetting(this, "On flag", "Reset", "Disable", "None")
        .setVisible(() -> this.mode.is("Matrix"));
    private long lastResetMillis = 0L;
    private long enabledAtMillis = System.currentTimeMillis();
    private float matrixCharge = 0.0F;

    public static Timer get() {
        return Instance.get(Timer.class);
    }

    @Override
    public void onEnable() {
        super.onEnable();
        this.lastResetMillis = 0L;
        this.enabledAtMillis = System.currentTimeMillis();
        if (this.mode.is("Normal")) {
            TimerSpeed.setSpeed(this.speed.getValue());
        }
    }

    @Override
    public void onDisable() {
        super.onDisable();
        this.lastResetMillis = 0L;
        TimerSpeed.resetSpeed();
    }

    @EventHandler
    public void onTick(EventTick event) {
        if (mc.player != null && mc.world != null) {
            if (this.mode.is("Normal")) {
                TimerSpeed.setSpeed(this.speed.getValue());
            } else if (this.mode.is("Smart")) {
                float speed = this.speed.getValue();
                if (this.smart.getValue()) {
                    float f2 = Math.min(speed, 25.0F / Math.max(mc.player.age % 20, 1) * 20.0F);
                    speed = Math.max(0.5F, Math.min(f2, speed));
                }

                TimerSpeed.setSpeed(speed);
            } else if (this.mode.is("Matrix")) {
                this.tickMatrix();
            }
        }
    }

    private void tickMatrix() {
        if (MoveUtil.isMoving() && this.matrixCharge > 0.0F) {
            float f = MathHelper.clamp(0.1F * this.speed.getValue() - 0.1F, 0.0F, 1.0F);
            this.matrixCharge = MathHelper.clamp(this.matrixCharge - f, 0.0F, 1.0F);
            if (this.matrixCharge <= 0.0F) {
                TimerSpeed.resetSpeed();
                this.setEnabled(false);
                return;
            }

            TimerSpeed.setSpeed(Math.max(this.speed.getValue(), 1.0F));
        } else {
            TimerSpeed.resetSpeed();
            if (!MoveUtil.isMoving()) {
                this.matrixCharge = MathHelper.clamp(this.matrixCharge + 0.025F, 0.0F, 1.0F);
            }
        }
    }

    @EventHandler
    public void onPacket(EventPacket event) {
        if (this.mode.is("Matrix") && mc.player != null) {
            if (event.getPacket() instanceof PlayerPositionLookS2CPacket) {
                switch (this.onFlag.getValue()) {
                    case "Disable" -> this.setEnabled(false);
                    case "Reset" -> this.matrixCharge = 0.0F;
                }
            }
        }
    }
}
