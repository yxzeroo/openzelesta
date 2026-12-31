package zelesta.topka.features.module.impl.combat;

import java.util.concurrent.ThreadLocalRandom;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.block.Blocks;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.network.packet.c2s.play.ClientCommandC2SPacket;
import net.minecraft.network.packet.c2s.play.ClientCommandC2SPacket.Mode;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import zelesta.topka.features.module.api.Category;
import zelesta.topka.features.module.api.Module;
import zelesta.topka.features.module.api.ModuleInfo;
import zelesta.topka.features.module.api.settings.impl.BooleanSetting;
import zelesta.topka.features.module.api.settings.impl.ModeSetting;
import zelesta.topka.features.module.api.settings.impl.SliderSetting;
import zelesta.topka.other.manager.event_impl.AttackEvent;
import zelesta.topka.other.manager.event_impl.EventMoveInput;
import zelesta.topka.other.manager.event_impl.EventPacket;
import zelesta.topka.other.manager.event_impl.EventTick;
import zelesta.topka.other.manager.events.orbit.EventHandler;
import zelesta.topka.other.utils.other.Instance;
import zelesta.topka.other.utils.player.KeyUtil;
import zelesta.topka.other.utils.player.MoveUtil;

@ModuleInfo(
    name = "Sprint Reset",
    category = Category.COMBAT,
    desc = "Resets sprint on hit"
)
@Environment(EnvType.CLIENT)
public class SprintReset extends Module {
    private final ModeSetting mode = new ModeSetting(this, "Mode", "Sprint reset", "Packet", "WTap");
    private final SliderSetting chance = new SliderSetting(this, "Chance", 100.0F, 1.0F, 100.0F, 1.0F);
    private final SliderSetting maxTargetHurtTime = new SliderSetting(this, "Max target hurt time", 10.0F, 0.0F, 10.0F, 1.0F);
    private final BooleanSetting onlyWhileMoving = new BooleanSetting(this, "Only while moving", false);
    private final BooleanSetting onlyForward = new BooleanSetting(this, "Only forward", false);
    private final BooleanSetting onlyOnGround = new BooleanSetting(this, "Only on ground", false);
    private final BooleanSetting notInWater = new BooleanSetting(this, "Not in water", true);
    private final BooleanSetting onlyFacing = new BooleanSetting(this, "Only facing", false);
    private final BooleanSetting autoReSprint = new BooleanSetting(this, "Auto re-sprint", true)
        .setVisible(() -> this.mode.is("Sprint reset"));
    private final BooleanSetting keepSprint = new BooleanSetting(this, "Keep sprint", false).setVisible(() -> this.mode.is("Sprint reset"));
    private final BooleanSetting inputReset = new BooleanSetting(this, "Input reset", false).setVisible(() -> this.mode.is("Sprint reset"));
    private final BooleanSetting randomDelay = new BooleanSetting(this, "Random delay", false)
        .setVisible(() -> this.mode.is("Sprint reset"));
    private final SliderSetting minDelay = new SliderSetting(this, "Min delay", 50.0F, 0.0F, 500.0F, 10.0F)
        .setVisible(() -> this.mode.is("Sprint reset") && this.randomDelay.getValue());
    private final SliderSetting maxDelay = new SliderSetting(this, "Max delay", 150.0F, 0.0F, 500.0F, 10.0F)
        .setVisible(() -> this.mode.is("Sprint reset") && this.randomDelay.getValue());
    private final BooleanSetting forceSprintHit = new BooleanSetting(this, "Force sprint hit", true)
        .setVisible(() -> this.mode.is("Packet"));
    private final BooleanSetting keepCrits = new BooleanSetting(this, "Keep crits", true).setVisible(() -> this.mode.is("Packet"));
    private final SliderSetting wtapDelay = new SliderSetting(this, "WTap delay", 0.0F, 0.0F, 10.0F, 1.0F)
        .setVisible(() -> this.mode.is("WTap"));
    private final SliderSetting wtapLength = new SliderSetting(this, "WTap length", 1.0F, 1.0F, 10.0F, 1.0F)
        .setVisible(() -> this.mode.is("WTap"));
    private static final float MAX_FACING_ANGLE = 60.0F;
    private boolean resprintPending;
    private int resprintDelayTicks;
    private long resprintTime;
    private int releaseForwardTicks;
    private int wtapDelayTicks;
    private int wtapTicksLeft;
    private boolean sprintKeyHeld;

    public static SprintReset get() {
        return Instance.get(SprintReset.class);
    }

    @Override
    public void onDisable() {
        super.onDisable();
        if (this.sprintKeyHeld) {
            KeyUtil.restore(mc.options.sprintKey);
        }

        this.sprintKeyHeld = false;
        this.resprintPending = false;
        this.resprintDelayTicks = 0;
        this.resprintTime = 0L;
        this.releaseForwardTicks = 0;
        this.wtapDelayTicks = 0;
        this.wtapTicksLeft = 0;
    }

    @EventHandler
    public void onInput(EventMoveInput event) {
        if (this.wtapTicksLeft > 0) {
            if (this.wtapDelayTicks > 0) {
                this.wtapDelayTicks--;
            } else {
                event.setForward(0.0F);
                event.setStrafe(0.0F);
                event.setDirectionalLow(false, false, false, false);
                this.wtapTicksLeft--;
            }
        } else if (this.releaseForwardTicks > 0) {
            if (MoveUtil.isMoving()) {
                event.setForward(0.0F);
            }

            this.releaseForwardTicks--;
        }
    }

    @EventHandler
    public void onAttack(AttackEvent event) {
        if (mc.player != null) {
            if (this.mode.is("Sprint reset") && this.keepSprint.getValue()) {
                mc.player.setSprinting(true);
                mc.options.sprintKey.setPressed(true);
                this.sprintKeyHeld = true;
            } else if (event.getTarget() instanceof LivingEntity) {
                if (!this.onlyWhileMoving.getValue() || MoveUtil.isMoving()) {
                    if (this.shouldReset(event.getTarget())) {
                        if (!(event.getTarget() instanceof LivingEntity entity && entity.hurtTime > this.maxTargetHurtTime.getValue().intValue())
                            )
                         {
                            boolean flag3 = this.mode.is("Packet") && this.forceSprintHit.getValue();
                            if (mc.player.isSprinting() || flag3) {
                                if (ThreadLocalRandom.current().nextInt(100) < this.chance.getValue().intValue()) {
                                    if (this.mode.is("Packet")) {
                                        if (!this.keepCrits.getValue() || !this.canCrit()) {
                                            if (mc.player.isSprinting()) {
                                                mc.player
                                                    .networkHandler
                                                    .sendPacket(new ClientCommandC2SPacket(mc.player, Mode.STOP_SPRINTING));
                                                mc.player
                                                    .networkHandler
                                                    .sendPacket(new ClientCommandC2SPacket(mc.player, Mode.START_SPRINTING));
                                                mc.player
                                                    .networkHandler
                                                    .sendPacket(new ClientCommandC2SPacket(mc.player, Mode.STOP_SPRINTING));
                                            }

                                            mc.player
                                                .networkHandler
                                                .sendPacket(new ClientCommandC2SPacket(mc.player, Mode.START_SPRINTING));
                                            mc.player.setSprinting(true);
                                            mc.player.lastSprinting = true;
                                        }
                                    } else if (this.mode.is("WTap")) {
                                        if (this.wtapTicksLeft <= 0) {
                                            this.wtapDelayTicks = this.wtapDelay.getValue().intValue();
                                            this.wtapTicksLeft = this.wtapLength.getValue().intValue();
                                        }
                                    } else {
                                        mc.player.networkHandler.sendPacket(new ClientCommandC2SPacket(mc.player, Mode.STOP_SPRINTING));
                                        this.resprintPending = true;
                                        if (this.inputReset.getValue()
                                            && mc.player.isOnGround()
                                            && !mc.player.isTouchingWater()
                                            && !mc.player.isInLava()) {
                                            this.releaseForwardTicks = 1;
                                        }

                                        if (this.randomDelay.getValue()) {
                                            double d = Math.min(this.minDelay.getValue(), this.maxDelay.getValue());
                                            double d2 = Math.max(this.minDelay.getValue(), this.maxDelay.getValue());
                                            this.resprintTime = System.currentTimeMillis()
                                                + (long)(d + ThreadLocalRandom.current().nextDouble() * (d2 - d));
                                        } else {
                                            this.resprintDelayTicks = 2;
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    private boolean canCrit() {
        if (mc.player.getAttackCooldownProgress(0.5F) < 0.9F) {
            return false;
        } else {
            return !mc.player.getAbilities().flying
                    && !mc.player.isGliding()
                    && !mc.player.isClimbing()
                    && !mc.player.isInLava()
                    && !mc.player.isSubmergedInWater()
                    && !mc.player.hasVehicle()
                    && !mc.player.hasStatusEffect(StatusEffects.BLINDNESS)
                    && !mc.world.getBlockState(mc.player.getBlockPos()).isOf(Blocks.COBWEB)
                ? !mc.player.isOnGround() && mc.player.fallDistance > 0.0
                : false;
        }
    }

    private boolean shouldReset(Entity entity) {
        if (this.onlyOnGround.getValue() && !mc.player.isOnGround()) {
            return false;
        } else if (!this.notInWater.getValue() || !mc.player.isTouchingWater() && !mc.player.isInLava()) {
            if (!this.onlyForward.getValue()
                || !(mc.player.input.getMovementInput().y <= 0.0F) && mc.player.input.getMovementInput().x == 0.0F) {
                if (this.onlyFacing.getValue() && entity != null) {
                    Vec3d vec = entity.getEntityPos().subtract(mc.player.getEntityPos());
                    float degrees = (float)Math.toDegrees(Math.atan2(-vec.x, vec.z));
                    if (Math.abs(MathHelper.wrapDegrees(degrees - mc.player.getYaw())) > MAX_FACING_ANGLE) {
                        return false;
                    }
                }

                return true;
            } else {
                return false;
            }
        } else {
            return false;
        }
    }

    @EventHandler
    public void onPacket(EventPacket event) {
        if (mc.player != null && this.mode.is("Sprint reset") && this.keepSprint.getValue() && event.isSend()) {
            if (event.getPacket() instanceof ClientCommandC2SPacket clientCommandC2SPacket && clientCommandC2SPacket.getMode() == Mode.STOP_SPRINTING) {
                event.cancel();
                mc.player.setSprinting(true);
            }
        }
    }

    @EventHandler
    public void onTick(EventTick event) {
        if (this.resprintPending && mc.player != null) {
            if (!this.autoReSprint.getValue()) {
                this.resprintPending = false;
            } else if (this.randomDelay.getValue()) {
                if (System.currentTimeMillis() >= this.resprintTime) {
                    this.resprintTime = 0L;
                    mc.player.networkHandler.sendPacket(new ClientCommandC2SPacket(mc.player, Mode.START_SPRINTING));
                    this.resprintPending = false;
                }
            } else if (this.resprintDelayTicks > 0) {
                this.resprintDelayTicks--;
            } else {
                mc.player.networkHandler.sendPacket(new ClientCommandC2SPacket(mc.player, Mode.START_SPRINTING));
                this.resprintPending = false;
            }
        }
    }
}
