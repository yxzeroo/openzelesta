package zelesta.topka.features.module.impl.combat;

import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ThreadLocalRandom;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.entity.Entity;
import net.minecraft.entity.decoration.EndCrystalEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Items;
import net.minecraft.network.packet.c2s.play.PlayerInteractBlockC2SPacket;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;
import zelesta.engine.Client;
import zelesta.topka.features.module.api.Category;
import zelesta.topka.features.module.api.Module;
import zelesta.topka.features.module.api.ModuleInfo;
import zelesta.topka.features.module.api.settings.impl.BooleanSetting;
import zelesta.topka.features.module.api.settings.impl.SliderSetting;
import zelesta.topka.other.manager.event_impl.EventPacket;
import zelesta.topka.other.manager.event_impl.EventUpdate;
import zelesta.topka.other.manager.event_impl.WorldLoadEvent;
import zelesta.topka.other.manager.events.orbit.EventHandler;
import zelesta.topka.other.utils.math.StopWatchShadow;
import zelesta.topka.other.utils.other.Instance;
import zelesta.topka.other.utils.player.TargetPlaceUtil;

@ModuleInfo(
    name = "Crystal Macro",
    desc = "Hold RMB crystal macro",
    category = Category.COMBAT
)
@Environment(EnvType.CLIENT)
public class CrystalMacro extends Module {
    private static final double PLACE_MEMORY_RANGE_MARGIN = 4.0;
    private static final Set<Block> INTERACTABLE_BLOCKS = Set.of(
        Blocks.CRAFTING_TABLE, Blocks.CARTOGRAPHY_TABLE, Blocks.SMITHING_TABLE, Blocks.LOOM, Blocks.NOTE_BLOCK, Blocks.RESPAWN_ANCHOR
    );
    private final BlastProfile blastProfile = new BlastProfile(this);
    private final CrystalActions crystalActions = new CrystalActions(this, this.blastProfile);
    private final BlastSafety blastSafety = new BlastSafety(this, 8.0F);
    private final BooleanSetting holdRmbToBreak = new BooleanSetting(this, "Hold RMB to break", true);
    private final BooleanSetting onlyOwnCrystals = new BooleanSetting(this, "Only own crystals", false);
    private final SliderSetting range = new SliderSetting(this, "Range", 5.0F, 1.0F, 10.0F, 0.5F);
    private final SliderSetting placeDelayMs = new SliderSetting(this, "Place delay (ms)", 50.0F, 0.0F, 1000.0F, 25.0F);
    private final SliderSetting breakDelayMs = new SliderSetting(this, "Break delay (ms)", 50.0F, 0.0F, 1000.0F, 25.0F);
    private final SliderSetting delayJitterMs = new SliderSetting(this, "Delay jitter (ms)", 0.0F, 0.0F, 150.0F, 5.0F);
    private final BooleanSetting onlyObsidian = new BooleanSetting(this, "Only obsidian", false);
    private final BooleanSetting placeObsidian = new BooleanSetting(this, "Place obsidian", true);
    private final BooleanSetting instantBreak = new BooleanSetting(this, "Instant break", true);
    private final BooleanSetting silentSwap = new BooleanSetting(this, "Silent swap", true);
    private final BooleanSetting allowInAir = new BooleanSetting(this, "Allow in air", true);
    private final BooleanSetting breakOnDamageTick = new BooleanSetting(this, "Break on damage tick", false);
    private final BooleanSetting pauseOnKill = new BooleanSetting(this, "Pause on kill", false);
    private final StopWatchShadow stopWatchShadow = new StopWatchShadow();
    private final StopWatchShadow breakTimer = new StopWatchShadow();
    private final Map<BlockPos, Long> placedAt = new ConcurrentHashMap<>();
    private long placeJitterMs;
    private long breakJitterMs;

    public static CrystalMacro get() {
        return Instance.get(CrystalMacro.class);
    }

    @EventHandler
    public void onUpdate(EventUpdate event) {
        if (!this.blastSafety.paused() && !this.shouldPause() && !AntiAnchor.get().isShielding()) {
            long currentTimeMillis = System.currentTimeMillis();
            double square2 = square(Math.max((double)this.range.getValue().floatValue(), this.crystalActions.range()) + PLACE_MEMORY_RANGE_MARGIN);
            this.placedAt
                .entrySet()
                .removeIf(entry -> currentTimeMillis - entry.getValue() > 3000L || mc.player.squaredDistanceTo(Vec3d.ofCenter(entry.getKey())) > square2);
            boolean pressed = mc.options.useKey.isPressed();
            if (this.crystalActions.breaking()
                && (pressed || !this.holdRmbToBreak.getValue())
                && this.isTargetDamageable()
                && this.breakTimer.getTime() >= this.blastProfile.delay(this.breakDelayMs.getValue().longValue() + this.breakJitterMs)) {
                EndCrystalEntity endCrystalEntity = this.pickCrystalToBreak(currentTimeMillis);
                if (endCrystalEntity != null) {
                    if (!this.crystalActions.attack(endCrystalEntity, !this.crystalActions.lookingAt(endCrystalEntity))) {
                        return;
                    }

                    this.placedAt.remove(endCrystalEntity.getBlockPos().down());
                    this.breakTimer.reset();
                    this.breakJitterMs = this.randomJitter();
                    if (this.blastProfile.singleAction() || endCrystalEntity.isAlive()) {
                        return;
                    }
                }
            }

            if (pressed
                && this.crystalActions.placing()
                && this.stopWatchShadow.getTime() >= this.blastProfile.delay(this.placeDelayMs.getValue().longValue() + this.placeJitterMs)) {
                BlockHitResult crosshair = this.blastProfile.crosshair();
                if (this.blastProfile.reachable(crosshair, this.range.getValue().floatValue())) {
                    Hand hand = mc.player.getMainHandStack().isOf(Items.END_CRYSTAL)
                        ? Hand.MAIN_HAND
                        : (mc.player.getOffHandStack().isOf(Items.END_CRYSTAL) ? Hand.OFF_HAND : null);
                    int slot = hand == null && this.silentSwap.getValue() ? TargetPlaceUtil.findHotbarSlot(Items.END_CRYSTAL) : -1;
                    if (hand != null || slot != -1) {
                        BlockPos blockPos = crosshair.getBlockPos();
                        if (!this.isCrystalBase(mc.world.getBlockState(blockPos).getBlock())) {
                            if (this.tryPlaceObsidian(crosshair)) {
                                this.restartPlaceTimer();
                            }
                        } else if (CrystalActions.fits(blockPos)
                            && this.blastSafety.crystal(blockPos.toCenterPos().add(0.0, 0.5, 0.0))
                            && this.blastProfile.aim(crosshair, false)) {
                            if (hand == null) {
                                if (!TargetPlaceUtil.place(crosshair, slot, true)) {
                                    return;
                                }
                            } else {
                                if (!mc.interactionManager.interactBlock(mc.player, hand, crosshair).isAccepted()) {
                                    return;
                                }

                                mc.player.swingHand(hand);
                            }

                            this.restartPlaceTimer();
                        }
                    }
                }
            }
        }
    }

    @EventHandler
    public void onPacket(EventPacket event) {
        if (mc.player != null
            && event.isSend()
            && event.getPacket() instanceof PlayerInteractBlockC2SPacket playerInteractBlockC2SPacket
            && mc.player.getStackInHand(playerInteractBlockC2SPacket.getHand()).isOf(Items.END_CRYSTAL)) {
            this.placedAt.put(playerInteractBlockC2SPacket.getBlockHitResult().getBlockPos().toImmutable(), System.currentTimeMillis());
        }
    }

    @EventHandler
    public void onWorldLoad(WorldLoadEvent event) {
        this.resetState();
    }

    @Override
    protected void onDisable() {
        this.resetState();
        super.onDisable();
    }

    private void resetState() {
        this.restartPlaceTimer();
        this.breakTimer.reset();
        this.breakJitterMs = this.randomJitter();
        this.placedAt.clear();
    }

    private boolean shouldPause() {
        return !this.allowInAir.getValue() && !mc.player.isOnGround() ? true : this.pauseOnKill.getValue() && this.isKillNearby();
    }

    private boolean isTargetDamageable() {
        if (!this.breakOnDamageTick.getValue()) {
            return true;
        } else {
            PlayerEntity target = TargetPlaceUtil.findTarget(10.0F);
            return target == null || target.hurtTime == 0;
        }
    }

    private boolean isKillNearby() {
        for (PlayerEntity player : mc.world.getPlayers()) {
            if (player != mc.player
                && !player.isAlive()
                && !(player.squaredDistanceTo(mc.player) > 100.0)
                && !Client.get().friendManager().isFriend(player.getName().getString())) {
                return true;
            }
        }

        return false;
    }

    private boolean tryPlaceObsidian(BlockHitResult blockHitResult) {
        if (this.placeObsidian.getValue() && blockHitResult.getSide() == Direction.UP) {
            BlockPos blockPos = blockHitResult.getBlockPos();
            BlockState blockState = mc.world.getBlockState(blockPos);
            if (blockState.isSolidBlock(mc.world, blockPos) && !blockState.hasBlockEntity() && !INTERACTABLE_BLOCKS.contains(blockState.getBlock())) {
                BlockPos pos = blockPos.up();
                if (TargetPlaceUtil.canPlaceAt(pos)
                    && CrystalActions.fits(pos)
                    && this.blastSafety.crystal(pos.toCenterPos().add(0.0, 0.5, 0.0))
                    && this.blastProfile.aim(blockHitResult, false)) {
                    int hotbarSlot = TargetPlaceUtil.findHotbarSlot(Items.OBSIDIAN);
                    return hotbarSlot != -1 && TargetPlaceUtil.place(blockHitResult, hotbarSlot, true);
                } else {
                    return false;
                }
            } else {
                return false;
            }
        } else {
            return false;
        }
    }

    private EndCrystalEntity pickCrystalToBreak(long l) {
        EndCrystalEntity endCrystalEntity = null;
        int i = -1;
        double maxValue = Double.MAX_VALUE;

        for (EndCrystalEntity entity : mc.world
            .getEntitiesByClass(EndCrystalEntity.class, mc.player.getBoundingBox().expand(this.crystalActions.range()), Entity::isAlive)) {
            Long l2 = this.placedAt.get(entity.getBlockPos().down());
            boolean lookingAt = this.crystalActions.lookingAt(entity);
            if ((l2 != null || !this.onlyOwnCrystals.getValue() && lookingAt) && this.crystalActions.eligible(entity)) {
                int i2 = this.instantBreak.getValue() && l2 != null && l - l2 <= 500L ? 2 : (lookingAt ? 1 : 0);
                double squaredDistanceTo = mc.player.squaredDistanceTo(entity);
                if (i2 >= i && (i2 != i || !(squaredDistanceTo >= maxValue)) && this.blastSafety.crystal(entity.getEntityPos())) {
                    endCrystalEntity = entity;
                    i = i2;
                    maxValue = squaredDistanceTo;
                }
            }
        }

        return endCrystalEntity;
    }

    private boolean isCrystalBase(Block block) {
        return block == Blocks.OBSIDIAN || !this.onlyObsidian.getValue() && block == Blocks.BEDROCK;
    }

    private void restartPlaceTimer() {
        this.stopWatchShadow.reset();
        this.placeJitterMs = this.randomJitter();
    }

    private long randomJitter() {
        long longValue = this.delayJitterMs.getValue().longValue();
        return longValue <= 0L ? 0L : ThreadLocalRandom.current().nextLong(longValue + 1L);
    }

    private static double square(double d) {
        return d * d;
    }
}
