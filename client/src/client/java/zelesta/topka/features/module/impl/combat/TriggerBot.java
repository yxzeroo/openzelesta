package zelesta.topka.features.module.impl.combat;

import java.util.Iterator;
import java.util.Optional;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.decoration.ArmorStandEntity;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.passive.AnimalEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.AxeItem;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.network.packet.c2s.play.PlayerActionC2SPacket;
import net.minecraft.network.packet.c2s.play.PlayerActionC2SPacket.Action;
import net.minecraft.network.packet.c2s.play.PlayerInteractItemC2SPacket;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.HitResult.Type;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;
import net.minecraft.world.RaycastContext.FluidHandling;
import net.minecraft.world.RaycastContext.ShapeType;
import zelesta.engine.Client;
import zelesta.engine.PreLaunch;
import zelesta.topka.features.module.api.Category;
import zelesta.topka.features.module.api.Module;
import zelesta.topka.features.module.api.ModuleInfo;
import zelesta.topka.features.module.api.settings.impl.BooleanSetting;
import zelesta.topka.features.module.api.settings.impl.ModeSetting;
import zelesta.topka.features.module.api.settings.impl.SliderSetting;
import zelesta.topka.inject.MinecraftClientAccessor;
import zelesta.topka.other.manager.event_impl.EventUpdate;
import zelesta.topka.other.manager.events.orbit.EventHandler;
import zelesta.topka.other.utils.aura.CombatUtil;
import zelesta.topka.other.utils.other.Instance;
import zelesta.topka.other.utils.other.TimerUtil;

@ModuleInfo(
    name = "TriggerBot",
    desc = "Auto-attacks crosshair",
    category = Category.COMBAT
)
@Environment(EnvType.CLIENT)
public class TriggerBot extends Module {
    private static volatile boolean nativeModuleGate = false;

    static {
        PreLaunch.confirmNativeTrust(TriggerBot.class);
    }

    private static final float FULL_COOLDOWN = 0.999F;
    private static final float CRIT_COOLDOWN = 0.93F;
    private static final double COOLDOWN_LOOKAHEAD_TICKS = 1.5;
    private static final double MAX_CRIT_VELOCITY_Y = 0.1;
    private static final double JUMP_HEADROOM = 0.5;
    public SliderSetting attackRange = new SliderSetting(this, "Attack range", 3.0F, 2.5F, 5.0F, 0.1F);
    public SliderSetting preRange = new SliderSetting(this, "Detection range", 1.0F, 0.0F, 3.0F, 0.1F);
    public BooleanSetting player = new BooleanSetting(this, "Attack players", true);
    public BooleanSetting golyPlayer = new BooleanSetting(this, "Attack unarmored players", true);
    public BooleanSetting mobs = new BooleanSetting(this, "Attack mobs", false);
    public BooleanSetting animals = new BooleanSetting(this, "Attack animals", false);
    public BooleanSetting invisible = new BooleanSetting(this, "Attack invisible", true);
    public BooleanSetting friend = new BooleanSetting(this, "Attack friends", false);
    public ModeSetting typeSprint = new ModeSetting(this, "Sprint mode", "Packet", "Silent", "Legit");
    public BooleanSetting smartCrit = new BooleanSetting(this, "Smart crits", true);
    public BooleanSetting hitOfBlock = new BooleanSetting(this, "Hit through blocks", false);
    public BooleanSetting nohitead = new BooleanSetting(this, "Do not hit while eating", false);
    public BooleanSetting pauseContainer = new BooleanSetting(this, "Do not hit if container is open", false);
    public BooleanSetting requireWeapon = new BooleanSetting(this, "Require weapon", false);
    public BooleanSetting onlyCrits = new BooleanSetting(this, "Only crits", false);
    public BooleanSetting customCooldown = new BooleanSetting(this, "Custom cooldown", false);
    public SliderSetting cooldownPercent = new SliderSetting(this, "Cooldown threshold", 100.0F, 0.0F, 100.0F, 5.0F)
        .setVisible(this.customCooldown::getValue);
    public ModeSetting mode = new ModeSetting(this, "Trigger mode", "Aura", "Hidden");
    public SliderSetting hiddenDelay = new SliderSetting(this, "Click delay", 500.0F, 100.0F, 5000.0F, 100.0F)
        .setVisible(() -> this.mode.is("Hidden"));
    private final TimerUtil timerUtil = new TimerUtil();
    private boolean sprintStopRequested;
    public static LivingEntity lastShieldBreakTarget = null;
    public static long lastShieldBreakTime = 0L;

    public static TriggerBot get() {
        return Instance.get(TriggerBot.class);
    }

    public boolean isSprintPaused() {
        return this.isEnabled() && this.sprintStopRequested;
    }

    @Override
    public void onDisable() {
        super.onDisable();
        this.sprintStopRequested = false;
    }

    @EventHandler
    public void onUpdate(EventUpdate event) {
        if (!nativeModuleGate) {
            return;
        }

        this.sprintStopRequested = false;
        if (mc.player == null || mc.world == null || mc.interactionManager == null) {
            return;
        }

        if (this.mode.is("Hidden")) {
            this.attackWhileHeld();
        } else if (this.canAttack()) {
            LivingEntity livingEntity = this.raycastTarget(this.attackRange.getValue() + this.preRange.getValue());
            if (livingEntity != null) {
                boolean flag2 = CombatUtil.canCritEnvironment()
                    && nativeCritCheck((float)mc.player.fallDistance, mc.player.isOnGround(), mc.player.isTouchingWater(), mc.player.isClimbing(), mc.player.hasVehicle()) > 0.5F;
                if (this.typeSprint.is("Silent") && (flag2 || this.isFallingForCrit()) && this.isCooldownReady(true, 1.5F)) {
                    this.sprintStopRequested = true;
                    if (mc.player.isSprinting()) {
                        mc.player.setSprinting(false);
                        return;
                    }
                }

                if (this.raycastTarget(this.attackRange.getValue().floatValue()) == livingEntity) {
                    boolean flag3 = mc.player.getMainHandStack().isOf(Items.MACE) && !mc.player.isOnGround() && mc.player.fallDistance > COOLDOWN_LOOKAHEAD_TICKS;
                    if (flag3 || this.isCooldownReady(flag2, 0.5F) && !this.isWaitingForCrit(flag2)) {
                        this.attack(livingEntity, flag2);
                    }
                }
            }
        }
    }

    private void attackWhileHeld() {
        if (mc.currentScreen == null && mc.options.attackKey.isPressed() && this.timerUtil.isReached(this.hiddenDelay.getValue().longValue())) {
            ((MinecraftClientAccessor)mc).zelesta$doAttack();
            this.timerUtil.reset();
        }
    }

    private boolean canAttack() {
        return mc.player.isAlive()
            && !mc.player.isSpectator()
            && (!this.nohitead.getValue() || !mc.player.isUsingItem())
            && (!this.pauseContainer.getValue() || mc.currentScreen == null)
            && (!this.requireWeapon.getValue() || this.isHoldingWeapon());
    }

    private static float nativeCooldownCheck(float f, float f2) {
        return PreLaunch.invokeNativeF2(39960, f, f2);
    }

    private static float nativeCritCheck(float f, boolean flag2, boolean flag3, boolean flag4, boolean flag5) {
        return (Float)PreLaunch.invokeNative0(39961, f, flag2, flag3, flag4, flag5);
    }

    private boolean isCooldownReady(boolean flag2, float f) {
        float attackCooldownProgress = mc.player.getAttackCooldownProgress(f);
        if (this.customCooldown.getValue()) {
            return nativeCooldownCheck(attackCooldownProgress, Math.min(this.cooldownPercent.getValue(), 99.9F)) > 0.5F;
        }

        return attackCooldownProgress >= (flag2 ? CRIT_COOLDOWN : FULL_COOLDOWN);
    }

    private boolean isFallingForCrit() {
        return CombatUtil.canCritEnvironment() && !mc.player.isOnGround() && mc.player.getVelocity().y < MAX_CRIT_VELOCITY_Y;
    }

    private boolean isWaitingForCrit(boolean flag2) {
        return !flag2
            && (this.onlyCrits.getValue() || this.smartCrit.getValue() && CombatUtil.canCritEnvironment() && (!mc.player.isOnGround() || mc.options.jumpKey.isPressed() && mc.world.isSpaceEmpty(mc.player, mc.player.getBoundingBox().offset(0.0, JUMP_HEADROOM, 0.0))));
    }

    private void attack(LivingEntity entity, boolean flag2) {
        if (flag2 && mc.player.isSprinting() && this.typeSprint.is("Packet")) {
            mc.player.setSprinting(false);
            mc.player.sendSprintingPacket();
        }

        Hand hand;
        if (mc.player.isBlocking()) {
            hand = mc.player.getActiveHand();
            if (hand != null) {
                mc.getNetworkHandler().sendPacket(new PlayerActionC2SPacket(Action.RELEASE_USE_ITEM, BlockPos.ORIGIN, Direction.DOWN));
            }
        } else {
            hand = null;
        }

        int selectedSlot = mc.player.getInventory().getSelectedSlot();
        int slot;
        if (entity instanceof PlayerEntity) {
            if (entity.isBlocking()) {
                slot = this.getAxeSlot();
                if (slot != -1) {
                    mc.player.getInventory().setSelectedSlot(slot);
                    lastShieldBreakTarget = entity;
                    lastShieldBreakTime = System.currentTimeMillis();
                }
            } else {
                slot = -1;
            }
        } else {
            slot = -1;
        }

        mc.interactionManager.attackEntity(mc.player, entity);
        mc.player.swingHand(Hand.MAIN_HAND);
        if (slot != -1) {
            mc.player.getInventory().setSelectedSlot(selectedSlot);
        }

        if (hand != null) {
            mc.getNetworkHandler().sendPacket(new PlayerInteractItemC2SPacket(hand, 0, mc.player.getYaw(), mc.player.getPitch()));
        }
    }

    private int getAxeSlot() {
        for (int i = 0; i < 9; i++) {
            if (mc.player.getInventory().getStack(i).getItem() instanceof AxeItem) {
                return i;
            }
        }

        return -1;
    }

    private boolean isHoldingWeapon() {
        ItemStack mainHandStack = mc.player.getMainHandStack();
        return mainHandStack.contains(DataComponentTypes.WEAPON) || mainHandStack.getItem() instanceof AxeItem;
    }

    private LivingEntity raycastTarget(double d) {
        Vec3d eyePos = mc.player.getEyePos();
        Vec3d pos = eyePos.add(mc.player.getRotationVec(1.0F).multiply(d));
        Box expand = new Box(eyePos, pos).expand(1.0);
        Vec3d end = pos;
        double d2 = d * d;
        Entity entity = null;

        for (Entity otherEntity : mc.world.getOtherEntities(
            mc.player,
            expand,
            entity2 -> entity2 instanceof LivingEntity && entity2.isAlive() && !entity2.isSpectator() && entity2.canHit()
        )) {
            Box box = otherEntity.getBoundingBox().expand(otherEntity.getTargetingMargin());
            Optional optional = box.contains(eyePos) ? Optional.of(eyePos) : box.raycast(eyePos, pos);
            if (!optional.isEmpty()) {
                double squaredDistanceTo = eyePos.squaredDistanceTo((Vec3d)optional.get());
                if (squaredDistanceTo <= d2) {
                    end = (Vec3d)optional.get();
                    d2 = squaredDistanceTo;
                    entity = otherEntity;
                }
            }
        }

        if (!(entity instanceof LivingEntity entity3)) {
            return null;
        }

        if (!this.isValidTarget(entity3)) {
            return null;
        }

        if (this.hitOfBlock.getValue()) {
            return entity3;
        }

        if (mc.world.raycast(new RaycastContext(eyePos, end, ShapeType.OUTLINE, FluidHandling.NONE, mc.player)).getType() == Type.MISS) {
            return entity3;
        }

        return null;
    }

    private boolean isValidTarget(LivingEntity entity) {
        if (entity instanceof ArmorStandEntity) {
            return false;
        }

        if (entity.isInvisible() && !this.invisible.getValue()) {
            return false;
        }

        if (entity instanceof PlayerEntity player) {
            return this.player.getValue()
                && !player.isCreative()
                && !AntiBot.isBot(player)
                && (!Client.get().friendManager().isFriend(player.getName().getString()) || this.friend.getValue())
                && (player.getArmorVisibility() > 0.0F || this.golyPlayer.getValue());
        }

        return entity instanceof AnimalEntity ? this.animals.getValue() : !(entity instanceof MobEntity) || this.mobs.getValue();
    }

}
