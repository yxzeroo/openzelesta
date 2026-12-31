package zelesta.topka.features.module.impl.combat;

import java.util.Iterator;
import java.util.Optional;
import java.util.concurrent.ThreadLocalRandom;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.decoration.ArmorStandEntity;
import net.minecraft.entity.mob.Monster;
import net.minecraft.entity.mob.SlimeEntity;
import net.minecraft.entity.passive.AnimalEntity;
import net.minecraft.entity.passive.AxolotlEntity;
import net.minecraft.entity.passive.FishEntity;
import net.minecraft.entity.passive.GolemEntity;
import net.minecraft.entity.passive.PassiveEntity;
import net.minecraft.entity.passive.VillagerEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.AxeItem;
import net.minecraft.item.BowItem;
import net.minecraft.item.CrossbowItem;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.item.TridentItem;
import net.minecraft.network.packet.s2c.play.PlayerPositionLookS2CPacket;
import net.minecraft.registry.tag.ItemTags;
import net.minecraft.util.Hand;
import net.minecraft.util.PlayerInput;
import net.minecraft.util.hit.HitResult.Type;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;
import net.minecraft.world.RaycastContext.FluidHandling;
import net.minecraft.world.RaycastContext.ShapeType;
import zelesta.engine.Client;
import zelesta.engine.PreLaunch;
import zelesta.topka.features.cosmetic.melee.MeleeHand;
import zelesta.topka.features.cosmetic.melee.MeleeRenderer;
import zelesta.topka.features.module.api.Category;
import zelesta.topka.features.module.api.Module;
import zelesta.topka.features.module.api.ModuleInfo;
import zelesta.topka.features.module.api.settings.impl.BooleanSetting;
import zelesta.topka.features.module.api.settings.impl.ModeSetting;
import zelesta.topka.features.module.api.settings.impl.MultiBooleanSetting;
import zelesta.topka.features.module.api.settings.impl.NumberRangeSetting;
import zelesta.topka.features.module.api.settings.impl.SliderSetting;
import zelesta.topka.features.module.impl.combat.aura.AuraRotation;
import zelesta.topka.features.module.impl.combat.aura.RotationMode;
import zelesta.topka.features.module.impl.combat.aura.rotation.GrimSilentRotation;
import zelesta.topka.features.module.impl.combat.aura.rotation.HvHRotation;
import zelesta.topka.features.module.impl.movement.AutoJump;
import zelesta.topka.features.module.impl.movement.Speed;
import zelesta.topka.other.manager.event_impl.EventMoveInput;
import zelesta.topka.other.manager.event_impl.EventPacket;
import zelesta.topka.other.manager.event_impl.EventRender3D;
import zelesta.topka.other.manager.event_impl.EventTick;
import zelesta.topka.other.manager.event_impl.EventUpdate;
import zelesta.topka.other.manager.event_impl.WorldLoadEvent;
import zelesta.topka.other.manager.events.orbit.EventHandler;
import zelesta.topka.other.manager.rotation.FreeLookUtil;
import zelesta.topka.other.manager.rotation.Rotation;
import zelesta.topka.other.manager.rotation.RotationComponent;
import zelesta.topka.other.screen.ClickGuiScreen;
import zelesta.topka.other.utils.aura.CombatUtil;
import zelesta.topka.other.utils.aura.RayTraceUtil;
import zelesta.topka.other.utils.other.Instance;
import zelesta.topka.other.utils.player.MoveUtil;
import zelesta.topka.other.utils.player.TargetPlaceUtil;
import zelesta.topka.other.utils.player.TeamUtil;

@ModuleInfo(
    name = "Attack Aura",
    desc = "Auto aims and attacks",
    category = Category.COMBAT,
    key = 82
)
@Environment(EnvType.CLIENT)
public class AttackAura extends Module {
    private static volatile boolean nativeModuleGate = false;

    static {
        PreLaunch.confirmNativeTrust(AttackAura.class);
    }

    private static final float FULL_COOLDOWN_THRESHOLD = 0.95F;
    private static final float CRIT_COOLDOWN_THRESHOLD = 0.91F;
    private static final double AIM_BLEND_OFFSET = 0.6;
    private static final double AIM_BLEND_RANGE = 0.4;
    private static final double DOUBLE_1_5 = 1.5;
    private static final double MIN_YAW_UPDATE_DISTANCE = 0.2;
    private static final double DEFAULT_PRIORITY_MARGIN = 0.25;
    private static final double CROSSHAIR_PRIORITY_MARGIN = 4.0;
    private static final double STAT_PRIORITY_MARGIN = 0.5;
    private static final double DOUBLE_0_22 = 0.2;
    private static final double PREDICTION_BLEND_DISTANCE = 6.0;
    private static final int STRIKE_LOOKAHEAD_TICKS = 2;
    private static final int MAX_CRIT_FALL_TICKS = 8;
    private static final int HURT_CRIT_FALL_TICKS = 3;
    private static final int MIN_CRIT_WAIT_TICKS = 6;
    private static final int INT_22 = 2;
    private static final double GRAVITY = 0.08;
    private static final int MAX_FALL_SIMULATION_TICKS = 40;
    private static final double HEADROOM_CHECK_HEIGHT = 0.08;
    private static final double VERTICAL_DRAG = 0.98;
    private static final int ROTATION_HOLD_TICKS = 3;
    private static final double REACH_MARGIN = 0.0;
    private static final double CRIT_REACH_SLACK = 0.6;
    private static final int INT_23 = 2;
    private static final double DOUBLE_0_52 = 0.5;
    private static final int MAX_SPRINT_PAUSE_TICKS = 3;
    private static final int COMBO_RESET_TICKS = 40;
    private static final float FATIGUE_PER_HIT = 0.02F;
    private static final float MAX_FATIGUE = 0.25F;
    private final HurtTiming hurtTiming = new HurtTiming();
    private final ModeSetting clickMode = new ModeSetting(this, "Click mode", "1.9", "1.8").onAction(this::resetAttackState);
    private final NumberRangeSetting cps = new NumberRangeSetting(this, "CPS", 2.0F, 8.0F, 1.0F, 20.0F, 1.0F).setVisible(this::isLegacyCombat);
    private final BooleanSetting randomizeClicksTiming = new BooleanSetting(this, "Randomize clicks timing", false).setVisible(this::isLegacyCombat);
    public SliderSetting range = new SliderSetting(this, "Range", 3.0F, 2.5F, 6.0F, 0.05F);
    public SliderSetting aimRange = new SliderSetting(this, "Pre-aim range", 3.0F, 0.0F, 8.0F, 0.1F);
    public SliderSetting fov = new SliderSetting(this, "FOV", 180.0F, 10.0F, 180.0F, 1.0F);
    public MultiBooleanSetting targets = new MultiBooleanSetting(
        this,
        "Targets",
        new BooleanSetting("Players", true),
        new BooleanSetting("Unarmored players", true),
        new BooleanSetting("Mobs", false),
        new BooleanSetting("Friends", false)
    );
    private final BooleanSetting donTAttackTeammates = new BooleanSetting(this, "Don't attack teammates", false);
    public ModeSetting priority = new ModeSetting(this, "Target priority", "Distance", "Crosshair", "HP", "Armor");
    public ModeSetting rotation = new ModeSetting(this, "Rotation", withSelectedFirst(RotationMode.GRIM));
    public SliderSetting shardSpeed = new SliderSetting(this, "Shard speed", 1.0F, 0.1F, 3.0F, 0.05F)
        .setVisible(() -> this.rotation.is("Shard"));
    public ModeSetting movementFix = new ModeSetting(this, "Movement correction", "Focused", "Free", "Chase", "Off");
    public ModeSetting crits = new ModeSetting(this, "Criticals", "Smart", "Always", "Off").setVisible(() -> !this.isLegacyCombat());
    private final BooleanSetting groundFallback = new BooleanSetting(this, "Ground fallback", true)
        .setVisible(() -> this.crits.is("Always"));
    public BooleanSetting throughWalls = new BooleanSetting(this, "Through walls", true);
    public BooleanSetting shieldBreaker = new BooleanSetting(this, "Shield breaker", true);
    public BooleanSetting onlyWeapon = new BooleanSetting(this, "Only weapon", false);
    private final BooleanSetting changeViewOnDisable = new BooleanSetting(this, "Change view on disable", false);
    private final SliderSetting hitChance = new SliderSetting(this, "Hit chance", 100.0F, 50.0F, 100.0F, 1.0F);
    private final BooleanSetting fatigueSimulation = new BooleanSetting(this, "Fatigue simulation", false)
        .setVisible(() -> this.hitChance.getValue() < 100.0F);
    public MultiBooleanSetting pauseWhen = new MultiBooleanSetting(
        this,
        "Pause when",
        new BooleanSetting("Eating", true),
        new BooleanSetting("Blocking", true),
        new BooleanSetting("Container open", true),
        new BooleanSetting("In web", false),
        new BooleanSetting("Holding shield", false),
        new BooleanSetting("In water", false),
        new BooleanSetting("Charging bow", true),
        new BooleanSetting("Breaking block", false)
    );
    public static LivingEntity target = null;
    public static int stoptick = 0;
    public static LivingEntity lastShieldBreakTarget = null;
    public static long lastShieldBreakTime = 0L;
    public float aimYaw;
    public float aimPitch;
    public Vec3d aimEye = Vec3d.ZERO;
    public Vec3d targetMotion = Vec3d.ZERO;
    public int ticksSinceAttack;
    public int hitCount;
    private int comboHits;
    private LivingEntity currentTarget;
    private boolean pendingFlightStrike;
    private boolean flightStrikeNear;
    private Rotation flightRotation;
    private LivingEntity lastMotionTarget;
    private double motionConsistency;
    private int critWaitTicks;
    private int rotationHoldTicks;
    private static final EquipmentSlot[] EQUIPMENT_SLOTS = new EquipmentSlot[]{
        EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET
    };
    private boolean sprintPaused;
    private int sprintPauseStreak;
    private boolean paused;
    private float chaseYaw;

    private static String[] withSelectedFirst(RotationMode rotationMode) {
        String[] names = RotationMode.names();
        String name = rotationMode.getName();
        String[] strings = new String[names.length];
        strings[0] = name;
        int i = 1;

        for (String name2 : names) {
            if (!name2.equals(name)) {
                strings[i] = name2;
                i++;
            }
        }

        return strings;
    }

    public static AttackAura get() {
        return Instance.get(AttackAura.class);
    }

    @Override
    public void onEnable() {
        super.onEnable();
        this.resetState();
    }

    @Override
    public void onDisable() {
        super.onDisable();
        this.restoreView();
        this.resetState();
        RotationComponent.resetParentTimeout();
    }

    private void restoreView() {
        if (mc.player == null || FreeLookUtil.forced) {
            return;
        }

        float aimPitch;
        float aimYaw;
        if (this.changeViewOnDisable.getValue()) {
            if (target == null) {
                return;
            }

            aimYaw = this.aimYaw;
            aimPitch = this.aimPitch;
        } else {
            if (!FreeLookUtil.active) {
                return;
            }

            aimYaw = FreeLookUtil.freeYaw;
            aimPitch = FreeLookUtil.freePitch;
        }

        mc.player.setYaw(mc.player.getYaw() + MathHelper.wrapDegrees(aimYaw - mc.player.getYaw()));
        mc.player.setPitch(MathHelper.clamp(aimPitch, -90.0F, 90.0F));
        mc.player.lastYaw = mc.player.getYaw();
        mc.player.lastPitch = mc.player.getPitch();
    }

    private void resetState() {
        target = null;
        this.ticksSinceAttack = 0;
        this.hitCount = 0;
        this.lastMotionTarget = null;
        this.rotationHoldTicks = 0;
        this.chaseYaw = Float.NaN;
        this.resetAttackState();
        this.resetRotations();
    }

    private void resetAttackState() {
        this.hurtTiming.reset();
        this.currentTarget = null;
        this.pendingFlightStrike = false;
        this.flightStrikeNear = false;
        this.releaseFlightRotation();
        this.critWaitTicks = 0;
        this.sprintPaused = false;
        this.sprintPauseStreak = 0;
        this.paused = false;
    }

    private boolean isLegacyCombat() {
        return this.clickMode.is("1.8");
    }

    private void resetRotations() {
        RotationMode[] rotationModes = RotationMode.values();
        int length = rotationModes.length;

        for (int i = 0; i < length; i++) {
            rotationModes[i].getRotation().reset();
        }
    }

    @EventHandler
    public void onWorldLoad(WorldLoadEvent event) {
        this.resetState();
    }

    @EventHandler
    public void onPacket(EventPacket event) {
        if (nativeModuleGate && !event.isSend() && event.getPacket() instanceof PlayerPositionLookS2CPacket) {
            mc.execute(this::resetRotations);
        }
    }

    @EventHandler
    public void onTick(EventTick event) {
        if (!nativeModuleGate) {
            return;
        }

        this.currentTarget = null;
        this.pendingFlightStrike = false;
        this.flightStrikeNear = false;
        if (mc.player == null || mc.world == null || mc.interactionManager == null) {
            return;
        }

        this.sprintPaused = false;
        this.ticksSinceAttack++;
        if (this.rotationHoldTicks > 0) {
            this.rotationHoldTicks--;
        }

        if (stoptick <= 0) {
            if (!this.isPaused()) {
                this.paused = false;
                AuraRotation auraRotation = this.currentRotation();
                target = this.findTarget();
                if (target != null) {
                    this.trackTargetMotion();
                    if (!this.handleFlightTarget()) {
                        Vec3d vec3d = this.findAimPoint();
                        Rotation rotation = Rotation.between(this.aimEye, vec3d);
                        if (horizontalDistance(this.aimEye, vec3d) > 0.2) {
                            this.aimYaw = rotation.yaw;
                        }

                        this.aimPitch = rotation.pitch;
                        auraRotation.onRotation(this, target, vec3d, this.isAttackImminent());
                        this.rotationHoldTicks = 3;
                        boolean isLegacyCombat = this.isLegacyCombat();
                        boolean allowsAuraAttack = Speed.allowsAuraAttack(target);
                        if (this.isValidTarget(target) && this.isCooldownReady()) {
                            float f = this.attackYaw(auraRotation);
                            float f2 = this.attackPitch(auraRotation);
                            if (allowsAuraAttack && this.lookHits(f, f2) && auraRotation.canHit(this) && (isLegacyCombat || this.passesCritTiming(auraRotation))) {
                                if (!isLegacyCombat && !(auraRotation instanceof HvHRotation) && this.shouldStopSprintForCrit()) {
                                    mc.player.setSprinting(false);
                                }

                                this.queueAttack();
                                auraRotation.onAttack();
                            }
                        } else {
                            this.critWaitTicks = 0;
                            if (allowsAuraAttack
                                && !isLegacyCombat
                                && !this.requiresFullSwordCharge()
                                && auraRotation.consumeExtraAttack()
                                && this.isValidTarget(target)
                                && this.lookHits(this.attackYaw(auraRotation), this.attackPitch(auraRotation))
                            ) {
                                this.queueAttack();
                            }
                        }

                        this.sprintPaused = !isLegacyCombat
                            && !(auraRotation instanceof HvHRotation)
                            && allowsAuraAttack
                            && this.currentTarget == null
                            && this.sprintPauseStreak < 3
                            && this.shouldPauseSprint();
                        this.sprintPauseStreak = this.sprintPaused ? this.sprintPauseStreak + 1 : 0;
                        return;
                    }
                } else {
                    this.releaseFlightRotation();
                    auraRotation.onIdle(this);
                }

                return;
            }

            this.paused = true;
            target = Speed.isTPAuraEatingApple() ? this.findTarget() : null;
        } else {
            stoptick--;
            target = null;
        }

        this.releaseFlightRotation();
    }

    @EventHandler
    public void onUpdate(EventUpdate event) {
        if (!nativeModuleGate) {
            return;
        }

        LivingEntity livingEntity = this.currentTarget;
        boolean pendingFlightStrike = this.pendingFlightStrike;
        this.currentTarget = null;
        this.pendingFlightStrike = false;
        if (mc.player == null || mc.interactionManager == null) {
            return;
        }

        if (this.sprintPaused) {
            mc.player.setSprinting(false);
        }

        if (livingEntity == null
            || stoptick > 0
            || this.isPaused()
            || TargetPlaceUtil.placementRotating()
            || !livingEntity.isAlive()
            || livingEntity.isRemoved()
            || !Speed.allowsAuraAttack(livingEntity)
        ) {
            return;
        }

        if (!(pendingFlightStrike ? this.inStrikeRange(livingEntity) : this.inReach(livingEntity)) || !this.isLegacyCombat() && this.requiresFullSwordCharge() && !this.isCooldownReady()) {
            return;
        }

        if (!pendingFlightStrike) {
            AuraRotation auraRotation = this.currentRotation();
            if (!usesClientLook(auraRotation) || livingEntity == target && this.lookHits(mc.player.lastYawClient, mc.player.lastPitchClient)) {
                if (auraRotation instanceof HvHRotation) {
                    boolean canCritNow = this.canCritNow();
                    if (this.usesStrafeCriticals() && !canCritNow) {
                        return;
                    }

                    if (canCritNow && mc.player.isSprinting()) {
                        this.attackWithSprintReset(livingEntity);
                        return;
                    }
                }

                this.performAttack(livingEntity, false);
            }
        } else if (livingEntity == target && this.isFlightAttackReady() && this.isLookingAtTarget()) {
            this.performAttack(livingEntity, true);
        }
    }

    private void attackWithSprintReset(LivingEntity entity) {
        mc.player.sendSprintingPacket();
        mc.player.setSprinting(false);
        mc.player.sendSprintingPacket();
        this.performAttack(entity, false);
        mc.player.setSprinting(true);
        mc.player.sendSprintingPacket();
    }

    private boolean handleFlightTarget() {
        MaceElytraTarget maceElytraTarget = MaceElytraTarget.get();
        ElytraTarget elytraTarget = ElytraTarget.get();
        boolean steering = maceElytraTarget.steering();
        if (!steering && !elytraTarget.steering()) {
            this.releaseFlightRotation();
            return false;
        }

        Vec3d center = target.getBoundingBox().getCenter();
        Vec3d vec;
        if (steering) {
            maceElytraTarget.track(target);
            vec = center;
        } else {
            elytraTarget.track(target);
            double value2 = MathHelper.clamp((this.serverReach(target) - this.attackRange()) / PREDICTION_BLEND_DISTANCE, 0.0, 1.0);
            vec = center.add(elytraTarget.prediction(target).multiply(value2));
        }

        this.applyFlightRotation(steering ? maceElytraTarget.rotation(target, vec, this.targetMotion) : elytraTarget.rotation(vec));
        if (this.isFlightAttackReady() && this.isCooldownReady() && this.isAllowedTarget(target) && Speed.allowsAuraAttack(target) && this.inStrikeRange(target) && this.isLookingAtTarget()) {
            this.queueAttack();
            this.pendingFlightStrike = true;
        }

        this.flightStrikeNear = this.pendingFlightStrike || this.ticksUntilCooldown(0.95F) <= 2 && this.willBeInReach(2);
        return true;
    }

    boolean flightStrikeNear() {
        return this.flightStrikeNear;
    }

    private boolean willBeInReach(int i) {
        Vec3d vec = mc.player.getVelocity().subtract(this.targetMotion);
        Vec3d serverEye = this.serverEye();

        for (int j = 0; j <= i; j++) {
            Vec3d vec2 = serverEye.add(vec.multiply(j));
            if (CombatUtil.getClosestVec(vec2, target.getBoundingBox()).distanceTo(vec2) <= this.attackRange()) {
                return true;
            }
        }

        return false;
    }

    private boolean ignoresLookInFlight() {
        return !MaceElytraTarget.get().steering() && ElytraTarget.get().ignoresLook();
    }

    private boolean inStrikeRange(LivingEntity entity) {
        if (this.inReach(entity)) {
            return true;
        }

        if (!this.ignoresLookInFlight()) {
            return false;
        }

        Vec3d serverEye = this.serverEye();
        return CombatUtil.getClosestVec(serverEye, serverBox(entity)).distanceTo(serverEye) <= this.attackRange();
    }

    private boolean isLookingAtTarget() {
        if (this.ignoresLookInFlight()) {
            return this.throughWalls.getValue() || this.isVisible(target);
        }

        return this.lookHits(mc.player.lastYawClient, mc.player.lastPitchClient) || this.lookHits(mc.player.getYaw(), mc.player.getPitch());
    }

    private void applyFlightRotation(Rotation flightRotation) {
        this.flightRotation = flightRotation;
        this.aimYaw = this.flightRotation.yaw;
        this.aimPitch = this.flightRotation.pitch;
        this.aimEye = mc.player.getEyePos();
        this.rotationHoldTicks = 3;
        Rotation rotation = this.flightRotation;
        RotationComponent.update(rotation, 180.0F, 180.0F, 0, 18);
    }

    private boolean isFlightAttackReady() {
        MaceElytraTarget maceElytraTarget = MaceElytraTarget.get();
        if (maceElytraTarget.steering()) {
            return maceElytraTarget.canAttack();
        }

        ElytraTarget elytraTarget = ElytraTarget.get();
        return elytraTarget.steering() && elytraTarget.canAttack();
    }

    private void releaseFlightRotation() {
        if (this.flightRotation != null && RotationComponent.targetRotation == this.flightRotation) {
            RotationComponent.resetParentTimeout();
        }

        this.flightRotation = null;
    }

    public void refreshHvHRotationAfterMovement() {
        if (this.isEnabled()
            && target != null
            && !mc.player.isGliding()
            && stoptick <= 0
            && mc.interactionManager != null
            && !this.isPaused()
            && !TargetPlaceUtil.placementRotating()
            && this.flightRotation == null
            && this.currentRotation() instanceof HvHRotation hvHRotation
            && target.isAlive()
            && !target.isRemoved()
        ) {
            hvHRotation.aim(this, target, mc.player.getEyePos());
        }
    }

    public Rotation grimSilentMovementRotation() {
        if (!this.isEnabled()) {
            return null;
        }

        if (mc.player == null) {
            return null;
        }

        if (mc.world == null) {
            return null;
        }

        if (target == null) {
            return null;
        }

        if (stoptick > 0) {
            return null;
        }

        if (!target.isAlive()) {
            return null;
        }

        if (target.isRemoved()) {
            return null;
        }

        if (this.isPaused()) {
            return null;
        }

        if (this.flightRotation != null) {
            return null;
        }

        if (TargetPlaceUtil.placementRotating()) {
            return null;
        }

        int currentPriority = RotationComponent.currentPriority;
        if (currentPriority > 15) {
            return null;
        }

        if (this.currentRotation() instanceof GrimSilentRotation grimSilentRotation) {
            return this.isAttackImminent() ? grimSilentRotation.movementRotation(target, this.attackRange(), this.throughWalls.getValue()) : null;
        }

        return null;
    }

    @EventHandler
    public void onRender(EventRender3D event) {
        if (nativeModuleGate) {
            if (mc.player != null && target != null && this.flightRotation == null && !this.paused) {
                this.currentRotation().onFrame(this, target);
            }
        }
    }

    @EventHandler
    public void onMoveInput(EventMoveInput event) {
        if (!nativeModuleGate
            || mc.player == null
            || target == null && this.rotationHoldTicks <= 0
            || this.movementFix.is("Off")
            || event.isFixed()
            || Speed.isTPAuraActive()
        ) {
            return;
        }

        boolean flag3 = target != null && (this.movementFix.is("Focused") || this.movementFix.is("Chase"));
        if (this.isChasing()) {
            event.setForward(1.0F);
            event.setStrafe(0.0F);
            PlayerInput input = event.getInput();
            event.setInput(new PlayerInput(
                true,
                false,
                false,
                false,
                input.jump() || !input.sneak() && this.canAutoJump(),
                input.sneak(),
                !this.sprintPaused
            ));
            event.setJumpManaged(true);
        }

        float yaw = mc.player.getYaw();
        boolean usesGrimSilent = this.usesGrimSilent();
        if (usesGrimSilent) {
            boolean gliding = mc.player.isGliding();
            if (!gliding) {
                MoveUtil.remapMovement(event, yaw, flag3 == gliding ? Rotation.cameraYaw() : this.centerYaw());
            }
        } else {
            MoveUtil.fixMovement(event, yaw, flag3 == usesGrimSilent ? mc.gameRenderer.getCamera().getYaw() : this.centerYaw());
        }
    }

    boolean usesGrimSilent() {
        return this.rotation.is(RotationMode.GRIM_SILENT.getName());
    }

    private boolean isChasing() {
        return target != null && this.movementFix.is("Chase") && !Speed.isTPAuraActive();
    }

    private boolean canAutoJump() {
        if (!mc.player.isOnGround()) {
            return false;
        }

        if (mc.player.isSneaking()) {
            return false;
        }

        if (mc.player.hasVehicle()) {
            return false;
        }

        return !mc.player.getAbilities().flying
            && !mc.player.isClimbing()
            && !mc.player.isTouchingWater()
            && !mc.player.isInLava()
            && !this.hasLowCeiling()
            && (this.isLegacyCombat() || this.crits.is("Off") || !CombatUtil.canCritEnvironment() || this.reachDistanceTo(target) > this.attackRange() + 0.6 || this.ticksUntilCharged() <= jumpCritTicks());
    }

    float centerYaw() {
        Vec3d vec = serverBox(target).getCenter().add(this.targetMotion).subtract(mc.player.getEntityPos());
        if (Math.hypot(vec.x, vec.z) > 0.05) {
            this.chaseYaw = (float)Math.toDegrees(Math.atan2(vec.z, vec.x)) - 90.0F;
        }

        return Float.isNaN(this.chaseYaw) ? mc.player.getYaw() : this.chaseYaw;
    }

    public int ticksUntilCharged() {
        return this.ticksUntilCooldown(0.91F);
    }

    private int ticksUntilCooldown(float f) {
        if (mc.player == null) {
            return 0;
        }

        if (this.isLegacyCombat()) {
            return this.hurtTiming.ticksUntilAttack(this.ticksSinceAttack);
        }

        float f2 = mc.player.getAttackCooldownProgressPerTick();
        float attackCooldownProgress = mc.player.getAttackCooldownProgress(0.5F);
        return Math.max(0, MathHelper.ceil(((this.requiresFullSwordCharge() ? 1.0F : f) - attackCooldownProgress) * f2 - 1.0E-4F));
    }

    public static int jumpCritTicks() {
        if (mc.player == null) {
            return 0;
        }

        int i = 0;
        double jumpVelocity = mc.player.getJumpVelocity();
        double d = 0.0;

        while (d <= 0.0 && i < 40) {
            i++;
            double d2 = (jumpVelocity - 0.08) * 0.98;
            if (jumpVelocity < 0.0) {
                d -= jumpVelocity;
                jumpVelocity = d2;
            } else {
                jumpVelocity = d2;
            }
        }

        return i;
    }

    private float attackYaw(AuraRotation auraRotation) {
        if (usesClientLook(auraRotation)) {
            return mc.player.lastYawClient;
        }

        return auraRotation.silent() ? this.aimYaw : mc.player.getYaw();
    }

    private float attackPitch(AuraRotation auraRotation) {
        if (usesClientLook(auraRotation)) {
            return mc.player.lastPitchClient;
        }

        return auraRotation.silent() ? this.aimPitch : mc.player.getPitch();
    }

    private static boolean usesClientLook(AuraRotation auraRotation) {
        return auraRotation instanceof HvHRotation || auraRotation instanceof GrimSilentRotation;
    }

    private double reachDistanceTo(LivingEntity entity) {
        return entity == null ? Double.MAX_VALUE : this.serverReach(entity);
    }

    private Vec3d findAimPoint() {
        Vec3d eyePos = mc.player.getEyePos();
        Box boundingBox = target.getBoundingBox();
        Vec3d to = eyePos.add(mc.player.getVelocity());
        double d = MathHelper.clamp((horizontalDistance(to, boundingBox.offset(this.targetMotion).getCenter()) - boundingBox.getLengthX() - 0.6) / AIM_BLEND_RANGE, 0.0, 1.0);
        double delta = this.motionConsistency * d;
        this.aimEye = eyePos.lerp(to, delta);
        Box offset = boundingBox.offset(this.targetMotion.multiply(delta));
        Vec3d center = offset.getCenter();
        Vec3d end = new Vec3d(center.x, MathHelper.clamp(this.aimEye.y, offset.minY + 0.2, offset.maxY + -0.2), center.z);
        if (this.throughWalls.getValue()) {
            return end;
        }

        if (CombatUtil.visibleFrom(this.aimEye, end)) {
            return end;
        }

        Vec3d aimPoint = CombatUtil.aimOffset(target, this.range.getValue().floatValue(), false);
        return aimPoint == Vec3d.ZERO ? end : eyePos.add(aimPoint);
    }

    private static double horizontalDistance(Vec3d vec, Vec3d vec2) {
        return Math.hypot(vec2.x - vec.x, vec2.z - vec.z);
    }

    public boolean lookHits(float f, float f2) {
        return this.inReach(target) && (this.targetHitbox().contains(this.serverEye()) || this.cursorOnTarget(f, f2));
    }

    public boolean cursorOnTarget(float f, float f2) {
        Vec3d serverEye = this.serverEye();
        Vec3d to = serverEye.add(RayTraceUtil.getVectorForRotation(f2, f).multiply(this.attackRange()));
        Optional<Vec3d> optional = this.targetHitbox().raycast(serverEye, to);
        return !optional.isEmpty()
            && (this.throughWalls.getValue() || mc.world.raycast(new RaycastContext(serverEye, optional.get(), ShapeType.OUTLINE, FluidHandling.NONE, mc.player)).getType() == Type.MISS);
    }

    private Box targetHitbox() {
        return target.getBoundingBox().expand(Math.max(0.0, (double)target.getTargetingMargin()));
    }

    public Vec3d serverEye() {
        return new Vec3d(mc.player.lastXClient, mc.player.lastYClient + (mc.player.getEyeY() - mc.player.getY()), mc.player.lastZClient);
    }

    public static Box serverBox(LivingEntity entity) {
        Vec3d lerpedPos;
        if (entity.getInterpolator() != null && entity.getInterpolator().isInterpolating()) {
            lerpedPos = entity.getInterpolator().getLerpedPos();
        } else {
            lerpedPos = entity.getEntityPos();
        }

        return entity.getBoundingBox().offset(lerpedPos.subtract(entity.getEntityPos()));
    }

    public double serverReach(LivingEntity entity) {
        Vec3d serverEye = this.serverEye();
        return CombatUtil.getClosestVec(serverEye, entity.getBoundingBox()).distanceTo(serverEye);
    }

    public boolean inReach(LivingEntity entity) {
        return entity != null && this.serverReach(entity) <= this.attackRange();
    }

    private double attackRange() {
        return Math.max(0.0, this.range.getValue().floatValue() - 0.0);
    }

    private void trackTargetMotion() {
        Vec3d targetMotion = target.getEntityPos().subtract(target.lastX, target.lastY, target.lastZ);
        this.motionConsistency = target == this.lastMotionTarget ? directionSimilarity(this.targetMotion, targetMotion) : 0.5;
        this.lastMotionTarget = target;
        this.targetMotion = targetMotion;
    }

    private static double directionSimilarity(Vec3d vec, Vec3d vec2) {
        double d = Math.hypot(vec.x, vec.z) * Math.hypot(vec2.x, vec2.z);
        if (d < 1.0E-6) {
            return 0.5;
        }

        double x = vec.x;
        double x2 = vec2.x;
        double z = vec.z;
        return MathHelper.clamp((vec2.z * z + x * x2) / d, 0.0, 1.0);
    }

    private boolean leavesReachWithin(int i) {
        return this.reachDistanceTo(target) + i * this.recedingSpeed() > this.attackRange();
    }

    private double recedingSpeed() {
        Vec3d vec = target.getBoundingBox().getCenter().subtract(mc.player.getEyePos());
        double d = Math.hypot(vec.x, vec.z);
        if (d < 1.0E-4) {
            return 0.0;
        }

        Vec3d vec2 = this.targetMotion.subtract(mc.player.getVelocity());
        double x = vec2.x;
        double x2 = vec.x;
        double z = vec2.z;
        return (vec.z * z + x * x2) / d;
    }

    private AuraRotation currentRotation() {
        RotationMode rotationMode = this.selectedMode();
        return rotationMode.getRotation();
    }

    private RotationMode selectedMode() {
        RotationMode[] rotationModes = RotationMode.values();
        int length = rotationModes.length;
        int i = 0;

        while (i < length) {
            RotationMode rotationMode = rotationModes[i];
            if (!this.rotation.is(rotationMode.getName())) {
                i++;
                continue;
            }

            return rotationMode;
        }

        return RotationMode.HVH;
    }

    private boolean isAttackImminent() {
        return this.reachDistanceTo(target) <= this.attackRange() + 0.6 && this.isCooldownReadyIn(1, this.crits.is("Off") ? 0.95F : 0.91F);
    }

    public boolean canAttackIn(LivingEntity entity, int i) {
        return entity != null && this.reachDistanceTo(entity) <= this.range.getValue().floatValue() && this.isCooldownReadyIn(i, 0.95F);
    }

    public long msSinceAttack() {
        return this.ticksSinceAttack * 50L;
    }

    private boolean isCooldownReady() {
        return this.isCooldownReadyIn(0, this.canCritNow() ? 0.91F : 0.95F);
    }

    private boolean isCooldownReadyIn(int i, float f) {
        ItemStack mainHandStack = mc.player.getMainHandStack();
        if (mc.player.getItemCooldownManager().isCoolingDown(mainHandStack)) {
            return false;
        }

        if (this.isLegacyCombat()) {
            return this.hurtTiming.ticksUntilAttack(this.ticksSinceAttack) <= i;
        }

        if (mainHandStack.isOf(Items.MACE) && mc.player.fallDistance > 1.5) {
            return true;
        }

        boolean requiresFullSwordCharge = this.requiresFullSwordCharge();
        float baseTime = i + 0.5F;
        return requiresFullSwordCharge ? mc.player.getAttackCooldownProgress(baseTime) >= 0.999F : mc.player.getAttackCooldownProgress(baseTime) >= f;
    }

    private boolean requiresFullSwordCharge() {
        return mc.player.getMainHandStack().isIn(ItemTags.SWORDS) && (this.selectedMode() != RotationMode.HVH || !this.canCritNow());
    }

    private boolean canCritNow() {
        return !this.isLegacyCombat() && !this.crits.is("Off") && CombatUtil.canCrit() && (!this.usesStrafeCriticals() || mc.player.getVelocity().y < 0.0);
    }

    boolean usesStrafeCriticals() {
        return !this.isLegacyCombat() && !this.crits.is("Off") && this.rotation.is("HvH") && TargetStrafe.get().holdsForwardAndJump();
    }

    private boolean canCritUnderCeiling() {
        return this.canCritNow() && this.willCollideVertically();
    }

    private boolean willCollideVertically() {
        Box box = mc.player.getBoundingBox().offset(0.0, mc.player.getVelocity().y, 0.0);
        return !mc.world.isSpaceEmpty(mc.player, box);
    }

    public boolean isSprintPaused() {
        return this.sprintPaused;
    }

    private boolean shouldStopSprintForCrit() {
        return this.canCritNow() || mc.player != null && mc.player.fallDistance > 0.0 && !mc.player.isOnGround();
    }

    private boolean shouldPauseSprint() {
        if (!this.inReach(target)) {
            return false;
        }

        boolean flag3 = !this.crits.is("Off") && this.isCritImminent();
        return this.isCooldownReadyIn(1, flag3 ? 0.91F : 0.95F) && (flag3 || !this.shouldWaitForCrit());
    }

    private boolean isCritImminent() {
        return CombatUtil.canCritEnvironment() && !mc.player.isOnGround() && (CombatUtil.canCrit() ? !this.willCollideVertically() : this.ticksUntilFalling() <= 1);
    }

    private boolean passesCritTiming(AuraRotation auraRotation) {
        return this.crits.is("Smart") && !mc.player.isOnGround() && Speed.isTPAuraActive()
            || this.isCritSatisfied() && (mc.player.isGliding() || this.leavesReachWithin(2) || this.canCritUnderCeiling() || CombatUtil.canCrit() || auraRotation.allowsAttack(this, target));
    }

    private boolean isCritSatisfied() {
        if (this.crits.is("Off")) {
            return true;
        }

        if (this.usesStrafeCriticals()) {
            return this.canCritNow();
        }

        if (this.crits.is("Always") && !this.groundFallback.getValue()) {
            return this.canCritNow();
        }

        if (mc.player.isGliding()) {
            return true;
        }

        if (CombatUtil.canCritEnvironment()) {
            if (!mc.player.isOnGround() && (mc.player.getVelocity().y > 0.0 || mc.player.fallDistance <= 0.0)) {
                return this.selectedMode() == RotationMode.HVH && this.crits.is("Smart") && this.leavesReachWithin(this.ticksUntilFalling());
            }

            if (!CombatUtil.canCrit()) {
                boolean flag3 = this.crits.is("Smart");
                if (!this.shouldWaitForCrit() || flag3 && this.leavesReachWithin(this.ticksUntilCritChance())) {
                    this.critWaitTicks = 0;
                    return true;
                }

                int i = this.selectedMode() == RotationMode.HVH ? Math.max(6, jumpCritTicks() + 2) : 6;
                if (!flag3) {
                    return false;
                }

                int critWaitTicks = this.critWaitTicks + 1;
                this.critWaitTicks = critWaitTicks;
                return critWaitTicks > i;
            }
        }

        this.critWaitTicks = 0;
        return true;
    }

    private int ticksUntilCritChance() {
        return mc.player.isOnGround() ? jumpCritTicks() : this.ticksUntilFalling();
    }

    private boolean shouldWaitForCrit() {
        if (this.crits.is("Off")) {
            return false;
        }

        if (!CombatUtil.canCritEnvironment()) {
            return false;
        }

        if (CombatUtil.canCrit()) {
            return false;
        }

        boolean flag3 = mc.player.hurtTime > 0;
        boolean flag4 = this.crits.is("Always");
        if (mc.player.isOnGround()) {
            return !flag3 && !this.hasLowCeiling() && (flag4 || this.isJumpExpected());
        }

        if (flag4 && !flag3) {
            return true;
        }

        int i = this.ticksUntilFalling();
        return i <= (flag3 ? 3 : MAX_CRIT_FALL_TICKS);
    }

    private boolean hasLowCeiling() {
        return !mc.world.isSpaceEmpty(mc.player, mc.player.getBoundingBox().offset(0.0, 0.08, 0.0));
    }

    private boolean isJumpExpected() {
        if (TargetStrafe.get().holdsForwardAndJump()) {
            return true;
        }

        return this.isChasing() && !TargetStrafe.get().ownsMovement() && this.canAutoJump()
            || mc.options != null && mc.options.jumpKey.isPressed()
            || mc.player != null && mc.player.input != null && mc.player.input.playerInput.jump()
            || AutoJump.get().isEnabled() && mc.player != null && mc.player.input != null && mc.player.input.playerInput.forward();
    }

    private int ticksUntilFalling() {
        double y = mc.player.getVelocity().y;
        double fallDistance = mc.player.fallDistance;
        int i = 0;

        while (fallDistance <= 0.0 && i < 40) {
            i++;
            double d = (y - 0.08) * 0.98;
            if (y < 0.0) {
                fallDistance -= y;
                y = d;
            } else {
                y = d;
            }
        }

        return i;
    }

    private void queueAttack() {
        this.currentTarget = target;
        this.critWaitTicks = 0;
    }

    private boolean rollMiss() {
        int ticksSinceAttack = this.ticksSinceAttack;
        if (ticksSinceAttack > 40) {
            this.comboHits = 0;
        }

        float hitChance = this.hitChance.getValue();
        this.comboHits++;
        if (hitChance >= 100.0F) {
            return false;
        }

        if (this.fatigueSimulation.getValue()) {
            hitChance *= 1.0F - Math.min(MAX_FATIGUE, (this.comboHits - 1) * FATIGUE_PER_HIT);
        }

        return ThreadLocalRandom.current().nextFloat() * 100.0F >= hitChance;
    }

    private void performAttack(LivingEntity entity, boolean flag3) {
        if (this.rollMiss()) {
            this.ticksSinceAttack = 0;
            mc.player.resetTicksSinceLastAttack();
            mc.player.swingHand(Hand.MAIN_HAND);
        } else {
            int selectedSlot = mc.player.getInventory().getSelectedSlot();
            boolean flag4 = flag3 && MaceElytraTarget.get().steering();
            int slot;
            if (flag4) {
                slot = -1;
            } else if (this.shieldBreaker.getValue()) {
                if (entity.isBlocking()) {
                    if (AutoGApple.get().holdsMainHand()) {
                        slot = -1;
                    } else {
                        slot = this.findAxeSlot();
                        if (slot != -1) {
                            mc.player.getInventory().setSelectedSlot(slot);
                        }
                    }
                } else {
                    slot = -1;
                }
            } else {
                slot = -1;
            }

            if (entity.isBlocking()) {
                lastShieldBreakTarget = entity;
                lastShieldBreakTime = System.currentTimeMillis();
            }

            AuraRotation auraRotation = this.currentRotation();
            if (!flag3) {
                auraRotation.beforeAttack(this);
            }

            mc.interactionManager.attackEntity(mc.player, entity);
            if (flag3) {
                MaceElytraTarget.get().onAuraAttack(entity);
                ElytraTarget.get().onAuraAttack(entity);
            }

            if (this.isLegacyCombat()) {
                this.hurtTiming.recordAttack(
                    this.ticksSinceAttack,
                    Math.round(this.cps.getSelectedMin()),
                    Math.round(this.cps.getSelectedMax()),
                    this.randomizeClicksTiming.getValue()
                );
            }

            this.ticksSinceAttack = 0;
            this.hitCount++;
            mc.player.swingHand(Hand.MAIN_HAND);
            if (!flag3) {
                auraRotation.afterAttack(this);
            }

            if (MeleeRenderer.handlesAnyHand()) {
                MeleeHand.MAIN.onAttack(true);
            }

            if (slot != -1) {
                mc.player.getInventory().setSelectedSlot(selectedSlot);
            }
        }
    }

    private int findAxeSlot() {
        for (int i = 0; i < 9; i++) {
            if (mc.player.getInventory().getStack(i).getItem() instanceof AxeItem) {
                return i;
            }
        }

        return -1;
    }

    private boolean isPaused() {
        ItemStack activeItem = mc.player.getActiveItem();
        if (this.pauseWhen.getValue("Eating")
            && mc.player.isUsingItem()
            && activeItem.contains(DataComponentTypes.FOOD)
            && !AutoGApple.get().isUsingGapple()
        ) {
            return true;
        }

        if (this.pauseWhen.getValue("Blocking") && mc.player.isBlocking()) {
            return true;
        }

        if (this.pauseWhen.getValue("Container open") && mc.currentScreen != null) {
            Screen currentScreen = mc.currentScreen;
            if (!(currentScreen != null && currentScreen instanceof ClickGuiScreen)) {
                return true;
            }
        }

        if (this.pauseWhen.getValue("In web") && CombatUtil.isPlayerInWeb()) {
            return true;
        }

        if (this.pauseWhen.getValue("Holding shield")) {
            if (mc.player.getMainHandStack().isOf(Items.SHIELD)) {
                return true;
            }

            if (mc.player.getOffHandStack().isOf(Items.SHIELD)) {
                return true;
            }
        }

        if (this.pauseWhen.getValue("In water") && mc.player.isTouchingWater()) {
            return true;
        }

        if (this.pauseWhen.getValue("Charging bow") && mc.player.isUsingItem()) {
            Item item = activeItem.getItem();
            if (item != null && item instanceof BowItem) {
                return true;
            }

            Item item2 = activeItem.getItem();
            if (item2 != null && item2 instanceof CrossbowItem) {
                return true;
            }

            Item item3 = activeItem.getItem();
            if (item3 != null && item3 instanceof TridentItem) {
                return true;
            }
        }

        return this.pauseWhen.getValue("Breaking block") && mc.interactionManager.isBreakingBlock()
            || this.onlyWeapon.getValue() && !mc.player.getMainHandStack().contains(DataComponentTypes.WEAPON);
    }

    private LivingEntity findTarget() {
        double d = Math.max(
            (double)Math.max(this.range.getValue(), this.aimRange.getValue()),
            Math.max(MaceElytraTarget.get().trackingRange(), ElytraTarget.get().trackingRange())
        );
        LivingEntity entity;
        if (target != null) {
            double reachDistanceTo = this.reachDistanceTo(target);
            double d3 = d + 1.5;
            if (reachDistanceTo > d3) {
                entity = null;
            } else if (reachDistanceTo <= d3) {
                if (ElytraTarget.get().keepsTarget(target) || MaceElytraTarget.get().keepsTarget(target)) {
                    if (this.isAllowedTarget(target)) {
                        return target;
                    }

                    entity = null;
                } else {
                    entity = this.isValidTarget(target) ? target : null;
                }
            } else {
                entity = null;
            }
        } else {
            entity = null;
        }

        LivingEntity entity2 = this.selectTarget(d);
        if (entity != null) {
            return entity2 != null && entity2 != entity && this.isBetterTarget(entity2, entity) ? entity2 : entity;
        }

        return entity2;
    }

    LivingEntity selectTarget(double d) {
        LivingEntity best = null;
        double bestScore = Double.MAX_VALUE;
        boolean bestReachable = false;

        for (Entity entity : mc.world.getEntities()) {
            if (entity instanceof LivingEntity livingEntity
                && !(CombatUtil.getStrictDistance(livingEntity) > d)
                && this.isValidTarget(livingEntity)) {
                boolean reachable = this.inReach(livingEntity);
                double score = this.priorityScore(livingEntity);
                if (best == null || reachable && !bestReachable || reachable == bestReachable && score < bestScore) {
                    best = livingEntity;
                    bestScore = score;
                    bestReachable = reachable;
                }
            }
        }

        return best;
    }

    private boolean isBetterTarget(LivingEntity entity, LivingEntity entity2) {
        boolean reachable = this.inReach(entity);
        if (reachable != this.inReach(entity2)) {
            return reachable;
        }

        double margin = switch (this.priority.getValue()) {
            case "Crosshair" -> CROSSHAIR_PRIORITY_MARGIN;
            case "HP", "Armor" -> 0.5;
            default -> 0.25;
        };
        return this.priorityScore(entity) < this.priorityScore(entity2) - margin;
    }

    private double priorityScore(LivingEntity entity) {
        return switch (this.priority.getValue()) {
            case "Crosshair" -> this.angleTo(entity);
            case "HP" -> entity.getHealth() + entity.getAbsorptionAmount();
            case "Armor" -> entity.getArmor();
            default -> CombatUtil.getStrictDistance(entity);
        };
    }

    public boolean isValidTarget(LivingEntity entity) {
        if (!this.isAllowedTarget(entity)) {
            return false;
        }

        boolean flag3 = entity == target && (this.rotation.is("HvH") || this.usesGrimSilent()) && TargetStrafe.get().ownsMovement();
        return (flag3 || !(this.angleTo(entity) > this.fov.getValue().floatValue())) && (this.throughWalls.getValue() || this.isVisible(entity));
    }

    private boolean isAllowedTarget(LivingEntity entity) {
        if (entity == mc.player) {
            return false;
        }

        if (!entity.isAlive()) {
            return false;
        }

        if (entity.isRemoved()) {
            return false;
        }

        if (entity.isSpectator()) {
            return false;
        }

        if (entity instanceof ArmorStandEntity) {
            return false;
        }

        if (!(entity instanceof PlayerEntity player)) {
            return (entity instanceof Monster || entity instanceof SlimeEntity || entity instanceof PassiveEntity || entity instanceof GolemEntity || entity instanceof VillagerEntity || entity instanceof AnimalEntity || entity instanceof FishEntity || entity instanceof AxolotlEntity)
                && this.targets.getValue("Mobs");
        }

        if (!this.targets.getValue("Players")) {
            return false;
        }

        if (AntiBot.isBot(player)) {
            return false;
        }

        if (this.donTAttackTeammates.getValue() && TeamUtil.isTeammate(mc.player, player)) {
            return false;
        }

        if (Client.get().friendManager().isFriend(player.getName().getString()) && !this.targets.getValue("Friends")) {
            return false;
        }

        EquipmentSlot[] equipmentSlots = EQUIPMENT_SLOTS;
        int length = equipmentSlots.length;

        for (int i = 0; i < length; i++) {
            if (player.getEquippedStack(equipmentSlots[i]).contains(DataComponentTypes.EQUIPPABLE)) {
                return true;
            }
        }

        boolean flag3 = this.targets.getValue("Unarmored players");
        return flag3 || flag3;
    }

    private boolean isVisible(LivingEntity entity) {
        Vec3d eyePos = mc.player.getEyePos();
        Box boundingBox = entity.getBoundingBox();
        return CombatUtil.visibleFrom(eyePos, entity.getEyePos())
            || CombatUtil.visibleFrom(eyePos, boundingBox.getCenter())
            || CombatUtil.visibleFrom(eyePos, new Vec3d(entity.getX(), boundingBox.minY + 0.25, entity.getZ()));
    }

    private double angleTo(LivingEntity entity) {
        Vec3d vec = entity.getBoundingBox().getCenter().subtract(mc.player.getEyePos());
        if (vec.lengthSquared() < 1.0E-6) {
            return 0.0;
        }

        return Math.toDegrees(Math.acos(MathHelper.clamp(Vec3d.fromPolar(Rotation.cameraPitch(), Rotation.cameraYaw()).dotProduct(vec.normalize()), -1.0, 1.0)));
    }

}
