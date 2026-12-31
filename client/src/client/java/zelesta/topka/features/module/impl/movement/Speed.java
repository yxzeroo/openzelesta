package zelesta.topka.features.module.impl.movement;

import java.util.ArrayDeque;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.util.InputUtil;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.MovementType;
import net.minecraft.entity.decoration.ArmorStandEntity;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.network.packet.c2s.common.CommonPongC2SPacket;
import net.minecraft.network.packet.c2s.play.ClientCommandC2SPacket;
import net.minecraft.network.packet.c2s.play.ClientCommandC2SPacket.Mode;
import net.minecraft.network.packet.s2c.play.PlayerPositionLookS2CPacket;
import net.minecraft.util.PlayerInput;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec2f;
import net.minecraft.util.math.Vec3d;
import zelesta.engine.Client;
import zelesta.engine.PreLaunch;
import zelesta.topka.features.module.api.Category;
import zelesta.topka.features.module.api.Module;
import zelesta.topka.features.module.api.ModuleInfo;
import zelesta.topka.features.module.api.settings.impl.BooleanSetting;
import zelesta.topka.features.module.api.settings.impl.ModeSetting;
import zelesta.topka.features.module.api.settings.impl.SliderSetting;
import zelesta.topka.features.module.impl.combat.AttackAura;
import zelesta.topka.features.module.impl.combat.AutoTotem;
import zelesta.topka.features.module.impl.utils.FakePlayer;
import zelesta.topka.other.manager.event_impl.EventJump;
import zelesta.topka.other.manager.event_impl.EventMoveInput;
import zelesta.topka.other.manager.event_impl.EventPacket;
import zelesta.topka.other.manager.event_impl.EventUpdate;
import zelesta.topka.other.manager.event_impl.MoveEvent;
import zelesta.topka.other.manager.event_impl.WorldLoadEvent;
import zelesta.topka.other.manager.events.orbit.EventHandler;
import zelesta.topka.other.utils.other.Instance;
import zelesta.topka.other.utils.player.ArmorUtil;
import zelesta.topka.other.utils.player.MoveUtil;
import zelesta.topka.other.utils.player.TimerSpeed;

@ModuleInfo(
    name = "Speed",
    desc = "Faster movement speed",
    category = Category.MOVEMENT
)
@Environment(EnvType.CLIENT)
public class Speed extends Module {
    private static volatile boolean nativeModuleGate = false;

    static {
        PreLaunch.confirmNativeTrust(Speed.class);
    }

    public ModeSetting type = new ModeSetting(
            this, "Mode", "Polar", "Vanilla", "NCP", "Grim Timer", "Spooky Timer", "FunTime", "Vulcan", "Intave", "ElytraSurf", "TPAura"
        )
        .alias("Motion", "NCP")
        .alias("MetaHvH", "NCP")
        .onAction(this::resetTpAura);
    public final SliderSetting polarExpand = new SliderSetting(this, "Polar expand", 0.2F, 0.0F, 1.5F, 0.05F)
        .setVisible(() -> this.type.is("Polar"));
    public final SliderSetting polarSpeed = new SliderSetting(this, "Polar speed", 0.08F, 0.01F, 0.15F, 0.005F)
        .setVisible(() -> this.type.is("Polar"));
    public final ModeSetting polarDirection = new ModeSetting(this, "Direction", "Input", "Target").setVisible(() -> this.type.is("Polar"));
    public SliderSetting speed = new SliderSetting(this, "Vanilla speed", 1.5F, 1.0F, 5.0F, 0.1F).setVisible(() -> this.type.is("Vanilla"));
    public final SliderSetting tpAuraSpeed = new SliderSetting(this, "TPAura speed (BPS)", 22.0F, 4.0F, 30.0F, 0.5F)
        .setVisible(() -> this.type.is("TPAura"));
    public final SliderSetting tpAuraRetreat = new SliderSetting(this, "TPAura retreat distance", 3.5F, 1.0F, 5.0F, 0.1F)
        .setVisible(() -> this.type.is("TPAura"));
    public SliderSetting ncpSpeed = new SliderSetting(this, "Speed", 1.0F, 0.5F, 1.5F, 0.01F).setVisible(() -> this.type.is("NCP"));
    public BooleanSetting ncpAutoJump = new BooleanSetting(this, "Auto jump", true).setVisible(() -> this.type.is("NCP"));
    public SliderSetting timerSlow = new SliderSetting(this, "Slow timer", 0.3F, 0.1F, 1.0F, 0.05F)
        .setVisible(() -> this.type.is("Grim Timer"));
    public SliderSetting timerFast = new SliderSetting(this, "Fast timer", 1.7F, 1.0F, 4.0F, 0.1F)
        .setVisible(() -> this.type.is("Grim Timer"));
    public BooleanSetting timerAuraSync = new BooleanSetting(this, "Aura sync", true).setVisible(() -> this.type.is("Grim Timer"));
    public BooleanSetting timerJump = new BooleanSetting(this, "Auto jump", true).setVisible(() -> this.type.is("Grim Timer"));
    public SliderSetting vulcanSpeed = new SliderSetting(this, "Vulcan speed", 0.29F, 0.24F, 0.32F, 0.01F)
        .setVisible(() -> this.type.is("Vulcan"));
    public BooleanSetting vulcanAutoJump = new BooleanSetting(this, "Vulcan auto jump", true).setVisible(() -> this.type.is("Vulcan"));
    public BooleanSetting vulcanSetbackDisable = new BooleanSetting(this, "Vulcan setback disable", true)
        .setVisible(() -> this.type.is("Vulcan"));
    public SliderSetting intaveBoost = new SliderSetting(this, "Intave boost", 0.27F, 0.05F, 0.27F, 0.01F)
        .setVisible(() -> this.type.is("Intave"));
    public BooleanSetting surfAutoEquip = new BooleanSetting(this, "Auto equip", true).setVisible(() -> this.type.is("ElytraSurf"));
    public BooleanSetting ignoreInFluid = new BooleanSetting(this, "Ignore fluids", false);
    public BooleanSetting ignoreWhileSneaking = new BooleanSetting(this, "Ignore sneaking", false);
    private String activeType;
    private final TPAuraMovement tpAuraMovement = new TPAuraMovement();
    private ClientPlayerEntity clientPlayerEntity;
    private double floorY;
    private volatile boolean teleported;
    private int tpAuraCooldownTicks;
    private volatile int polarPauseTicks;
    private int vulcanAirTicks;
    private int vulcanPauseTicks;
    private int intaveAirTicks;
    private boolean ncpActive;
    private volatile boolean ncpLaggedBack;
    private int ncpPauseTicks;
    private int grimTimerTicks;
    private int grimCollisionTicks;
    private int auraTimerPauseTicks;
    private boolean grimTimerActive;
    private Type spookyPhase = Type.CHARGING;
    private boolean spookyActive;
    private boolean wasAirborne;
    private int spookyHops;
    private int spookyGroundTicks;
    private long phaseStartNanos;
    private boolean releasingPongs;
    private final ArrayDeque<CommonPongC2SPacket> heldPongs = new ArrayDeque<>();
    private static final double VANILLA_SPEED_DIVISOR = 3.0;
    private static final int MAX_BOOST_ENTITIES = 3;
    private static final double ENTITY_MOTION_LOOKAHEAD = 2.0;
    private static final double MIN_POLAR_SPEED = 0.6;
    private static final int SETBACK_PAUSE_TICKS = 10;
    private static final double INPUT_EPSILON = 1.0E-4;
    private static final float FUNTIME_BOOSTED_SPEED = 0.32F;
    private static final float FUNTIME_SPEED = 0.28F;
    private static final float CRAWL_HEIGHT = 1.5F;
    private static final float CHARGE_TIMER_SPEED = 0.05F;
    private static final float BOOST_TIMER_SPEED = 1.7F;
    private static final long CHARGE_NANOS = 1250000000L;
    private static final long MAX_BOOST_NANOS = 2400000000L;
    private static final int HOPS_BEFORE_RECHARGE = 4;
    private static final double SURF_JUMP_VELOCITY = 0.25;
    private static final double NCP_BASE_SPEED = 0.39;
    private static final double SPEED_BONUS_PER_LEVEL = 0.2;
    private static final double SLOWNESS_PENALTY_PER_LEVEL = 0.15;
    private static final double HEADROOM_HEIGHT = 1.25;
    private static final double STEP_PROBE_DISTANCE = 0.3;
    private static final double STEP_PROBE_HEIGHT = 1.05;
    private static final int AURA_PAUSE_TICKS = 2;

    public static Speed get() {
        return Instance.get(Speed.class);
    }

    public static boolean isTPAuraActive() {
        if (Client.get() != null && Client.get().moduleManager() != null) {
            Speed speed = get();
            return speed != null && speed.isEnabled() && speed.type.is("TPAura");
        } else {
            return false;
        }
    }

    public static boolean holdsNcpSprint() {
        if (Client.get() != null && Client.get().moduleManager() != null) {
            Speed speed = get();
            return speed != null && speed.isEnabled() && speed.type.is("NCP") && speed.ncpActive;
        } else {
            return false;
        }
    }

    public static boolean isTPAuraEatingApple() {
        ClientPlayerEntity player = mc.player;
        if (player != null && player.isUsingItem() && isTPAuraActive()) {
            ItemStack activeItem = player.getActiveItem();
            return activeItem.isOf(Items.GOLDEN_APPLE) || activeItem.isOf(Items.ENCHANTED_GOLDEN_APPLE);
        } else {
            return false;
        }
    }

    public static boolean allowsAuraAttack(LivingEntity entity) {
        if (!isTPAuraActive()) {
            return true;
        } else {
            Speed speed = get();
            ClientPlayerEntity player = mc.player;
            return player != null
                && entity != null
                && speed.canTpAura(player)
                && !player.isSneaking()
                && (!player.isUsingItem() || isTPAuraEatingApple())
                && mc.currentScreen == null
                && !speed.teleported
                && speed.tpAuraCooldownTicks <= 0
                && speed.tpAuraMovement.canStrike(player, entity);
        }
    }

    public static double tpAuraRenderY(Entity entity, double d) {
        if (entity != null && entity == mc.player && isTPAuraActive()) {
            Speed speed = get();
            speed.trackPlayer(mc.player);
            return speed.floorY;
        } else {
            return d;
        }
    }

    private void trackPlayer(ClientPlayerEntity clientPlayerEntity) {
        if (clientPlayerEntity != null && this.clientPlayerEntity != clientPlayerEntity) {
            this.clientPlayerEntity = clientPlayerEntity;
            this.floorY = clientPlayerEntity.getY() - 1.0;
        }
    }

    @EventHandler
    public void onUpdate(EventUpdate event) {
        if (nativeModuleGate) {
            ClientPlayerEntity player = mc.player;
            if (player != null && mc.world != null) {
                String type = this.type.getValue();
                if (this.activeType != null && !this.activeType.equals(type)) {
                    this.resetType(this.activeType);
                }

                this.activeType = type;
                if (type.equals("TPAura")) {
                    this.trackPlayer(player);
                    if (this.teleported) {
                        this.teleported = false;
                        this.tpAuraCooldownTicks = 20;
                        this.tpAuraMovement.reset();
                    } else if (this.tpAuraCooldownTicks > 0) {
                        this.tpAuraCooldownTicks--;
                    }
                } else if ((!player.isTouchingWater() || !this.ignoreInFluid.getValue())
                    && (!player.isSneaking() || !this.ignoreWhileSneaking.getValue())) {
                    switch (type) {
                        case "Intave" -> this.tickIntave(player);
                        case "Vulcan" -> this.tickVulcan(player);
                        case "NCP" -> this.tickNcp(player);
                        case "Polar" -> this.tickPolar(player);
                        case "Grim Timer" -> this.tickGrimTimer(player);
                        case "ElytraSurf" -> this.tickElytraSurf(player);
                        case "FunTime" -> this.tickFunTime(player);
                        case "Vanilla" -> this.tickVanilla(player);
                        case "Spooky Timer" -> this.tickSpookyTimer(player);
                    }
                } else {
                    if (type.equals("NCP")) {
                        this.resetNcp();
                    }
                }
            }
        }
    }

    private void resetType(String text2) {
        switch (text2) {
            case "TPAura" -> this.resetTpAura();
            case "Vulcan" -> this.resetVulcan();
            case "NCP" -> this.resetNcp();
            case "Polar" -> this.polarPauseTicks = 0;
            case "Grim Timer" -> this.resetGrimTimer();
            case "ElytraSurf" -> this.releaseJumpKey();
            case "Spooky Timer" -> this.resetSpookyTimer();
        }
    }

    private void tickPolar(ClientPlayerEntity player) {
        if (this.polarPauseTicks > 0) {
            this.polarPauseTicks--;
        } else if (!player.isGliding() && !player.isSwimming() && !player.hasVehicle() && !player.getAbilities().flying) {
            Box expand = player.getBoundingBox().expand(this.polarExpand.getValue().floatValue());
            int i = 0;

            for (Entity entity : mc.world.getEntities()) {
                if (this.isBoostableEntity(player, entity) && expand.intersects(entity.getBoundingBox())) {
                    i++;
                }
            }

            i = Math.min(i, 3);
            if (i != 0) {
                LivingEntity entity2 = AttackAura.get().isEnabled() ? AttackAura.target : null;
                double direction;
                if (this.polarDirection.is("Target") && entity2 != null && entity2.isAlive()) {
                    Vec3d vec = entity2.getEntityPos().subtract(entity2.lastX, entity2.lastY, entity2.lastZ);
                    Vec3d vec2 = entity2.getEntityPos().add(vec.multiply(2.0)).subtract(player.getEntityPos());
                    if (Math.hypot(vec2.x, vec2.z) < 0.05) {
                        return;
                    }

                    direction = Math.atan2(-vec2.x, vec2.z);
                } else {
                    if (!this.hasMovementInput(player)) {
                        return;
                    }

                    direction = MoveUtil.getDirection();
                }

                double d2 = this.polarSpeed.getValue() * i;
                Vec3d velocity = player.getVelocity();
                double d3 = -Math.sin(direction);
                double d4 = Math.cos(direction);
                if (player.hurtTime <= 0 || !(velocity.x * d3 + velocity.z * d4 < 0.0)) {
                    double x = velocity.x + d3 * d2;
                    double z = velocity.z + d4 * d2;
                    double d5 = Math.max(MIN_POLAR_SPEED, velocity.horizontalLength());
                    double d6 = Math.hypot(x, z);
                    if (d6 > d5) {
                        x *= d5 / d6;
                        z *= d5 / d6;
                    }

                    player.setVelocity(x, velocity.y, z);
                }
            }
        }
    }

    private boolean isBoostableEntity(ClientPlayerEntity player, Entity entity) {
        return entity != player && entity != FakePlayer.fakePlayer && !(entity instanceof ArmorStandEntity) && !entity.isSpectator()
            ? entity instanceof LivingEntity || this.isBoat(entity)
            : false;
    }

    private void tickVanilla(ClientPlayerEntity player) {
        if (!player.isSubmergedInWater()) {
            this.setInputSpeed(player, this.speed.getValue() / 3.0F);
        }
    }

    private boolean canNcpSpeed(ClientPlayerEntity player) {
        return player != null
            && !player.getAbilities().flying
            && !player.isGliding()
            && !player.isClimbing()
            && !player.hasVehicle()
            && !player.isTouchingWater()
            && !player.isInLava()
            && player.getHungerManager().getFoodLevel() > 6
            && (!this.ignoreWhileSneaking.getValue() || !player.isSneaking());
    }

    private void tickNcp(ClientPlayerEntity player) {
        if (this.ncpLaggedBack) {
            this.ncpLaggedBack = false;
            this.ncpPauseTicks = 2;
        }

        if (this.ncpPauseTicks > 0) {
            this.ncpPauseTicks--;
            this.ncpActive = false;
        } else if (!this.canNcpSpeed(player)) {
            this.resetNcp();
        } else {
            this.ncpActive = true;
        }
    }

    @EventHandler(
        priority = -501
    )
    public void onMoveInput(EventMoveInput event) {
        if (nativeModuleGate) {
            if (this.type.is("TPAura")) {
                this.onTpAuraMoveInput(event);
            } else {
                ClientPlayerEntity player = mc.player;
                if (player != null && mc.world != null) {
                    if (this.type.is("NCP") && this.ncpActive && this.canNcpSpeed(player)) {
                        float forward = event.getForward();
                        float strafe = event.getStrafe();
                        if (!(Math.abs(forward) <= 1.0E-4) || !(Math.abs(strafe) <= 1.0E-4)) {
                            PlayerInput input = event.getInput();
                            boolean sprint = input.sprint();
                            if (!player.horizontalCollision
                                && !player.isUsingItem()
                                && !AttackAura.get().isSprintPaused()
                                && !AutoTotem.get().holdsSprint()) {
                                player.setSprinting(true);
                                sprint = true;
                            }

                            boolean jump = input.jump();
                            if (!event.isJumpManaged() && this.shouldNcpJump(player, forward, strafe)) {
                                jump = true;
                            }

                            if (jump != input.jump() || sprint != input.sprint()) {
                                event.setInput(
                                    new PlayerInput(input.forward(), input.backward(), input.left(), input.right(), jump, input.sneak(), sprint)
                                );
                            }
                        }
                    }
                }
            }
        }
    }

    @EventHandler(
        priority = 250
    )
    public void onMotion(MoveEvent event) {
        if (nativeModuleGate) {
            if (!this.type.is("TPAura")) {
                ClientPlayerEntity player = mc.player;
                if (player != null && mc.world != null && this.type.is("NCP") && event.getMovementType() == MovementType.SELF) {
                    if (this.ncpActive && this.canNcpSpeed(player) && this.hasMovementInput(player)) {
                        Vec2f movementInput = player.input.getMovementInput();
                        double d = Math.toRadians(player.getYaw()) - Math.atan2(movementInput.x, movementInput.y);
                        double d2 = NCP_BASE_SPEED * this.ncpSpeed.getValue().doubleValue() * this.potionMultiplier(player);
                        event.setMovement(new Vec3d(-Math.sin(d) * d2, event.getMovement().y, Math.cos(d) * d2));
                    }
                }
            } else {
                ClientPlayerEntity player2 = mc.player;
                if (player2 != null
                    && mc.world != null
                    && event.getMovementType() == MovementType.SELF
                    && this.canTpAura(player2)
                    && player2.isAlive()
                    && !player2.isSpectator()
                    && (!player2.isUsingItem() || isTPAuraEatingApple())
                    && !player2.isSneaking()
                    && this.tpAuraCooldownTicks <= 0
                    && !this.teleported
                    && mc.currentScreen == null) {
                    this.tpAuraMovement
                        .move(player2, event, this.tpAuraSpeed.getValue().floatValue() / 20.0, this.tpAuraRetreat.getValue().floatValue());
                }
            }
        }
    }

    private boolean canTpAura(ClientPlayerEntity player) {
        return player != null
            && !player.getAbilities().flying
            && !player.isGliding()
            && !player.isClimbing()
            && !player.hasVehicle()
            && !player.isTouchingWater()
            && !player.isInLava()
            && (!this.ignoreWhileSneaking.getValue() || !player.isSneaking());
    }

    private void onTpAuraMoveInput(EventMoveInput event) {
        ClientPlayerEntity player = mc.player;
        if (player != null && mc.world != null && player.isAlive() && !player.isSpectator() && !this.teleported) {
            if (this.canTpAura(player)
                && (!player.isUsingItem() || isTPAuraEatingApple())
                && !player.isSneaking()
                && !event.getInput().sneak()
                && this.tpAuraCooldownTicks <= 0
                && mc.currentScreen == null) {
                AttackAura attackAura = AttackAura.get();
                LivingEntity entity = attackAura.isEnabled() ? AttackAura.target : null;
                if (entity != null && (!entity.isAlive() || entity.isRemoved() || entity.getEntityWorld() != mc.world)) {
                    entity = null;
                }

                Vec2f vec2f = this.tpAuraMovement
                    .steer(player, entity, this.tpAuraRetreat.getValue().floatValue(), event.getForward(), event.getStrafe());
                PlayerInput input = event.getInput();
                boolean flag8 = vec2f.lengthSquared() > 0.0F;
                event.setForward(vec2f.y);
                event.setStrafe(vec2f.x);
                event.setInput(
                    new PlayerInput(
                        vec2f.y > 0.0F,
                        vec2f.y < 0.0F,
                        vec2f.x > 0.0F,
                        vec2f.x < 0.0F,
                        input.jump(),
                        input.sneak(),
                        flag8 && !attackAura.isSprintPaused() && !AutoTotem.get().holdsSprint()
                    )
                );
            } else {
                this.tpAuraMovement.pauseLeg();
            }
        } else {
            this.tpAuraMovement.reset();
        }
    }

    private void resetTpAura() {
        this.tpAuraMovement.reset();
        this.clientPlayerEntity = null;
        this.teleported = false;
        this.tpAuraCooldownTicks = 0;
    }

    private boolean shouldNcpJump(ClientPlayerEntity entity, float f, float f2) {
        if (!this.ncpAutoJump.getValue() || !entity.isOnGround() || entity.isSneaking() || !this.hasHeadroom(entity)) {
            return false;
        } else if (!entity.horizontalCollision) {
            return true;
        } else {
            Step step = Client.get().moduleManager().get(Step.class);
            if (step != null && step.isEnabled()) {
                return false;
            } else {
                double d = Math.toRadians(entity.getYaw()) - Math.atan2(f2, f);
                double d2 = -Math.sin(d);
                double d3 = Math.cos(d);
                return mc.world.isSpaceEmpty(entity, entity.getBoundingBox().offset(d2 * 0.3, STEP_PROBE_HEIGHT, d3 * 0.3));
            }
        }
    }

    private boolean hasHeadroom(ClientPlayerEntity entity) {
        return mc.world != null && !mc.world.getBlockCollisions(entity, entity.getBoundingBox().offset(0.0, HEADROOM_HEIGHT, 0.0)).iterator().hasNext();
    }

    private double potionMultiplier(ClientPlayerEntity player) {
        double d = 1.0;
        StatusEffectInstance statusEffect = player.getStatusEffect(StatusEffects.SPEED);
        if (statusEffect != null) {
            d *= 1.0 + SPEED_BONUS_PER_LEVEL * (statusEffect.getAmplifier() + 1);
        }

        StatusEffectInstance statusEffect2 = player.getStatusEffect(StatusEffects.SLOWNESS);
        if (statusEffect2 != null) {
            d /= 1.0 + SLOWNESS_PENALTY_PER_LEVEL * (statusEffect2.getAmplifier() + 1);
        }

        return d;
    }

    private void resetNcp() {
        this.ncpActive = false;
        this.ncpLaggedBack = false;
        this.ncpPauseTicks = 0;
    }

    private void tickGrimTimer(ClientPlayerEntity entity) {
        if (this.hasMovementInput(entity) && !entity.getAbilities().flying && !entity.isTouchingWater()) {
            this.grimTimerActive = true;
            if (this.timerAuraSync.getValue()
                && this.auraTimerPauseTicks <= 0
                && AttackAura.get().isEnabled()
                && AttackAura.target != null
                && entity.getAttackCooldownProgress(0.5F) >= 0.88F) {
                this.auraTimerPauseTicks = 2;
            }

            if (this.auraTimerPauseTicks > 0) {
                TimerSpeed.setSpeed(1.0F);
                this.auraTimerPauseTicks--;
            } else if (this.grimTimerTicks % 2 == 0) {
                TimerSpeed.setSpeed(this.timerFast.getValue());
            } else {
                TimerSpeed.setSpeed(this.timerSlow.getValue());
                entity.networkHandler.sendPacket(new ClientCommandC2SPacket(entity, Mode.START_FALL_FLYING));
            }

            this.grimCollisionTicks = entity.verticalCollision ? this.grimCollisionTicks + 1 : 0;
            if (this.timerJump.getValue() && this.grimCollisionTicks >= 1 && entity.isOnGround()) {
                entity.jump();
            }

            if (this.grimTimerTicks > 3 && this.grimTimerTicks % 2 == 0) {
                double d = entity.isOnGround() ? 0.085 : 0.03;
                double direction = MoveUtil.getDirection();
                entity.addVelocity(-Math.sin(direction) * d, 0.03, Math.cos(direction) * d);
            }

            this.grimTimerTicks++;
        } else {
            this.resetGrimTimer();
        }
    }

    private void resetGrimTimer() {
        if (this.grimTimerActive) {
            TimerSpeed.resetSpeed();
        }

        this.grimTimerActive = false;
        this.grimTimerTicks = 0;
        this.grimCollisionTicks = 0;
        this.auraTimerPauseTicks = 0;
    }

    private void tickSpookyTimer(ClientPlayerEntity player) {
        if (!MoveUtil.isMoving()) {
            this.resetSpookyTimer();
        } else {
            long nanoTime = System.nanoTime();
            if (!this.spookyActive) {
                this.spookyActive = true;
                this.startCharging();
            } else {
                if (this.spookyPhase == Type.BOOSTING) {
                    if (player.verticalCollision) {
                        this.spookyGroundTicks++;
                        if (this.wasAirborne) {
                            this.wasAirborne = false;
                            this.spookyHops++;
                        }
                    } else {
                        this.wasAirborne = true;
                        this.spookyGroundTicks = 0;
                        if (this.spookyHops >= 4 && player.getVelocity().y <= 0.0) {
                            this.startCharging();
                            return;
                        }
                    }

                    player.setSprinting(true);
                    if (this.spookyGroundTicks > 0) {
                        mc.options.jumpKey.setPressed(true);
                    }
                }

                if (this.spookyPhase == Type.CHARGING && nanoTime - this.phaseStartNanos >= CHARGE_NANOS) {
                    this.startBoosting();
                } else if (this.spookyPhase == Type.BOOSTING && nanoTime - this.phaseStartNanos >= MAX_BOOST_NANOS) {
                    this.startCharging();
                }
            }
        }
    }

    private void startCharging() {
        this.releaseHeldPongs();
        this.spookyPhase = Type.CHARGING;
        this.wasAirborne = false;
        this.spookyHops = 0;
        this.spookyGroundTicks = 0;
        this.phaseStartNanos = System.nanoTime();
        TimerSpeed.setSpeed(0.05F);
    }

    private void startBoosting() {
        this.spookyPhase = Type.BOOSTING;
        this.wasAirborne = false;
        this.spookyHops = 0;
        this.spookyGroundTicks = 0;
        this.phaseStartNanos = System.nanoTime();
        TimerSpeed.setSpeed(1.7F);
    }

    private void resetSpookyTimer() {
        this.releaseHeldPongs();
        boolean spookyActive = this.spookyActive;
        this.spookyActive = false;
        this.spookyPhase = Type.CHARGING;
        this.wasAirborne = false;
        this.spookyHops = 0;
        this.spookyGroundTicks = 0;
        this.phaseStartNanos = 0L;
        if (spookyActive) {
            TimerSpeed.resetSpeed();
        }
    }

    private void releaseHeldPongs() {
        if (!this.heldPongs.isEmpty()) {
            if (mc.player == null) {
                this.heldPongs.clear();
            } else {
                this.releasingPongs = true;

                CommonPongC2SPacket packet;
                try {
                    while ((packet = this.heldPongs.poll()) != null) {
                        mc.player.networkHandler.sendPacket(packet);
                    }
                } finally {
                    this.releasingPongs = false;
                }
            }
        }
    }

    private void tickFunTime(ClientPlayerEntity player) {
        if (!player.isSwimming() && !player.isGliding() && !player.isSneaking()) {
            if (!(player.getBoundingBox().getLengthY() >= 1.5)) {
                float f = player.hasStatusEffect(StatusEffects.SPEED) ? 0.32F : FUNTIME_SPEED;
                this.setInputSpeed(player, f);
            }
        }
    }

    private void tickVulcan(ClientPlayerEntity player) {
        if (this.vulcanPauseTicks > 0) {
            this.vulcanPauseTicks--;
        }

        if (!MoveUtil.isMoving() || player.isTouchingWater() || player.isInLava() || player.isClimbing() || player.isGliding() || player.hasVehicle()
            )
         {
            this.vulcanAirTicks = 0;
        } else if (player.isOnGround()) {
            this.vulcanAirTicks = 0;
            this.vulcanPauseTicks = 8;
            if (this.vulcanAutoJump.getValue() && !mc.options.sneakKey.isPressed()) {
                player.jump();
                this.setStrafeSpeed(player, Math.min(this.vulcanSpeed.getValue(), 0.27F));
            }
        } else {
            this.vulcanAirTicks++;
            float vulcanSpeed = this.vulcanSpeed.getValue();

            float f2 = switch (this.vulcanAirTicks) {
                case 1 -> Math.min(vulcanSpeed + 0.015F, 0.31F);
                case 2 -> vulcanSpeed;
                case 3 -> Math.max(0.24F, vulcanSpeed - 0.01F);
                default -> Math.min(Math.max(0.24F, vulcanSpeed - 0.005F), 0.295F);
            };
            if (this.vulcanAirTicks == 4 && player.getVelocity().y > -0.18) {
                Vec3d velocity = player.getVelocity();
                player.setVelocity(velocity.x, -0.18, velocity.z);
            }

            if (this.vulcanAirTicks > 4 && this.vulcanAirTicks % 6 == 0) {
                f2 *= 0.94F;
            }

            if (player.horizontalCollision) {
                f2 *= 0.65F;
            }

            this.setStrafeSpeed(player, f2);
        }
    }

    private void setStrafeSpeed(ClientPlayerEntity player, float f) {
        double[] direction = MoveUtil.calculateDirection(f);
        Vec3d velocity = player.getVelocity();
        player.setVelocity(direction[0], velocity.y, direction[1]);
    }

    private void resetVulcan() {
        this.vulcanAirTicks = 0;
        this.vulcanPauseTicks = 10;
    }

    @EventHandler
    public void onJump(EventJump event) {
        if (this.type.is("Vulcan") && mc.player != null) {
            this.vulcanAirTicks = 0;
        }
    }

    private void tickIntave(ClientPlayerEntity player) {
        if (!MoveUtil.isMoving()) {
            this.intaveAirTicks = 0;
        } else {
            this.intaveAirTicks = player.isOnGround() ? 0 : this.intaveAirTicks + 1;
            if (player.input.getMovementInput().y > 0.0F) {
                player.setSprinting(true);
            }

            if (player.isSprinting() && (player.isOnGround() || this.intaveAirTicks == 11)) {
                MoveUtil.setSpeed(0.2873 + this.intaveBoost.getValue().doubleValue());
            }

            Vec3d velocity = player.getVelocity();
            if (velocity.y > 0.003 && player.isSprinting()) {
                player.setVelocity(velocity.x * 1.00075, velocity.y, velocity.z * 1.00075);
            }
        }
    }

    private void tickElytraSurf(ClientPlayerEntity entity) {
        if (!entity.isTouchingWater() && !entity.isClimbing()) {
            if (!ArmorUtil.isChestEquippedWith(Items.ELYTRA)) {
                if (this.surfAutoEquip.getValue()) {
                    ArmorUtil.equipChest(Items.ELYTRA);
                }
            } else if (entity.isOnGround()) {
                if (!entity.isGliding()) {
                    if (MoveUtil.isMoving()) {
                        mc.options.jumpKey.setPressed(true);
                    }
                } else if (!mc.options.jumpKey.isPressed()) {
                    entity.jump();
                    Vec3d velocity = entity.getVelocity();
                    entity.setVelocity(velocity.x, SURF_JUMP_VELOCITY, velocity.z);
                }
            } else {
                if (!entity.isGliding() && entity.getVelocity().y < 0.0 && MoveUtil.isMoving()) {
                    entity.networkHandler.sendPacket(new ClientCommandC2SPacket(entity, Mode.START_FALL_FLYING));
                }
            }
        }
    }

    private void releaseJumpKey() {
        if (mc.player != null && !InputUtil.isKeyPressed(mc.getWindow(), mc.options.jumpKey.getDefaultKey().getCode())) {
            mc.options.jumpKey.setPressed(false);
        }
    }

    @EventHandler(
        priority = 500
    )
    public void onPacket(EventPacket event) {
        if (this.type.is("TPAura")) {
            if (!event.isSend() && event.getPacket() instanceof PlayerPositionLookS2CPacket) {
                this.teleported = true;
            }
        } else if (mc.player != null) {
            if (this.type.is("Polar")) {
                if (!event.isSend() && event.getPacket() instanceof PlayerPositionLookS2CPacket) {
                    this.polarPauseTicks = 10;
                }
            } else if (this.type.is("Spooky Timer")) {
                if (!this.releasingPongs && this.spookyActive) {
                    if (event.isSend() && event.getPacket() instanceof CommonPongC2SPacket commonPongC2SPacket) {
                        this.heldPongs.add(commonPongC2SPacket);
                        event.cancel();
                    } else {
                        if (!event.isSend() && event.getPacket() instanceof PlayerPositionLookS2CPacket) {
                            this.startCharging();
                        }
                    }
                }
            } else if (this.type.is("NCP") && !event.isSend()) {
                if (event.getPacket() instanceof PlayerPositionLookS2CPacket) {
                    this.ncpLaggedBack = true;
                }
            } else if (!event.isSend() && event.getPacket() instanceof PlayerPositionLookS2CPacket) {
                if (this.type.is("Grim Timer")) {
                    if (this.grimTimerTicks % 2 == 1) {
                        this.grimTimerTicks++;
                    }

                    TimerSpeed.setSpeed(1.0F);
                }

                if (this.type.is("Vulcan") && this.vulcanSetbackDisable.getValue() && this.vulcanPauseTicks <= 0) {
                    this.setEnabled(false);
                }
            }
        }
    }

    @EventHandler
    public void onWorldLoad(WorldLoadEvent event) {
        this.polarPauseTicks = 0;
        this.resetSpookyTimer();
        this.resetGrimTimer();
        this.resetVulcan();
        this.resetNcp();
        this.releaseJumpKey();
        this.resetTpAura();
    }

    @Override
    protected void onEnable() {
        if (this.type.is("TPAura")) {
            this.trackPlayer(mc.player);
        }
    }

    @Override
    public void onDisable() {
        super.onDisable();
        this.polarPauseTicks = 0;
        this.resetSpookyTimer();
        this.resetGrimTimer();
        this.resetVulcan();
        this.resetNcp();
        this.releaseJumpKey();
        this.resetTpAura();
        this.activeType = null;
    }

    private void setInputSpeed(ClientPlayerEntity player, double d) {
        Vec2f movementInput = player.input.getMovementInput();
        float y = movementInput.y;
        float x = movementInput.x;
        float f = (float)Math.sqrt(y * y + x * x);
        if (f < 1.0E-4) {
            Vec3d velocity = player.getVelocity();
            player.setVelocity(0.0, velocity.y, 0.0);
        } else {
            y /= f;
            x /= f;
            float radians = (float)Math.toRadians(player.getYaw());
            double d2 = -y * Math.sin(radians) + x * Math.cos(radians);
            double d3 = y * Math.cos(radians) + x * Math.sin(radians);
            Vec3d velocity2 = player.getVelocity();
            player.setVelocity(d2 * d, velocity2.y, d3 * d);
        }
    }

    private boolean hasMovementInput(ClientPlayerEntity player) {
        Vec2f movementInput = player.input.getMovementInput();
        return Math.abs(movementInput.x) > 1.0E-4 || Math.abs(movementInput.y) > 1.0E-4;
    }

    private boolean isBoat(Entity entity) {
        return EntityType.getId(entity.getType()).getPath().contains("boat");
    }

    @Environment(EnvType.CLIENT)
    private static enum Type {
        CHARGING,
        BOOSTING;
    }
}
