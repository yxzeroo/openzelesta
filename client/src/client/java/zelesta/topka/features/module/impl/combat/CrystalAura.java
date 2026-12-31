package zelesta.topka.features.module.impl.combat;

import java.util.Iterator;
import java.util.concurrent.ThreadLocalRandom;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.block.Block;
import net.minecraft.block.Blocks;
import net.minecraft.entity.Entity;
import net.minecraft.entity.decoration.EndCrystalEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Items;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;
import zelesta.engine.PreLaunch;
import zelesta.topka.features.module.api.Category;
import zelesta.topka.features.module.api.Module;
import zelesta.topka.features.module.api.ModuleInfo;
import zelesta.topka.features.module.api.settings.impl.BooleanSetting;
import zelesta.topka.features.module.api.settings.impl.SliderSetting;
import zelesta.topka.other.manager.event_impl.EventUpdate;
import zelesta.topka.other.manager.event_impl.WorldLoadEvent;
import zelesta.topka.other.manager.events.orbit.EventHandler;
import zelesta.topka.other.utils.math.StopWatchShadow;
import zelesta.topka.other.utils.other.Instance;
import zelesta.topka.other.utils.player.ExplosionUtil;
import zelesta.topka.other.utils.player.TargetPlaceUtil;

@ModuleInfo(
    name = "Crystal Aura",
    desc = "Auto end crystals",
    category = Category.COMBAT
)
@Environment(EnvType.CLIENT)
public class CrystalAura extends Module {
    private static volatile boolean nativeModuleGate = false;

    static {
        PreLaunch.confirmNativeTrust(CrystalAura.class);
    }

    private final BlastProfile blastProfile = new BlastProfile(this);
    private final CrystalActions crystalActions = new CrystalActions(this, this.blastProfile);
    private final BlastTargets blastTargets = new BlastTargets(this);
    private final BlastSafety blastSafety = new BlastSafety(this, 8.0F);
    private static final int CRYSTAL_SEARCH_RADIUS = 4;
    private static final int OBSIDIAN_SEARCH_RADIUS = 2;
    private static final int AURA_ATTACK_LOOKAHEAD_TICKS = 3;
    private static final double TARGET_SWITCH_MARGIN = 1.0;
    private final SliderSetting range = new SliderSetting(this, "Range", 5.0F, 1.0F, 10.0F, 0.5F);
    private final SliderSetting placeDelayMs = new SliderSetting(this, "Place delay (ms)", 50.0F, 0.0F, 1000.0F, 25.0F);
    private final SliderSetting breakDelayMs = new SliderSetting(this, "Break delay (ms)", 50.0F, 0.0F, 1000.0F, 25.0F);
    private final BooleanSetting aimAtBlock = new BooleanSetting(this, "Aim at block", true);
    private final SliderSetting enemyRange = new SliderSetting(this, "Enemy range", 8.0F, 1.0F, 15.0F, 0.5F);
    private final BooleanSetting onlyObsidian = new BooleanSetting(this, "Only obsidian", false);
    private final SliderSetting minDamage = new SliderSetting(this, "Min damage", 4.0F, 1.0F, 20.0F, 0.5F);
    private final BooleanSetting facePlace = new BooleanSetting(this, "Face place", true);
    private final SliderSetting facePlaceHp = new SliderSetting(this, "Face place HP", 8.0F, 1.0F, 36.0F, 0.5F)
        .setVisible(this.facePlace::getValue);
    private final SliderSetting facePlaceDamage = new SliderSetting(this, "Face place damage", 1.5F, 0.0F, 20.0F, 0.5F)
        .setVisible(this.facePlace::getValue);
    private final BooleanSetting placeFromOffhand = new BooleanSetting(this, "Place from offhand", false);
    private final BooleanSetting autoObsidian = new BooleanSetting(this, "Auto obsidian", true);
    private final SliderSetting delayJitterMs = new SliderSetting(this, "Delay jitter (ms)", 0.0F, 0.0F, 150.0F, 5.0F);
    private final StopWatchShadow stopWatchShadow = new StopWatchShadow();
    private final StopWatchShadow breakTimer = new StopWatchShadow();
    private BlockPos placePos;
    private long placeJitterMs;
    private long breakJitterMs;

    public static CrystalAura get() {
        return Instance.get(CrystalAura.class);
    }

    PlayerEntity currentTarget() {
        if (!this.isEnabled()) {
            return null;
        }

        if (mc.player != null) {
            return mc.world == null ? null : this.blastTargets.find(this.enemyRange.getValue());
        }

        return null;
    }

    @EventHandler
    public void update(EventUpdate event) {
        if (!nativeModuleGate || this.blastSafety.paused() || AntiAnchor.get().isShielding()) {
            return;
        }

        PlayerEntity currentTarget = this.currentTarget();
        if (currentTarget == null || this.isAuraAboutToAttack()) {
            return;
        }

        if (this.crystalActions.breaking()
            && this.breakTimer.getTime() >= this.blastProfile.delay(this.breakDelayMs.getValue().longValue() + this.breakJitterMs)
        ) {
            EndCrystalEntity endCrystalEntity = this.pickBestCrystal(currentTarget);
            if (endCrystalEntity != null) {
                if (!this.crystalActions.attack(endCrystalEntity, this.aimAtBlock.getValue())) {
                    return;
                }

                this.breakTimer.reset();
                this.breakJitterMs = this.randomJitter();
                if (this.blastProfile.singleAction() || endCrystalEntity.isAlive()) {
                    return;
                }
            }
        }

        if (!this.crystalActions.placing()
            || this.stopWatchShadow.getTime() < this.blastProfile.delay(this.placeDelayMs.getValue().longValue() + this.placeJitterMs)
        ) {
            return;
        }

        boolean flag = this.placeFromOffhand.getValue() && mc.player.getOffHandStack().isOf(Items.END_CRYSTAL);
        int slot = flag ? -1 : TargetPlaceUtil.findHotbarSlot(Items.END_CRYSTAL);
        if (flag || slot != -1) {
            BlockPos bestPlacePos = this.pickBestPlacePos(currentTarget);
            this.placePos = bestPlacePos;
            if (bestPlacePos != null) {
                BlockHitResult blockHitResult = this.createInteractHit(bestPlacePos);
                if (blockHitResult != null && this.blastProfile.aim(blockHitResult, this.aimAtBlock.getValue()) && this.placeCrystal(blockHitResult, slot, flag)) {
                    this.restartPlaceTimer();
                }
            } else {
                this.placeSupportObsidian(currentTarget);
            }
        }
    }

    private BlockHitResult createInteractHit(BlockPos pos) {
        if (this.blastProfile.singleAction()) {
            return this.blastProfile.interact(pos);
        }

        return new BlockHitResult(pos.toCenterPos().add(0.0, 0.5, 0.0), Direction.UP, pos, false);
    }

    private void restartPlaceTimer() {
        this.stopWatchShadow.reset();
        this.placeJitterMs = this.randomJitter();
    }

    private boolean isAuraAboutToAttack() {
        AttackAura attackAura = AttackAura.get();
        return attackAura.isEnabled() && attackAura.canAttackIn(AttackAura.target, AURA_ATTACK_LOOKAHEAD_TICKS);
    }

    private void placeSupportObsidian(PlayerEntity player) {
        if (this.autoObsidian.getValue()) {
            int hotbarSlot = TargetPlaceUtil.findHotbarSlot(Items.OBSIDIAN);
            if (hotbarSlot != -1) {
                BlockHitResult blockHitResult = this.searchObsidianPlacement(player);
                if (blockHitResult != null && this.blastProfile.aim(blockHitResult, this.aimAtBlock.getValue()) && TargetPlaceUtil.place(blockHitResult, hotbarSlot, true)) {
                    this.restartPlaceTimer();
                }
            }
        }
    }

    @EventHandler
    public void onWorldLoad(WorldLoadEvent event) {
        this.resetTimers();
    }

    private long randomJitter() {
        long longValue = this.delayJitterMs.getValue().longValue();
        return longValue <= 0L ? 0L : ThreadLocalRandom.current().nextLong(longValue + 1L);
    }

    private boolean placeCrystal(BlockHitResult blockHitResult, int slot, boolean flag) {
        if (!flag) {
            return TargetPlaceUtil.place(blockHitResult, slot, true);
        }

        boolean accepted = mc.interactionManager.interactBlock(mc.player, Hand.OFF_HAND, blockHitResult).isAccepted();
        if (!accepted) {
            return accepted;
        }

        mc.player.swingHand(Hand.OFF_HAND);
        return accepted;
    }

    private EndCrystalEntity pickBestCrystal(PlayerEntity player) {
        float requiredDamage = this.requiredDamage(player);
        EndCrystalEntity endCrystalEntity = null;

        for (EndCrystalEntity endCrystalEntity2 : mc.world.getEntitiesByClass(
            EndCrystalEntity.class,
            mc.player.getBoundingBox().expand(this.crystalActions.range()),
            Entity::isAlive
        )) {
            if (this.crystalActions.eligible(endCrystalEntity2)) {
                Vec3d entityPos = endCrystalEntity2.getEntityPos();
                float f2 = ExplosionUtil.damage(entityPos, 6.0F, player, null);
                if (!(f2 < requiredDamage) && this.blastSafety.crystal(entityPos)) {
                    endCrystalEntity = endCrystalEntity2;
                    requiredDamage = f2;
                }
            }
        }

        return endCrystalEntity;
    }

    private BlockPos pickBestPlacePos(PlayerEntity player) {
        float range = this.range.getValue();
        float range2 = this.range.getValue();
        Vec3d eyePos = mc.player.getEyePos();
        float requiredDamage = this.requiredDamage(player);
        BlockPos blockPos = this.placePos;
        double d = range2 * range;
        double d2 = blockPos == null ? -1.0 : this.getPlacementDamage(this.placePos, player, eyePos, d);
        BlockPos blockPos3 = player.getBlockPos();
        double d3 = 0.0;
        BlockPos immutable = null;

        for (BlockPos pos : BlockPos.iterate(blockPos3.add(-4, -2, -4), blockPos3.add(4, 1, 4))) {
            double placementDamage = this.getPlacementDamage(pos, player, eyePos, d);
            if (!(placementDamage < requiredDamage) && !(placementDamage <= d3)) {
                d3 = placementDamage;
                immutable = pos.toImmutable();
            }
        }

        return d2 >= requiredDamage && d2 >= d3 - 1.0 ? this.placePos : immutable;
    }

    private double getPlacementDamage(BlockPos pos, PlayerEntity player, Vec3d vec, double d) {
        if (!this.isCrystalBase(mc.world.getBlockState(pos).getBlock())) {
            return -1.0;
        }

        if (!mc.world.getBlockState(pos.up()).isAir()) {
            return -1.0;
        }

        Vec3d vec2 = pos.toCenterPos().add(0.0, 0.5, 0.0);
        if (vec.squaredDistanceTo(vec2) > d) {
            return -1.0;
        }

        if (!this.blastProfile.reachable(this.createInteractHit(pos), this.range.getValue().floatValue())) {
            return -1.0;
        }

        if (!CrystalActions.fits(pos)) {
            return -1.0;
        }

        if (this.blastSafety.crystal(vec2)) {
            return ExplosionUtil.damage(vec2, 6.0F, player, null);
        }

        return -1.0;
    }

    private BlockHitResult searchObsidianPlacement(PlayerEntity player) {
        float range = this.range.getValue();
        float range2 = this.range.getValue();
        float requiredDamage = this.requiredDamage(player);
        BlockPos blockPos = player.getBlockPos();
        BlockHitResult blockHitResult = null;
        double d = 0.0;

        for (BlockPos pos : BlockPos.iterate(blockPos.add(-2, -1, -2), blockPos.add(2, 0, 2))) {
            Vec3d vec = pos.toCenterPos().add(0.0, 0.5, 0.0);
            if (!(mc.player.getEyePos().squaredDistanceTo(vec) > range2 * range)
                && !(ExplosionUtil.damage(vec, 6.0F, player, 1.0F) < Math.max((double)requiredDamage, d))
            ) {
                BlockPos immutable = pos.toImmutable();
                if (TargetPlaceUtil.canPlaceAt(immutable) && CrystalActions.fits(immutable)) {
                    BlockHitResult blockHitResult2 = this.blastProfile.placement(immutable);
                    if (this.blastProfile.reachable(blockHitResult2, this.range.getValue().floatValue()) && this.blastSafety.crystal(vec)) {
                        float f4 = ExplosionUtil.damage(vec, 6.0F, player, null);
                        if (!(f4 < requiredDamage) && !(f4 <= d)) {
                            blockHitResult = blockHitResult2;
                            d = f4;
                        }
                    }
                }
            }
        }

        return blockHitResult;
    }

    private boolean isCrystalBase(Block block) {
        return block == Blocks.OBSIDIAN || !this.onlyObsidian.getValue() && block == Blocks.BEDROCK;
    }

    private float requiredDamage(PlayerEntity player) {
        return BlastReadiness.requiredDamage(
            this.minDamage.getValue(),
            BlastSafety.health(player),
            this.facePlace.getValue(),
            this.facePlaceHp.getValue(),
            this.facePlaceDamage.getValue()
        );
    }

    private void resetTimers() {
        this.restartPlaceTimer();
        this.breakTimer.reset();
        this.breakJitterMs = this.randomJitter();
        this.placePos = null;
    }

    @Override
    protected void onDisable() {
        this.resetTimers();
        super.onDisable();
    }

}
