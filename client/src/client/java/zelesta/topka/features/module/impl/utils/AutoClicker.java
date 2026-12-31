package zelesta.topka.features.module.impl.utils;

import java.util.concurrent.ThreadLocalRandom;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.util.InputUtil;
import net.minecraft.util.hit.HitResult.Type;
import org.lwjgl.glfw.GLFW;
import zelesta.topka.features.module.api.Category;
import zelesta.topka.features.module.api.Module;
import zelesta.topka.features.module.api.ModuleInfo;
import zelesta.topka.features.module.api.settings.impl.BindSetting;
import zelesta.topka.features.module.api.settings.impl.BooleanSetting;
import zelesta.topka.features.module.api.settings.impl.ModeSetting;
import zelesta.topka.features.module.api.settings.impl.SliderSetting;
import zelesta.topka.inject.MinecraftClientAccessor;
import zelesta.topka.other.manager.event_impl.EventUpdate;
import zelesta.topka.other.manager.events.orbit.EventHandler;
import zelesta.topka.other.utils.other.Instance;

@ModuleInfo(
    name = "AutoClicker",
    desc = "Auto LMB/RMB clicker",
    category = Category.OTHER
)
@Environment(EnvType.CLIENT)
public class AutoClicker extends Module {
    private static final int MAX_CLICKS_PER_TICK = 3;
    private static final long MAX_LAG_NANOS = 250000000L;
    private final ModeSetting button = new ModeSetting(this, "Button", "Left", "Right", "Both");
    private final ModeSetting activation = new ModeSetting(this, "Activation", "Hold mouse", "Always", "Hold bind");
    private final BindSetting leftClickBind = new BindSetting(this, "Left click bind", -1, true)
        .setVisible(() -> this.activation.is("Hold bind") && !this.button.is("Right"));
    private final BindSetting rightClickBind = new BindSetting(this, "Right click bind", -1, true)
        .setVisible(() -> this.activation.is("Hold bind") && !this.button.is("Left"));
    private final SliderSetting leftCps = new SliderSetting(this, "Left CPS", 10.0F, 1.0F, 25.0F, 0.5F)
        .setVisible(() -> !this.button.is("Right"));
    private final SliderSetting rightCps = new SliderSetting(this, "Right CPS", 10.0F, 1.0F, 25.0F, 0.5F)
        .setVisible(() -> !this.button.is("Left"));
    private final SliderSetting randomize = new SliderSetting(this, "Randomize %", 15.0F, 0.0F, 50.0F, 1.0F);
    private final BooleanSetting onlyCharged = new BooleanSetting(this, "Only charged", false).setVisible(() -> !this.button.is("Right"));
    private final BooleanSetting breakBlocks = new BooleanSetting(this, "Break blocks", true).setVisible(() -> !this.button.is("Right"));
    private long nextLeftClickAt;
    private long nextRightClickAt;

    public static AutoClicker get() {
        return Instance.get(AutoClicker.class);
    }

    @Override
    public void onDisable() {
        this.nextLeftClickAt = 0L;
        this.nextRightClickAt = 0L;
        super.onDisable();
    }

    @EventHandler
    public void onUpdate(EventUpdate event) {
        if (mc.player != null && mc.world != null && mc.currentScreen == null) {
            long nanoTime = System.nanoTime();
            MinecraftClientAccessor mc2 = (MinecraftClientAccessor)mc;
            if (!this.button.is("Right") && this.isLeftActive()) {
                this.nextLeftClickAt = catchUp(this.nextLeftClickAt, nanoTime);

                for (int i = 0;
                    nanoTime >= this.nextLeftClickAt && i < 3 && (!this.onlyCharged.getValue() || !(mc.player.getAttackCooldownProgress(0.0F) < 0.9F));
                    i++
                ) {
                    mc2.zelesta$doAttack();
                    this.nextLeftClickAt = this.nextLeftClickAt + this.clickIntervalNanos(this.leftCps.getValue());
                }
            } else {
                this.nextLeftClickAt = 0L;
            }

            if (!this.button.is("Left") && this.isRightActive()) {
                this.nextRightClickAt = catchUp(this.nextRightClickAt, nanoTime);

                for (int j = 0; nanoTime >= this.nextRightClickAt && j < 3; j++) {
                    mc2.zelesta$doItemUse();
                    this.nextRightClickAt = this.nextRightClickAt + this.clickIntervalNanos(this.rightCps.getValue());
                }
            } else {
                this.nextRightClickAt = 0L;
            }
        } else {
            this.nextLeftClickAt = 0L;
            this.nextRightClickAt = 0L;
        }
    }

    private boolean isLeftActive() {
        boolean flag2 = switch (this.activation.getValue()) {
            case "Hold bind" -> this.isBindDown(this.leftClickBind.get());
            case "Always" -> true;
            default -> mc.options.attackKey.isPressed();
        };
        return !flag2 ? false : !this.breakBlocks.getValue() || mc.crosshairTarget == null || mc.crosshairTarget.getType() != Type.BLOCK;
    }

    private boolean isRightActive() {
        return switch (this.activation.getValue()) {
            case "Hold bind" -> this.isBindDown(this.rightClickBind.get());
            case "Always" -> true;
            default -> mc.options.useKey.isPressed();
        };
    }

    private boolean isBindDown(int code) {
        if (code == -1) {
            return false;
        } else {
            return code >= 0 && code <= 7
                ? GLFW.glfwGetMouseButton(mc.getWindow().getHandle(), code) == 1
                : InputUtil.isKeyPressed(mc.getWindow(), code);
        }
    }

    private static long catchUp(long l, long l2) {
        return l != 0L && l2 - l <= MAX_LAG_NANOS ? l : l2;
    }

    private long clickIntervalNanos(float f) {
        double d = 1.0E9 / Math.max(1.0F, f);
        double d2 = this.randomize.getValue().floatValue() / 100.0;
        double d3 = d2 <= 0.0 ? 1.0 : 1.0 + ThreadLocalRandom.current().nextDouble(-d2, d2);
        return (long)(d * d3);
    }
}
