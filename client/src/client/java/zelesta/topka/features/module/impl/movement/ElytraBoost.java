package zelesta.topka.features.module.impl.movement;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.network.ClientPlayNetworkHandler;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Items;
import net.minecraft.network.packet.c2s.play.ClientCommandC2SPacket;
import net.minecraft.network.packet.c2s.play.ClientCommandC2SPacket.Mode;
import net.minecraft.network.packet.c2s.play.PlayerInteractItemC2SPacket;
import net.minecraft.network.packet.c2s.play.PlayerMoveC2SPacket.PositionAndOnGround;
import net.minecraft.network.packet.c2s.play.UpdateSelectedSlotC2SPacket;
import net.minecraft.network.packet.s2c.play.PlayerPositionLookS2CPacket;
import net.minecraft.screen.slot.Slot;
import net.minecraft.util.Hand;
import net.minecraft.util.PlayerInput;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec2f;
import net.minecraft.util.math.Vec3d;
import zelesta.engine.PreLaunch;
import zelesta.topka.features.module.api.Category;
import zelesta.topka.features.module.api.Module;
import zelesta.topka.features.module.api.ModuleInfo;
import zelesta.topka.features.module.api.settings.impl.BooleanSetting;
import zelesta.topka.features.module.api.settings.impl.ModeSetting;
import zelesta.topka.features.module.api.settings.impl.SliderSetting;
import zelesta.topka.features.module.impl.combat.AttackAura;
import zelesta.topka.other.manager.event_impl.AttackEvent;
import zelesta.topka.other.manager.event_impl.EventMoveInput;
import zelesta.topka.other.manager.event_impl.EventPacket;
import zelesta.topka.other.manager.event_impl.EventTick;
import zelesta.topka.other.manager.event_impl.MotionEvent;
import zelesta.topka.other.manager.event_impl.WorldLoadEvent;
import zelesta.topka.other.manager.events.orbit.EventHandler;
import zelesta.topka.other.utils.math.InvUtil;
import zelesta.topka.other.utils.math.StopWatchShadow;
import zelesta.topka.other.utils.other.Instance;
import zelesta.topka.other.utils.player.ElytraGlidePredictor;
import zelesta.topka.other.utils.player.MoveUtil;
import zelesta.topka.other.utils.player.TimerSpeed;

@ModuleInfo(
    name = "Elytra Boost",
    category = Category.MOVEMENT,
    desc = "Elytra speed booster"
)
@Environment(EnvType.CLIENT)
public class ElytraBoost extends Module {
    private static volatile boolean nativeModuleGate = false;

    static {
        PreLaunch.confirmNativeTrust(ElytraBoost.class);
    }

    private static final int[] DIAGONAL_YAWS = new int[]{-45, 45, 135, -135};
    private static final int[] DIAGONAL_PITCHES = new int[]{-45, 45};
    public final SliderSetting boost = new SliderSetting(this, "Firework thrust", 2.0F, 1.0F, 5.0F, 0.1F);
    public final ModeSetting mode = new ModeSetting(
        this, "Mode", "Firework", "Boost", "Packet", "HolyWorld", "ReallyWorld", "Grim", "Spooky", "Bravo", "Custom"
    );
    private final ModeSetting speedMode = new ModeSetting(this, "Speed mode", "Off", "Multiplier", "Capped")
        .setVisible(() -> this.mode.is("Firework"));
    private final SliderSetting multiplier = new SliderSetting(this, "Multiplier", 1.5F, 1.0F, 5.0F, 0.05F)
        .setVisible(() -> this.mode.is("Firework") && !this.speedMode.is("Off"));
    private final BooleanSetting speedLimit = new BooleanSetting(this, "Speed limit", true).setVisible(() -> this.mode.is("Boost"));
    private final SliderSetting maxSpeed = new SliderSetting(this, "Max speed", 5.0F, 0.1F, 20.0F, 0.1F)
        .setVisible(
            () -> this.mode.is("Firework") && (this.speedMode.is("Capped") || this.speedMode.is("Multiplier"))
                || this.mode.is("Boost") && this.speedLimit.getValue()
        );
    private final SliderSetting fireworkDelay = new SliderSetting(this, "Firework delay", 500.0F, 100.0F, 2000.0F, 50.0F)
        .setVisible(() -> this.mode.is("Firework"));
    private final BooleanSetting doubleTap = new BooleanSetting(this, "Double tap", false).setVisible(() -> this.mode.is("Firework"));
    private final BooleanSetting autoDisable = new BooleanSetting(this, "Auto disable", true);
    private final SliderSetting disableAfter = new SliderSetting(this, "Disable after", 5.0F, 1.0F, 30.0F, 1.0F)
        .setVisible(this.autoDisable::getValue);
    private final SliderSetting xzSpeed = new SliderSetting(this, "XZ speed", 1.55F, 0.1F, 10.0F, 0.05F)
        .setVisible(() -> this.mode.is("Firework") || this.mode.is("Boost") || this.mode.is("Packet") || this.mode.is("Custom"));
    private final SliderSetting ySpeed = new SliderSetting(this, "Y speed", 0.47F, 0.0F, 2.0F, 0.01F)
        .setVisible(() -> this.mode.is("Firework") || this.mode.is("Boost") || this.mode.is("Custom"));
    private final SliderSetting factor = new SliderSetting(this, "Factor", 1.5F, 0.1F, 50.0F, 0.1F).setVisible(() -> this.mode.is("Boost"));
    private final SliderSetting upSpeed = new SliderSetting(this, "Up speed", 1.0F, 0.01F, 5.0F, 0.01F)
        .setVisible(() -> this.mode.is("Boost"));
    private final SliderSetting glide = new SliderSetting(this, "Glide", 1.0F, 0.0F, 2.0F, 0.05F).setVisible(() -> this.mode.is("Boost"));
    private final SliderSetting redeployInterval = new SliderSetting(this, "Redeploy interval", 1.0F, 0.1F, 5.0F, 0.1F)
        .setVisible(() -> this.mode.is("Boost"));
    private final SliderSetting packetSpeed = new SliderSetting(this, "Packet speed", 1.0F, 0.0F, 10.0F, 0.05F)
        .setVisible(() -> this.mode.is("Packet"));
    private final BooleanSetting verticalControl = new BooleanSetting(this, "Vertical control", true)
        .setVisible(() -> this.mode.is("Packet"));
    private final BooleanSetting perAngleSpeed = new BooleanSetting(this, "Per angle speed", false)
        .setVisible(() -> this.mode.is("Custom"));
    private final SliderSetting yaw05 = new SliderSetting(this, "Yaw 0-5°", 1.6F, 1.0F, 3.0F, 0.01F)
        .setVisible(() -> this.mode.is("Custom") && this.perAngleSpeed.getValue());
    private final SliderSetting yaw510 = new SliderSetting(this, "Yaw 5-10°", 1.62F, 1.0F, 3.0F, 0.01F)
        .setVisible(() -> this.mode.is("Custom") && this.perAngleSpeed.getValue());
    private final SliderSetting yaw1015 = new SliderSetting(this, "Yaw 10-15°", 1.65F, 1.0F, 3.0F, 0.01F)
        .setVisible(() -> this.mode.is("Custom") && this.perAngleSpeed.getValue());
    private final SliderSetting yaw1520 = new SliderSetting(this, "Yaw 15-20°", 1.68F, 1.0F, 3.0F, 0.01F)
        .setVisible(() -> this.mode.is("Custom") && this.perAngleSpeed.getValue());
    private final SliderSetting yaw2025 = new SliderSetting(this, "Yaw 20-25°", 1.74F, 1.0F, 3.0F, 0.01F)
        .setVisible(() -> this.mode.is("Custom") && this.perAngleSpeed.getValue());
    private final SliderSetting yaw2530 = new SliderSetting(this, "Yaw 25-30°", 1.8F, 1.0F, 3.0F, 0.01F)
        .setVisible(() -> this.mode.is("Custom") && this.perAngleSpeed.getValue());
    private final SliderSetting yaw3035 = new SliderSetting(this, "Yaw 30-35°", 1.8F, 1.0F, 3.0F, 0.01F)
        .setVisible(() -> this.mode.is("Custom") && this.perAngleSpeed.getValue());
    private final SliderSetting yaw3540 = new SliderSetting(this, "Yaw 35-40°", 1.8F, 1.0F, 3.0F, 0.01F)
        .setVisible(() -> this.mode.is("Custom") && this.perAngleSpeed.getValue());
    private final SliderSetting yaw4045 = new SliderSetting(this, "Yaw 40-45°", 1.82F, 1.0F, 3.0F, 0.01F)
        .setVisible(() -> this.mode.is("Custom") && this.perAngleSpeed.getValue());
    private final SliderSetting pitch05 = new SliderSetting(this, "Pitch 0-5°", 1.59F, 1.0F, 3.0F, 0.01F)
        .setVisible(() -> this.mode.is("Custom") && this.perAngleSpeed.getValue());
    private final SliderSetting pitch510 = new SliderSetting(this, "Pitch 5-10°", 1.6F, 1.0F, 3.0F, 0.01F)
        .setVisible(() -> this.mode.is("Custom") && this.perAngleSpeed.getValue());
    private final SliderSetting pitch1015 = new SliderSetting(this, "Pitch 10-15°", 1.61F, 1.0F, 3.0F, 0.01F)
        .setVisible(() -> this.mode.is("Custom") && this.perAngleSpeed.getValue());
    private final SliderSetting pitch1520 = new SliderSetting(this, "Pitch 15-20°", 1.62F, 1.0F, 3.0F, 0.01F)
        .setVisible(() -> this.mode.is("Custom") && this.perAngleSpeed.getValue());
    private final SliderSetting pitch2025 = new SliderSetting(this, "Pitch 20-25°", 1.68F, 1.0F, 3.0F, 0.01F)
        .setVisible(() -> this.mode.is("Custom") && this.perAngleSpeed.getValue());
    private final SliderSetting pitch2530 = new SliderSetting(this, "Pitch 25-30°", 1.74F, 1.0F, 3.0F, 0.01F)
        .setVisible(() -> this.mode.is("Custom") && this.perAngleSpeed.getValue());
    private final SliderSetting pitch3035 = new SliderSetting(this, "Pitch 30-35°", 1.95F, 1.0F, 3.0F, 0.01F)
        .setVisible(() -> this.mode.is("Custom") && this.perAngleSpeed.getValue());
    private final SliderSetting pitch3540 = new SliderSetting(this, "Pitch 35-40°", 2.0F, 1.0F, 3.0F, 0.01F)
        .setVisible(() -> this.mode.is("Custom") && this.perAngleSpeed.getValue());
    private final SliderSetting pitch4045 = new SliderSetting(this, "Pitch 40-45°", 2.2F, 1.0F, 3.0F, 0.01F)
        .setVisible(() -> this.mode.is("Custom") && this.perAngleSpeed.getValue());
    private final SliderSetting[] horizontalSpeedSettings = new SliderSetting[]{
        this.yaw05, this.yaw510, this.yaw1015, this.yaw1520, this.yaw2025, this.yaw2530, this.yaw3035, this.yaw3540, this.yaw4045
    };
    private final SliderSetting[] verticalSpeedSettings = new SliderSetting[]{
        this.pitch05,
        this.pitch510,
        this.pitch1015,
        this.pitch1520,
        this.pitch2025,
        this.pitch2530,
        this.pitch3035,
        this.pitch3540,
        this.pitch4045
    };
    private final ElytraGlidePredictor elytraGlidePredictor = new ElytraGlidePredictor();
    private final StopWatchShadow stopWatchShadow = new StopWatchShadow();
    private final StopWatchShadow disableTimer = new StopWatchShadow();
    private int reallyWorldTicks;
    private int launchTicks;
    private float boostAmount;
    private long lastFireworkMillis;

    public static ElytraBoost get() {
        return Instance.get(ElytraBoost.class);
    }

    @Override
    public void onEnable() {
        super.onEnable();
        this.stopWatchShadow.reset();
        this.disableTimer.reset();
        this.elytraGlidePredictor.reset();
        this.reallyWorldTicks = 0;
        this.launchTicks = 0;
        this.boostAmount = 0.0F;
        this.lastFireworkMillis = 0L;
    }

    @Override
    public void onDisable() {
        super.onDisable();
        this.elytraGlidePredictor.reset();
        TimerSpeed.resetSpeed();
        this.reallyWorldTicks = 0;
        this.launchTicks = 0;
        this.boostAmount = 0.0F;
        this.lastFireworkMillis = 0L;
    }

    @EventHandler
    public void onWorldLoad(WorldLoadEvent event) {
        this.elytraGlidePredictor.reset();
        TimerSpeed.resetSpeed();
        this.reallyWorldTicks = 0;
        this.launchTicks = 0;
        this.boostAmount = 0.0F;
        this.lastFireworkMillis = 0L;
    }

    @EventHandler
    public void onAttack(AttackEvent event) {
        if (this.autoDisable.getValue() && event.getTarget() instanceof PlayerEntity) {
            this.setEnabled(false);
        }
    }

    @EventHandler
    public void onMoveInput(EventMoveInput event) {
        if (this.mode.is("HolyWorld") && mc.player != null && this.elytraGlidePredictor.isActive()) {
            PlayerInput input = event.getInput();
            if (this.elytraGlidePredictor.shouldJump() && !input.jump()) {
                event.setInput(new PlayerInput(input.forward(), input.backward(), input.left(), input.right(), true, input.sneak(), input.sprint()));
            }

            if (this.elytraGlidePredictor.shouldSprint() && !input.sprint()) {
                PlayerInput input2 = event.getInput();
                event.setInput(new PlayerInput(input2.forward(), input2.backward(), input2.left(), input2.right(), input2.jump(), input2.sneak(), true));
            }
        }
    }

    @EventHandler
    public void onPacket(EventPacket event) {
        if (mc.player != null && !event.isSend() && event.getPacket() instanceof PlayerPositionLookS2CPacket) {
            if (this.mode.is("ReallyWorld")) {
                int reallyWorldTicks = this.reallyWorldTicks;
                if (((reallyWorldTicks & -2147483647) < 0 ? ((reallyWorldTicks & -2147483647) - 1 | -2) + 1 : reallyWorldTicks & -2147483647) == 1) {
                    this.reallyWorldTicks++;
                }

                TimerSpeed.resetSpeed();
            } else if (this.mode.is("Firework") || this.mode.is("Boost")) {
                this.boostAmount = 0.0F;
            }
        }
    }

    @EventHandler
    public void onMotion(MotionEvent event) {
        if (this.mode.is("Packet") && mc.player != null && mc.player.isGliding()) {
            event.cancel();
        }
    }

    @EventHandler
    public void onTick(EventTick event) {
        if (!nativeModuleGate || mc.player == null || mc.world == null) {
            return;
        }

        switch (this.mode.getValue()) {
            case "HolyWorld" -> this.tickHolyWorld();
            case "ReallyWorld" -> this.tickReallyWorld();
            case "Grim" -> this.tickGrim();
            case "Spooky" -> this.tickSpooky();
            case "Boost" -> this.tickBoost();
            case "Packet" -> this.tickPacket();
            case "Bravo", "Custom" -> this.tickCustom();
            default -> this.tickFireworkBoost();
        }
    }

    public Vec3d getFireworkBoost(Vec3d vec) {
        if (!this.isEnabled()) {
            return vec;
        }

        if (mc.player == null) {
            return vec;
        }

        float yaw = mc.player.getYaw();
        float pitch = mc.player.getPitch();
        AttackAura attackAura = AttackAura.get();
        if (attackAura != null && attackAura.isEnabled() && AttackAura.target != null) {
            yaw = attackAura.aimYaw;
            pitch = attackAura.aimPitch;
        }

        float boost = this.computeBoost(yaw, pitch);
        return new Vec3d(vec.x * boost, vec.y * boost, vec.z * boost);
    }

    public float computeBoost(float f, float f2) {
        if (f2 < -75.0F) {
            return 1.5F;
        }

        if (this.mode.is("Bravo")) {
            return 1.8F;
        }

        if (this.mode.is("ReallyWorld")) {
            return this.fireworkSpeed(f2, f, false, true);
        }

        if (!this.mode.is("Custom")) {
            return this.boost.getValue();
        }

        float pitchSpeedFor;
        float yawSpeedFor;
        if (this.perAngleSpeed.getValue()) {
            float foldAngle = this.foldAngle(MathHelper.wrapDegrees(f));
            float foldAngle2 = this.foldAngle(Math.abs(f2));
            yawSpeedFor = this.yawSpeedFor(foldAngle);
            pitchSpeedFor = this.pitchSpeedFor(foldAngle2);
        } else {
            yawSpeedFor = this.xzSpeed.getValue();
            pitchSpeedFor = this.ySpeed.getValue();
        }

        return Math.max(yawSpeedFor, pitchSpeedFor);
    }

    private float yawSpeedFor(float f) {
        int length = this.horizontalSpeedSettings.length;
        int i = (int)(f / 5.0F);
        if (i >= length) {
            i = this.horizontalSpeedSettings.length - 1;
        }

        return this.horizontalSpeedSettings[i < 0 ? 0 : i].getValue();
    }

    private float pitchSpeedFor(float f) {
        int length = this.verticalSpeedSettings.length;
        int i = (int)(f / 5.0F);
        if (i >= length) {
            i = this.verticalSpeedSettings.length - 1;
        }

        return this.verticalSpeedSettings[i < 0 ? 0 : i].getValue();
    }

    private float foldAngle(float f) {
        float f2 = Math.abs(f);
        if (f2 > 90.0F) {
            f2 = 180.0F - f2;
        }

        return f2 > 45.0F ? 90.0F - f2 : f2;
    }

    private float fireworkSpeed(float f, float f2, boolean flag, boolean flag2) {
        if (Math.abs(f) > 55.0F) {
            return 1.55F;
        }

        float f3 = this.boostForPitch(f, this.speedForYaw(f2, flag2));
        float f4 = Math.max(flag ? 1.65F : 1.6F, f3);
        return Math.min(f4, flag ? 1.9F : 2.2F);
    }

    private float speedForYaw(float f, boolean flag) {
        int i = nearestAngleIndex(f, DIAGONAL_YAWS);
        if (i == -1) {
            return 1.6F;
        }

        float f2 = Math.abs(MathHelper.wrapDegrees(f) - DIAGONAL_YAWS[i]);
        float f3 = Math.max(f2 <= 12.0F ? 2.2F - f2 / 12.0F * 0.6F : 0.0F, getVariableSpeed(f2));
        return flag ? Math.min(f3, 1.8F) : f3;
    }

    private float boostForPitch(float f, float f2) {
        int i = nearestAngleIndex(f, DIAGONAL_PITCHES);
        if (i == -1) {
            return f2;
        }

        float f3 = Math.abs(Math.abs(f) - Math.abs(DIAGONAL_PITCHES[i]));
        return f3 < 30.0F ? (1.0F - f3 / 30.0F) * 0.4F + f2 : f2;
    }

    public static float getVariableSpeed(float f) {
        return PreLaunch.invokeNativeF1(31297, f);
    }

    private static int nearestAngleIndex(float f, int[] ints) {
        int closest = -1;
        float closestDelta = Float.MAX_VALUE;

        for (int i = 0; i < ints.length; i++) {
            float delta = Math.abs(MathHelper.wrapDegrees(f) - ints[i]);
            if (delta < closestDelta) {
                closestDelta = delta;
                closest = i;
            }
        }

        return closest;
    }

    private void tickCustom() {
        if (mc.player.isGliding()) {
            this.tickFireworkBoost();
        }
    }

    private void tickFireworkBoost() {
        if (mc.player.isGliding()) {
            if (this.autoDisable.getValue() && this.disableTimer.finished(this.disableAfter.getValue().longValue() * 1000L)) {
                this.setEnabled(false);
            } else {
                if (this.speedMode.is("Multiplier")) {
                    Vec3d velocity = mc.player.getVelocity();
                    double x = velocity.x;
                    double x2 = velocity.x;
                    double z = velocity.z;
                    if (Math.sqrt(velocity.z * z + x2 * x) < this.maxSpeed.getValue().floatValue()) {
                        mc.player.setVelocity(
                            velocity.x * this.multiplier.getValue().floatValue(),
                            velocity.y,
                            velocity.z * this.multiplier.getValue().floatValue()
                        );
                    }
                } else if (this.speedMode.is("Capped")) {
                    Vec3d velocity2 = mc.player.getVelocity();
                    double x3 = velocity2.x;
                    double x4 = velocity2.x;
                    double z2 = velocity2.z;
                    double d = Math.sqrt(velocity2.z * z2 + x4 * x3);
                    if (d > this.maxSpeed.getValue().floatValue()) {
                        float maxSpeed = this.maxSpeed.getValue();
                        ClientPlayerEntity player = mc.player;
                        double x5 = velocity2.x;
                        double y = velocity2.y;
                        double z3 = velocity2.z;
                        double d2 = maxSpeed / d;
                        player.setVelocity(x5 * d2, y, z3 * d2);
                    } else if (d > 0.01) {
                        mc.player.setVelocity(
                            velocity2.x * this.multiplier.getValue().floatValue(),
                            velocity2.y,
                            velocity2.z * this.multiplier.getValue().floatValue()
                        );
                    }
                }

                if (this.stopWatchShadow.finished(this.fireworkDelay.getValue().longValue())) {
                    this.stopWatchShadow.reset();
                    if (InvUtil.getItemInHotBar(Items.FIREWORK_ROCKET) != -1 || mc.player.getOffHandStack().isOf(Items.FIREWORK_ROCKET)) {
                        this.useFirework();
                        if (this.doubleTap.getValue()) {
                            this.useFirework();
                        }
                    }
                }
            }
        } else {
            this.disableTimer.reset();
            this.stopWatchShadow.reset();
        }
    }

    private void tickHolyWorld() {
        this.elytraGlidePredictor.update(mc);
        if (this.elytraGlidePredictor.isActive() && (mc.player.isGliding() || !mc.player.isOnGround())) {
            mc.player.setPitch(this.elytraGlidePredictor.targetPitch());
        }
    }

    private void tickReallyWorld() {
        TimerSpeed.setSpeed(1.7F);
        if (this.reallyWorldTicks > 3) {
            int reallyWorldTicks = this.reallyWorldTicks;
            int i2 = (reallyWorldTicks & -2147483647) < 0 ? ((reallyWorldTicks & -2147483647) - 1 | -2) + 1 : reallyWorldTicks & -2147483647;
            double d;
            if (i2 == 0) {
                mc.player.addVelocity(0.0, 0.03, 0.0);
                d = mc.player.isOnGround() ? 0.085 : 0.03;
            } else {
                d = 0.03;
            }

            Vec3d vec3d = this.inputDirection();
            mc.player.addVelocity(vec3d.x * d, 0.0, vec3d.z * d);
        }

        int reallyWorldTicks2 = this.reallyWorldTicks;
        if (((reallyWorldTicks2 & -2147483647) < 0 ? ((reallyWorldTicks2 & -2147483647) - 1 | -2) + 1 : reallyWorldTicks2 & -2147483647) == 0 && mc.player.networkHandler != null) {
            TimerSpeed.setSpeed(0.3F);
            mc.player.networkHandler.sendPacket(new ClientCommandC2SPacket(mc.player, Mode.START_FALL_FLYING));
        }

        this.reallyWorldTicks++;
    }

    private void tickGrim() {
        boolean isOf = mc.player.getEquippedStack(EquipmentSlot.CHEST).isOf(Items.ELYTRA);
        if (MoveUtil.isMoving()) {
            mc.player.setSprinting(true);
        }

        if (!mc.player.isOnGround() && !mc.player.isGliding() && isOf && mc.player.networkHandler != null) {
            mc.player.networkHandler.sendPacket(new ClientCommandC2SPacket(mc.player, Mode.START_FALL_FLYING));
            mc.player.startGliding();
        }

        if (mc.player.isOnGround()) {
            this.launchTicks = 16;
        }

        if (MoveUtil.isMoving() && !mc.player.isOnGround() && isOf && this.launchTicks > 0) {
            mc.player.setYaw(this.inputYaw());
            mc.player.setPitch(75.0F);
        }
    }

    private void tickSpooky() {
        if (mc.player.fallDistance <= 1.0 || mc.player.isGliding() || mc.interactionManager == null || mc.player.networkHandler == null) {
            return;
        }

        for (Slot slot : mc.player.currentScreenHandler.slots) {
            if (slot.getStack().isOf(Items.ELYTRA)) {
                if (slot != null) {
                    int selectedSlot = mc.player.getInventory().getSelectedSlot();
                    int id = slot.id;
                    int selectedSlot2;
                    if (id >= 36) {
                        int id2 = slot.id;
                        if (id2 <= 44) {
                            int id3 = slot.id;
                            selectedSlot2 = id3 - 36;
                        } else {
                            selectedSlot2 = selectedSlot;
                        }
                    } else {
                        selectedSlot2 = selectedSlot;
                    }

                    mc.player.networkHandler.sendPacket(new UpdateSelectedSlotC2SPacket(selectedSlot2));
                    mc.interactionManager.interactItem(mc.player, Hand.MAIN_HAND);
                    if (mc.player.isSprinting() && MoveUtil.isMoving() && mc.player.checkGliding()) {
                        mc.player.networkHandler.sendPacket(new ClientCommandC2SPacket(mc.player, Mode.START_FALL_FLYING));
                    }

                    mc.player.networkHandler.sendPacket(new UpdateSelectedSlotC2SPacket(selectedSlot));
                }

                break;
            }
        }
    }

    private void tickBoost() {
        if (mc.player.isGliding() && this.isWearingElytra()) {
            Vec3d velocity = mc.player.getVelocity();
            double maxSpeed = Math.hypot(velocity.x, velocity.z);
            double y;
            if (mc.options.jumpKey.isPressed()) {
                y = this.upSpeed.getValue().floatValue();
            } else {
                y = mc.options.sneakKey.isPressed() ? this.glide.getValue().floatValue() * -0.08 * 10.0 : this.glide.getValue().floatValue() * -0.08;
            }

            if (MoveUtil.isMoving()) {
                maxSpeed += this.factor.getValue() / 20.0F;
            }

            if (this.speedLimit.getValue() && maxSpeed > this.maxSpeed.getValue().floatValue()) {
                maxSpeed = this.maxSpeed.getValue().floatValue();
            }

            if (MoveUtil.isMoving()) {
                double radians = Math.toRadians(mc.player.getYaw());
                mc.player.setVelocity(-Math.sin(radians) * maxSpeed, y, maxSpeed * Math.cos(radians));
            } else {
                mc.player.setVelocity(velocity.x, y, velocity.z);
            }

            mc.player.fallDistance = 0.0;
            if (y < 0.0 && mc.player.getPitch() > 0.0F && mc.player.age % Math.max(1, (int)(this.redeployInterval.getValue() * 20.0F)) == 0) {
                mc.player.networkHandler.sendPacket(new ClientCommandC2SPacket(mc.player, Mode.START_FALL_FLYING));
            }
        }
    }

    private void tickPacket() {
        if (!mc.player.isGliding() || !this.isWearingElytra()) {
            return;
        }

        double d;
        if (this.verticalControl.getValue()) {
            if (mc.options.jumpKey.isPressed()) {
                d = 0.062F;
            } else if (mc.options.sneakKey.isPressed()) {
                d = -0.062F;
            } else {
                d = 0.0;
            }
        } else {
            d = 0.0;
        }

        Vec2f movementInput = mc.player.input.getMovementInput();
        float y = movementInput.y;
        float x = movementInput.x;
        double d2 = Math.sqrt((double)x * x + (double)y * y);
        double d3;
        double d4;
        if (d2 > 1.0E-4) {
            double radians = Math.toRadians(mc.player.getYaw());
            double d5 = Math.sin(radians);
            double d6 = Math.cos(radians);
            float packetSpeed = this.packetSpeed.getValue();
            double d7 = Math.cos(radians);
            double d8 = Math.sin(radians);
            float packetSpeed2 = this.packetSpeed.getValue();
            double d9 = y / d2;
            double d10 = x / d2;
            d3 = packetSpeed * (d5 * -d9 + d10 * d6);
            d4 = packetSpeed2 * (d10 * d8 + d7 * d9);
        } else {
            d3 = 0.0;
            d4 = 0.0;
        }

        double getX = mc.player.getX();
        double getY = mc.player.getY();
        double getZ = mc.player.getZ();
        ClientPlayNetworkHandler networkHandler = mc.player.networkHandler;
        double z = d4 + getZ;
        double x2 = d3 + getX;
        double y2 = d + getY;
        networkHandler.sendPacket(new PositionAndOnGround(x2, y2, z, false, false));
        if (Math.abs(d) < 1.0E-4) {
            int age = mc.player.age;
            if (age % 40 == 0) {
                mc.player.networkHandler.sendPacket(new PositionAndOnGround(x2, y2 - 0.04, z, false, false));
            }
        }

        mc.player.setPosition(x2, y2, z);
        mc.player.setVelocity(0.0, 0.0, 0.0);
        mc.player.fallDistance = 0.0;
    }

    private boolean isWearingElytra() {
        return mc.player.getEquippedStack(EquipmentSlot.CHEST).isOf(Items.ELYTRA);
    }

    private void useFirework() {
        if (mc.player.getOffHandStack().isOf(Items.FIREWORK_ROCKET)) {
            InvUtil.sendSequencedPacket(sequence -> new PlayerInteractItemC2SPacket(Hand.OFF_HAND, sequence, mc.player.getYaw(), mc.player.getPitch()));
        } else {
            int itemInHotBar = InvUtil.getItemInHotBar(Items.FIREWORK_ROCKET);
            if (itemInHotBar == -1) {
                return;
            }

            int selectedSlot = mc.player.getInventory().getSelectedSlot();
            if (itemInHotBar != selectedSlot) {
                mc.player.networkHandler.sendPacket(new UpdateSelectedSlotC2SPacket(itemInHotBar));
            }

            InvUtil.sendSequencedPacket(sequence2 -> new PlayerInteractItemC2SPacket(Hand.MAIN_HAND, sequence2, mc.player.getYaw(), mc.player.getPitch()));
            if (itemInHotBar != selectedSlot) {
                mc.player.networkHandler.sendPacket(new UpdateSelectedSlotC2SPacket(selectedSlot));
            }
        }

        this.lastFireworkMillis = System.currentTimeMillis();
    }

    private Vec3d inputDirection() {
        Vec2f movementInput = mc.player.input.getMovementInput();
        if (movementInput.x == 0.0F && movementInput.y == 0.0F) {
            return Vec3d.ZERO;
        }

        float yaw = mc.player.getYaw();
        if (movementInput.y == 0.0F) {
            if (movementInput.x != 0.0F) {
                if (movementInput.x > 0.0F) {
                    yaw += -90.0F;
                } else {
                    yaw += 90.0F;
                }
            }
        } else {
            float x = movementInput.x;
            float f = yaw + 45.0F;
            float f2 = yaw + -45.0F;
            if (x > 0.0F) {
                yaw = movementInput.y > 0.0F ? f2 : f;
            } else if (movementInput.x < 0.0F) {
                yaw = movementInput.y > 0.0F ? f : f2;
            }

            if (movementInput.y < 0.0F) {
                yaw += 180.0F;
            }
        }

        double radians = Math.toRadians(yaw);
        return new Vec3d(-Math.sin(radians), 0.0, Math.cos(radians));
    }

    private float inputYaw() {
        Vec2f movementInput = mc.player.input.getMovementInput();
        float yaw = mc.player.getYaw();
        if (movementInput.y < 0.0F) {
            yaw += 180.0F;
        }

        float f;
        if (movementInput.y < 0.0F) {
            f = -0.5F;
        } else {
            f = movementInput.y > 0.0F ? 0.5F : 1.0F;
        }

        float x = movementInput.x;
        float f2 = f * 90.0F;
        if (x > 0.0F) {
            yaw -= f2;
        } else if (movementInput.x < 0.0F) {
            yaw += f2;
        }

        return yaw;
    }

    public static float calcBoostPitch(float f, float f2, float f3) {
        return PreLaunch.invokeNativeF3(31298, f, f2, f3);
    }

    public static float calcBoostSpeed(float f, float f2, float f3) {
        return PreLaunch.invokeNativeF3(31299, f, f2, f3);
    }

}
