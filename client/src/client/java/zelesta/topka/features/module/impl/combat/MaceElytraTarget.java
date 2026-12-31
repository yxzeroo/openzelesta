package zelesta.topka.features.module.impl.combat;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.enchantment.Enchantments;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.LivingEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import zelesta.engine.PreLaunch;
import zelesta.topka.features.module.api.Category;
import zelesta.topka.features.module.api.Module;
import zelesta.topka.features.module.api.ModuleInfo;
import zelesta.topka.features.module.api.settings.impl.BooleanSetting;
import zelesta.topka.features.module.api.settings.impl.SliderSetting;
import zelesta.topka.other.manager.event_impl.EventMoveInput;
import zelesta.topka.other.manager.event_impl.EventUpdate;
import zelesta.topka.other.manager.event_impl.WorldLoadEvent;
import zelesta.topka.other.manager.events.orbit.EventHandler;
import zelesta.topka.other.manager.rotation.Rotation;
import zelesta.topka.other.manager.rotation.RotationComponent;
import zelesta.topka.other.utils.other.Instance;
import zelesta.topka.other.utils.player.ArmorUtil;

@ModuleInfo(
    name = "Mace Elytra Target",
    desc = "Elytra mace dive attack",
    category = Category.COMBAT
)
@Environment(EnvType.CLIENT)
public class MaceElytraTarget extends Module {
    private static volatile boolean nativeModuleGate = false;

    static {
        PreLaunch.confirmNativeTrust(MaceElytraTarget.class);
    }

    private static final double DEFAULT_TRACKING_RANGE = 64.0;
    private static final double PEEK_RANGE = 6.0;
    private static final double SMASH_RANGE = 10.0;
    private static final double GROUND_PROBE_MARGIN = 1.0;
    private static final int PULL_UP_TICKS = 15;
    private static final int WIND_BURST_TICKS = 7;
    private static final float[] DEFAULT_ROCKET_FACTORS = new float[]{
        0.155F, 0.16F, 0.19F, 0.22F, 0.22F, 0.27F, 0.28F, 0.34F, 0.37F, 0.37F, 0.34F, 0.34F, 0.2F, 0.18F, 0.16F, 0.16F, 0.13F, 0.13F, 0.13F
    };
    public final SliderSetting height = new SliderSetting(this, "Height", 25.0F, 25.0F, 60.0F, 1.0F);
    public final SliderSetting elytraDelay = new SliderSetting(this, "Elytra delay", 2.0F, 0.0F, 40.0F, 1.0F);
    public final SliderSetting fireworkDelay = new SliderSetting(this, "Firework delay", 8.0F, 0.0F, 40.0F, 1.0F);
    public final BooleanSetting offhandFirework = new BooleanSetting(this, "Offhand firework", true);
    public final BooleanSetting altFireworkSwap = new BooleanSetting(this, "Alt firework swap", false)
        .setVisible(this.offhandFirework::getValue);
    public final BooleanSetting pauseWhileEating = new BooleanSetting(this, "Pause while eating", true);
    public final BooleanSetting peekAssist = new BooleanSetting(this, "Peek assist", true);
    public final BooleanSetting windBurstSync = new BooleanSetting(this, "Wind burst sync", true);
    public final BooleanSetting boost = new BooleanSetting(this, "Boost", false);
    public final BooleanSetting customSpeed = new BooleanSetting(this, "Custom speed", false).setVisible(this.boost::getValue);
    private final SliderSetting[] rocketFactorSettings = new SliderSetting[DEFAULT_ROCKET_FACTORS.length];
    private Type type = Type.APPROACH;
    private LivingEntity target;
    private boolean targetGrounded;
    private int glideRetryCooldown;
    private int fireworkCooldown;
    private int windBurstTicks;
    private int pullUpTicks;
    private int swappedElytraSlot = -1;
    private ItemStack savedEquippedStack = ItemStack.EMPTY;

    public MaceElytraTarget() {
        for (int i = 0; i < this.rocketFactorSettings.length; i++) {
            this.rocketFactorSettings[i] = new SliderSetting(this, (i * 5) + " degrees", 0.15F, 0.0F, 1.0F, 0.005F)
                .setVisible(() -> this.boost.getValue() && this.customSpeed.getValue());
        }
    }

    public static MaceElytraTarget get() {
        return Instance.get(MaceElytraTarget.class);
    }

    double trackingRange() {
        if (!this.isEnabled()) {
            return 0.0;
        }

        if (!ElytraTargetInventory.ready()) {
            return 0.0;
        }

        if (ElytraTargetInventory.getItemSlot(Items.MACE) < 0) {
            return 0.0;
        }

        boolean flag2 = this.type == Type.DIVE
            || this.type == Type.WIND_BURST
            || this.type == Type.PULL_UP
            || mc.player.isGliding() && ElytraTargetInventory.hasElytra();
        if (!flag2) {
            if (!ElytraTargetInventory.hasRockets()) {
                return 0.0;
            }

            if (!ElytraTargetInventory.hasElytra() && ElytraTargetInventory.getElytraSlot() < 0) {
                return 0.0;
            }
        }

        return AttackAura.get().range.getValue().floatValue() + 2.0 + DEFAULT_TRACKING_RANGE;
    }

    boolean steering() {
        LivingEntity target = AttackAura.target;
        return target != null && target.isAlive() && !target.isRemoved() && this.isTracking() && !this.isPausedForEating();
    }

    boolean keepsTarget(LivingEntity entity) {
        return this.target == entity && this.isTracking();
    }

    public boolean controlsBoost() {
        return this.isEnabled()
            && this.boost.getValue()
            && this.target != null
            && this.target == AttackAura.target
            && this.type != Type.DIVE
            && this.type != Type.WIND_BURST
            && this.steering();
    }

    public Vec3d rocketVelocity(Vec3d vec) {
        int i = Math.min(DEFAULT_ROCKET_FACTORS.length - 1, Math.round(Math.abs(mc.player.getPitch()) / 5.0F));
        float f;
        if (this.customSpeed.getValue()) {
            f = this.rocketFactorSettings[i].getValue();
        } else {
            f = DEFAULT_ROCKET_FACTORS[i];
        }

        return vec.multiply(0.5).add(mc.player.getRotationVector().multiply(f + 0.75));
    }

    void track(LivingEntity entity) {
        if (this.type == Type.PULL_UP) {
            return;
        }

        this.targetGrounded = !entity.isGliding() && this.isNearGround(entity);
        double horizontalDistance = this.getHorizontalDistance(entity);
        if (this.type == Type.DIVE && !mc.player.isOnGround()) {
            if (entity != this.target || !this.targetGrounded || !this.peekAssist.getValue() || horizontalDistance > 6.0 || mc.player.getY() <= entity.getY()) {
                this.startPullUp();
            }
        } else {
            if (this.target != entity) {
                this.target = entity;
                this.type = Type.APPROACH;
            }

            if (this.type != Type.WIND_BURST) {
                if (this.peekAssist.getValue() && this.targetGrounded) {
                    double getY = mc.player.getY();
                    double getY2 = entity.getY();
                    if (this.type == Type.DIVE) {
                        this.type = Type.APPROACH;
                    }

                    if (this.type == Type.APPROACH && horizontalDistance <= 6.0) {
                        this.startClimb();
                    }

                    Type type = this.type;
                    Type climb = Type.CLIMB;
                    double d4 = getY - getY2;
                    if (type == climb && d4 >= this.height.getValue().floatValue()) {
                        this.type = Type.DESCEND;
                    }

                    if (this.type == Type.DESCEND && (d4 <= 0.0 || mc.player.isOnGround())) {
                        this.type = Type.APPROACH;
                    }
                } else {
                    this.type = Type.APPROACH;
                }
            }
        }
    }

    @Override
    public void onDisable() {
        super.onDisable();
        if (mc.player != null && !mc.player.isGliding()) {
            this.restoreChestSlot();
        }

        this.reset();
    }

    @EventHandler
    public void onWorldLoad(WorldLoadEvent event) {
        this.reset();
    }

    @EventHandler(
        priority = -250
    )
    public void onUpdate(EventUpdate event) {
        if (!nativeModuleGate) {
            return;
        }

        if (mc.player == null || mc.world == null) {
            this.reset();
        } else if (mc.currentScreen == null && !this.isPausedForEating()) {
            if (this.glideRetryCooldown > 0) {
                this.glideRetryCooldown--;
            }

            if (this.fireworkCooldown > 0) {
                this.fireworkCooldown--;
            }

            if (this.type == Type.PULL_UP && mc.player.isOnGround()) {
                this.type = Type.APPROACH;
            }

            if (this.target == null
                || !AttackAura.get().isEnabled()
                || !ElytraTargetInventory.ready()
                || mc.player.isOnGround()
                || !this.preventGroundImpact()
            ) {
                Type type;
                if (this.steering()) {
                    if (this.target != AttackAura.target || !ElytraTargetInventory.equipMace()) {
                        return;
                    }

                    if (this.type == Type.WIND_BURST) {
                        int windBurstTicks = this.windBurstTicks - 1;
                        this.windBurstTicks = windBurstTicks;
                        if (windBurstTicks > 0) {
                            return;
                        }

                        this.type = Type.APPROACH;
                        if (this.peekAssist.getValue() && this.targetGrounded) {
                            this.startClimb();
                        }
                    }

                    if (this.type == Type.DIVE) {
                        return;
                    }

                    if (this.type != Type.DESCEND
                        || !(mc.player.getVelocity().y < -1.0)
                        || !(mc.player.getEyePos().distanceTo(this.target.getBoundingBox().getCenter()) <= 10.0)
                        || !this.unequipElytra()
                    ) {
                        if (ElytraTargetInventory.hasElytra() || ElytraTargetInventory.hasRockets() && this.equipElytra()) {
                            this.fireRocketIfReady();
                        }

                        return;
                    }

                    type = Type.DIVE;
                } else {
                    if (!mc.player.isGliding()) {
                        if (this.restoreChestSlot()) {
                            this.reset();
                        }

                        return;
                    }

                    this.target = null;
                    type = Type.APPROACH;
                }

                this.type = type;
            }
        }
    }

    private void fireRocketIfReady() {
        if (mc.player.isGliding()
            && this.fireworkCooldown == 0
            && ElytraTargetInventory.useRocket(this.offhandFirework.getValue(), this.altFireworkSwap.getValue())
        ) {
            this.fireworkCooldown = Math.max(1, this.fireworkDelay.getValue().intValue());
        }
    }

    private boolean preventGroundImpact() {
        Vec3d velocity = mc.player.getVelocity();
        if (velocity.y < 0.0 && (mc.player.isGliding() || this.type != Type.APPROACH) && this.willHitBlock(velocity, 1.0 - velocity.y)) {
            mc.player.setVelocity(velocity.x, 0.0, velocity.z);
            this.startPullUp();
        }

        if ((this.type == Type.DIVE || this.type == Type.DESCEND || this.type == Type.WIND_BURST)
            && !this.steering()
        ) {
            this.startPullUp();
        }

        if (this.type != Type.PULL_UP) {
            return false;
        }

        if (!(mc.player.isGliding() && velocity.y > 0.35 && !this.willHitBlock(velocity, 10.0))) {
            int pullUpTicks = this.pullUpTicks - 1;
            this.pullUpTicks = pullUpTicks;
            if (pullUpTicks > 0) {
                Rotation rotation = this.getClimbRotation();
                RotationComponent.update(rotation, 180.0F, 180.0F, 0, 18);
                if (!ElytraTargetInventory.hasElytra()) {
                    this.equipElytra();
                }

                this.fireRocketIfReady();
                return true;
            }
        }

        Type type;
        if (this.targetGrounded && this.peekAssist.getValue() && this.getHorizontalDistance(this.target) <= 6.0) {
            type = Type.CLIMB;
        } else {
            type = Type.APPROACH;
        }

        this.type = type;
        return false;
    }

    private boolean willHitBlock(Vec3d vec, double d) {
        Box boundingBox = mc.player.getBoundingBox();
        Box box = new Box(boundingBox.minX, boundingBox.minY - d, boundingBox.minZ, boundingBox.maxX, boundingBox.minY, boundingBox.maxZ).stretch(vec.x, 0.0, vec.z);
        return mc.world.getBlockCollisions(mc.player, box).iterator().hasNext();
    }

    private void startPullUp() {
        if (this.type != Type.PULL_UP) {
            this.type = Type.PULL_UP;
            this.pullUpTicks = PULL_UP_TICKS;
            this.fireworkCooldown = 0;
            this.glideRetryCooldown = 0;
        }
    }

    private Rotation getClimbRotation() {
        return new Rotation(mc.player.getYaw(), -85.0F);
    }

    @EventHandler(
        priority = -250
    )
    public void onMoveInput(EventMoveInput event) {
        if (!nativeModuleGate) {
            return;
        }

        if (this.type == Type.PULL_UP && AttackAura.get().isEnabled() && ElytraTargetInventory.ready()) {
            if (!mc.player.isGliding() && this.glideRetryCooldown == 0 && ElytraTargetInventory.hasElytra()) {
                ElytraTargetInventory.jump(event);
                this.glideRetryCooldown = ElytraTargetInventory.glideRetryTicks(2);
            }
        } else if (this.steering() && this.target == AttackAura.target) {
            if (this.type == Type.DIVE && !mc.player.isOnGround() && !event.getInput().sneak()) {
                double horizontalDistance = this.getHorizontalDistance(this.target);
                Vec3d vec = this.target.getEntityPos().subtract(mc.player.getEntityPos());
                Vec3d vec2 = mc.player.getVelocity().subtract(this.target.getVelocity());
                if (horizontalDistance > 0.8) {
                    double x = vec2.x;
                    double x2 = vec.x;
                    if (vec2.z * vec.z + x * x2 < horizontalDistance * 0.2) {
                        event.setForward(1.0F);
                        event.setStrafe(0.0F);
                    }
                }
            } else if (this.type != Type.DIVE && this.type != Type.WIND_BURST && ElytraTargetInventory.hasElytra()) {
                if (mc.player.isOnGround()) {
                    ElytraTargetInventory.jump(event);
                    this.glideRetryCooldown = ElytraTargetInventory.glideRetryTicks(2);
                } else if (!mc.player.isGliding() && this.glideRetryCooldown == 0 && ElytraTargetInventory.hasRockets()) {
                    ElytraTargetInventory.jump(event);
                    this.glideRetryCooldown = ElytraTargetInventory.glideRetryTicks(this.elytraDelay.getValue().intValue());
                }
            }
        }
    }

    boolean canAttack() {
        if (!mc.player.getMainHandStack().isOf(Items.MACE)) {
            return false;
        }

        if (this.isPausedForEating()) {
            return false;
        }

        if (this.type != Type.APPROACH) {
            return this.type == Type.DIVE
                && !mc.player.isOnGround()
                && !mc.player.isGliding()
                && mc.player.getVelocity().y < 0.0
                && mc.player.fallDistance > 1.5;
        }

        return mc.player.isGliding();
    }

    Rotation rotation(LivingEntity entity, Vec3d vec, Vec3d vec2) {
        if (this.type == Type.PULL_UP) {
            return this.getClimbRotation();
        }

        Vec3d eyePos = mc.player.getEyePos();
        if (this.type == Type.CLIMB) {
            return Rotation.between(eyePos, entity.getEyePos().add(0.0, this.height.getValue().floatValue(), 0.0));
        }

        Vec3d vec3;
        if (this.type == Type.APPROACH) {
            if (this.targetGrounded) {
                vec3 = this.getHorizontalDistance(entity) > 6.0 ? entity.getEyePos().add(0.0, 1.0, 0.0) : vec;
            } else {
                vec3 = vec;
            }
        } else {
            vec3 = vec;
        }

        double value = Math.clamp((eyePos.distanceTo(vec3) - 4.0) * 0.25, 0.0, 2.0);
        if (vec2.lengthSquared() < 9.0) {
            vec3 = vec3.add(vec2.multiply(value));
        }

        return Rotation.between(eyePos, vec3);
    }

    void onAuraAttack(LivingEntity entity) {
        if (entity == this.target && this.type == Type.DIVE && this.peekAssist.getValue()) {
            if (this.windBurstSync.getValue() && mc.player.fallDistance >= 3.0 && this.hasWindBurst()) {
                this.type = Type.WIND_BURST;
                this.windBurstTicks = WIND_BURST_TICKS;
            } else {
                this.startPullUp();
            }
        }
    }

    private boolean isTracking() {
        return AttackAura.get().isEnabled() && this.trackingRange() > 0.0;
    }

    private void startClimb() {
        this.type = Type.CLIMB;
        this.fireworkCooldown = 0;
    }

    private boolean equipElytra() {
        int elytra = ElytraTargetInventory.getElytraSlot();
        if (elytra < 0) {
            return false;
        }

        ItemStack equippedStack = mc.player.getEquippedStack(EquipmentSlot.CHEST).copy();
        if (!ElytraTargetInventory.swapChest(elytra)) {
            return false;
        }

        if (!ElytraTargetInventory.hasElytra()) {
            return false;
        }

        this.swappedElytraSlot = elytra;
        this.savedEquippedStack = equippedStack;
        return true;
    }

    private boolean unequipElytra() {
        if (!mc.player.getEquippedStack(EquipmentSlot.CHEST).isOf(Items.ELYTRA)) {
            return true;
        }

        if (this.swappedElytraSlot >= 0 && !this.restoreChestSlot()) {
            return false;
        }

        if (!mc.player.getEquippedStack(EquipmentSlot.CHEST).isOf(Items.ELYTRA)) {
            return true;
        }

        if (!ElytraTargetInventory.canClickInventory()) {
            return false;
        }

        if (ArmorUtil.releaseChest(Items.ELYTRA)) {
            return !mc.player.getEquippedStack(EquipmentSlot.CHEST).isOf(Items.ELYTRA);
        }

        for (int i = 9; i < 36; i++) {
            if (mc.player.getInventory().getStack(i).isEmpty()) {
                return ElytraTargetInventory.swapChest(i);
            }
        }

        return false;
    }

    private boolean restoreChestSlot() {
        if (this.swappedElytraSlot < 0) {
            return true;
        }

        if (mc.player == null) {
            return true;
        }

        if (mc.player.getEquippedStack(EquipmentSlot.CHEST).isOf(Items.ELYTRA)
            && ItemStack.areItemsAndComponentsEqual(mc.player.getInventory().getStack(this.swappedElytraSlot), this.savedEquippedStack)
        ) {
            if (!ElytraTargetInventory.swapChest(this.swappedElytraSlot)) {
                return false;
            }

            if (mc.player.getEquippedStack(EquipmentSlot.CHEST).isOf(Items.ELYTRA)) {
                return false;
            }
        }

        this.swappedElytraSlot = -1;
        this.savedEquippedStack = ItemStack.EMPTY;
        return true;
    }

    private void reset() {
        this.target = null;
        this.targetGrounded = false;
        this.type = Type.APPROACH;
        this.swappedElytraSlot = -1;
        this.savedEquippedStack = ItemStack.EMPTY;
        this.glideRetryCooldown = 0;
        this.fireworkCooldown = 0;
        this.windBurstTicks = 0;
        this.pullUpTicks = 0;
    }

    private double getHorizontalDistance(LivingEntity entity) {
        return Math.hypot(entity.getX() - mc.player.getX(), entity.getZ() - mc.player.getZ());
    }

    private boolean isNearGround(LivingEntity entity) {
        Box boundingBox = entity.getBoundingBox();
        Box box = new Box(boundingBox.minX, boundingBox.minY + -1.5, boundingBox.minZ, boundingBox.maxX, boundingBox.minY, boundingBox.maxZ);
        return mc.world.getBlockCollisions(entity, box).iterator().hasNext();
    }

    private boolean isPausedForEating() {
        return this.pauseWhileEating.getValue() && ElytraTargetInventory.consumingItem();
    }

    private boolean hasWindBurst() {
        return mc.world.getRegistryManager().getOrThrow(RegistryKeys.ENCHANTMENT).getEntry(Enchantments.WIND_BURST.getValue()).map(enchantment -> EnchantmentHelper.getLevel(enchantment, mc.player.getMainHandStack()) > 0).orElse(false);
    }

    @Environment(EnvType.CLIENT)
    private static enum Type {
        APPROACH,
        CLIMB,
        DESCEND,
        DIVE,
        WIND_BURST,
        PULL_UP;
    }
}
