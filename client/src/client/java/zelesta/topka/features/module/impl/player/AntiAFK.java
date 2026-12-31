package zelesta.topka.features.module.impl.player;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.gui.screen.ChatScreen;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.util.Hand;
import net.minecraft.util.math.MathHelper;
import zelesta.topka.features.module.api.Category;
import zelesta.topka.features.module.api.Module;
import zelesta.topka.features.module.api.ModuleInfo;
import zelesta.topka.features.module.api.settings.impl.BooleanSetting;
import zelesta.topka.features.module.api.settings.impl.MultiBooleanSetting;
import zelesta.topka.features.module.api.settings.impl.SliderSetting;
import zelesta.topka.other.manager.event_impl.EventUpdate;
import zelesta.topka.other.manager.event_impl.InputEvent;
import zelesta.topka.other.manager.event_impl.WorldLoadEvent;
import zelesta.topka.other.manager.events.orbit.EventHandler;
import zelesta.topka.other.utils.other.Instance;

@ModuleInfo(
    name = "Anti AFK",
    category = Category.PLAYER,
    desc = "Acts like a player while you are idle"
)
@Environment(EnvType.CLIENT)
public class AntiAFK extends Module {
    private static final int WALK_LEG_TICKS = 6;
    private static final int TAP_ACTION_TICKS = 2;
    private static final int TURN_TICKS = 10;
    private final MultiBooleanSetting walk = new MultiBooleanSetting(
        this,
        "Actions",
        new BooleanSetting("Jump", true),
        new BooleanSetting("Sneak", true),
        new BooleanSetting("Turn", true),
        new BooleanSetting("Swing", true),
        new BooleanSetting("Walk", false)
    );
    private final SliderSetting idleSeconds = new SliderSetting(this, "Idle seconds", 30.0F, 5.0F, 300.0F, 5.0F);
    private final SliderSetting intervalSeconds = new SliderSetting(this, "Interval seconds", 10.0F, 2.0F, 60.0F, 1.0F);
    private Type type;
    private int actionTicks;
    private int actionDurationTicks;
    private int idleTicks;
    private int cooldownTicks;
    private float yawStep;
    private float yaw;
    private float pitch;
    private int selectedSlot;

    public static AntiAFK get() {
        return Instance.get(AntiAFK.class);
    }

    @EventHandler
    public void onUpdate(EventUpdate event) {
        if (mc.player != null && mc.world != null && mc.player.isAlive()) {
            if (this.isUserActive()) {
                this.resetState();
            } else if (++this.idleTicks >= this.idleSeconds.getValue() * 20.0F) {
                this.tickAction();
            }

            this.rememberView();
        } else {
            this.resetState();
        }
    }

    @EventHandler
    public void onInput(InputEvent event) {
        if (mc.player != null && this.type != null) {
            if (this.isAnyControlPressed()) {
                this.resetState();
            } else {
                switch (this.type) {
                    case JUMP:
                        event.setJumping(this.actionTicks == 0);
                        break;
                    case SNEAK:
                        event.setSneaking(true);
                    case TURN:
                    case SWING:
                    default:
                        break;
                    case WALK:
                        event.setSneaking(true);
                        boolean forward = this.actionTicks < WALK_LEG_TICKS;
                        boolean backward = this.actionTicks >= 8 && this.actionTicks < 14;
                        event.setDirectional(forward, backward, false, false);
                }
            }
        }
    }

    @EventHandler
    public void onWorldLoad(WorldLoadEvent event) {
        this.resetState();
    }

    @Override
    public void onEnable() {
        this.resetState();
        this.rememberView();
    }

    @Override
    public void onDisable() {
        this.resetState();
    }

    private void tickAction() {
        if (this.type != null) {
            this.actionTicks++;
            if (this.actionTicks >= this.actionDurationTicks) {
                this.type = null;
                this.cooldownTicks = this.randomCooldownTicks();
                return;
            }
        } else {
            if (this.cooldownTicks > 0) {
                this.cooldownTicks--;
                return;
            }

            this.startRandomAction();
            if (this.type == null) {
                return;
            }
        }

        if (this.type == Type.TURN) {
            mc.player.setYaw(mc.player.getYaw() + this.yawStep);
        } else if (this.type == Type.SWING && this.actionTicks == 0) {
            mc.player.swingHand(Hand.MAIN_HAND);
        }
    }

    private void startRandomAction() {
        List<Type> types = new ArrayList<>();
        boolean flag = mc.player.isOnGround() && !mc.player.hasVehicle() && !mc.player.isTouchingWater() && !mc.player.isClimbing();
        if (this.walk.getValue("Jump") && flag) {
            types.add(Type.JUMP);
        }

        if (this.walk.getValue("Sneak") && flag) {
            types.add(Type.SNEAK);
        }

        if (this.walk.getValue("Turn")) {
            types.add(Type.TURN);
        }

        if (this.walk.getValue("Swing")) {
            types.add(Type.SWING);
        }

        if (this.walk.getValue("Walk") && flag) {
            types.add(Type.WALK);
        }

        if (!types.isEmpty()) {
            ThreadLocalRandom current = ThreadLocalRandom.current();
            this.type = types.get(current.nextInt(types.size()));
            this.actionTicks = 0;

            this.actionDurationTicks = switch (this.type) {
                case JUMP, SWING -> 2;
                case SNEAK -> current.nextInt(5, 21);
                case TURN -> TURN_TICKS;
                case WALK -> 18;
            };
            if (this.type == Type.TURN) {
                this.yawStep = (float)(current.nextDouble(15.0, 60.0) * (current.nextBoolean() ? 1.0 : -1.0)) / 10.0F;
            }
        }
    }

    private int randomCooldownTicks() {
        int i = (int)(this.intervalSeconds.getValue() * 20.0F);
        return ThreadLocalRandom.current().nextInt(i / 2, i * 3 / 2 + 1);
    }

    private boolean isUserActive() {
        return !(mc.currentScreen instanceof ChatScreen) && !(mc.currentScreen instanceof HandledScreen)
            ? this.isAnyControlPressed()
                || Math.abs(MathHelper.wrapDegrees(mc.player.getYaw() - this.yaw)) > 0.01F
                || Math.abs(mc.player.getPitch() - this.pitch) > 0.01F
                || mc.player.getInventory().getSelectedSlot() != this.selectedSlot
            : true;
    }

    private boolean isAnyControlPressed() {
        KeyBinding[] keyBindings = new KeyBinding[]{
            mc.options.forwardKey,
            mc.options.backKey,
            mc.options.leftKey,
            mc.options.rightKey,
            mc.options.jumpKey,
            mc.options.sneakKey,
            mc.options.attackKey,
            mc.options.useKey
        };

        for (KeyBinding keyBinding : keyBindings) {
            if (keyBinding.isPressed()) {
                return true;
            }
        }

        return false;
    }

    private void rememberView() {
        if (mc.player != null) {
            this.yaw = mc.player.getYaw();
            this.pitch = mc.player.getPitch();
            this.selectedSlot = mc.player.getInventory().getSelectedSlot();
        }
    }

    private void resetState() {
        this.type = null;
        this.actionTicks = 0;
        this.idleTicks = 0;
        this.cooldownTicks = 0;
    }

    @Environment(EnvType.CLIENT)
    private static enum Type {
        JUMP,
        SNEAK,
        TURN,
        SWING,
        WALK;
    }
}
