package zelesta.topka.features.module.impl.combat;

import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.RespawnAnchorBlock;
import net.minecraft.client.util.BufferAllocator;
import net.minecraft.item.Items;
import net.minecraft.network.packet.c2s.play.PlayerInteractBlockC2SPacket;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import zelesta.topka.features.module.api.Category;
import zelesta.topka.features.module.api.Module;
import zelesta.topka.features.module.api.ModuleInfo;
import zelesta.topka.features.module.api.settings.impl.BooleanSetting;
import zelesta.topka.features.module.api.settings.impl.ModeSetting;
import zelesta.topka.features.module.api.settings.impl.SliderSetting;
import zelesta.topka.other.manager.event_impl.EventPacket;
import zelesta.topka.other.manager.event_impl.EventRender3D;
import zelesta.topka.other.manager.event_impl.EventUpdate;
import zelesta.topka.other.manager.event_impl.WorldLoadEvent;
import zelesta.topka.other.manager.events.orbit.EventHandler;
import zelesta.topka.other.utils.colors.ColorUtil;
import zelesta.topka.other.utils.other.Instance;
import zelesta.topka.other.utils.player.ExplosionUtil;
import zelesta.topka.other.utils.player.TargetPlaceUtil;
import zelesta.topka.other.utils.render.BoxRenderer;

@ModuleInfo(
    name = "Anti Anchor",
    desc = "Blocks enemy anchors",
    category = Category.COMBAT
)
@Environment(EnvType.CLIENT)
public class AntiAnchor extends Module {
    private final BlastProfile blastProfile = new BlastProfile(this);
    private final ModeSetting anchors = new ModeSetting(this, "Anchors", "All", "Enemy", "Own");
    private final BooleanSetting chargedOnly = new BooleanSetting(this, "Charged only", false);
    private final SliderSetting shieldDelayMs = new SliderSetting(this, "Shield delay (ms)", 0.0F, 0.0F, 500.0F, 25.0F);
    private long lastPlaceTime;
    private final SliderSetting scanRange = new SliderSetting(this, "Scan range", 6.0F, 3.0F, 10.0F, 0.5F);
    private final SliderSetting minDamage = new SliderSetting(this, "Min damage", 2.0F, 0.0F, 20.0F, 0.5F);
    private final ModeSetting block = new ModeSetting(this, "Block", "Auto", "Obsidian", "Glowstone");
    private final SliderSetting ownAnchorBlocks = new SliderSetting(this, "Own anchor blocks", 2.0F, 1.0F, 4.0F, 1.0F);
    private final BooleanSetting rotate = new BooleanSetting(this, "Rotate", true);
    private final BooleanSetting swing = new BooleanSetting(this, "Swing", true);
    private final BooleanSetting render = new BooleanSetting(this, "Render", true);
    private final BufferAllocator bufferAllocator = new BufferAllocator(16384);
    private final Set<BlockPos> ownPlacedAnchors = ConcurrentHashMap.newKeySet();
    private final Map<BlockPos, Integer> shieldCounts = new ConcurrentHashMap<>();
    private BlockPos placePos;
    private BlockPos renderPos;

    public static AntiAnchor get() {
        return Instance.get(AntiAnchor.class);
    }

    public boolean isShielding() {
        return this.isEnabled() && this.placePos != null;
    }

    public void shieldNow(BlockPos pos, Vec3d vec) {
        if (this.isEnabled()
            && !this.blastProfile.singleAction()
            && !AutoTotem.get().isSwapping()
            && this.isDelayElapsed()
            && this.isThreat(pos, this.isOwnAnchor(pos))) {
            int i = this.rotate.getValue() ? 1 : this.ownAnchorBlocks.getValue().intValue();
            int i2 = 0;

            while (i2 < i) {
                BlockHitResult blockHitResult = this.ownShieldHit(pos, vec);
                int shieldSlot = this.findShieldSlot(true);
                if (blockHitResult != null && shieldSlot != -1) {
                    if (this.rotate.getValue() && !TargetPlaceUtil.aimInTick(blockHitResult)) {
                        return;
                    }

                    if (this.placeShield(pos, blockHitResult, shieldSlot) && this.isDelayElapsed()) {
                        i2++;
                        continue;
                    }

                    return;
                }

                return;
            }
        }
    }

    @Override
    public void onDisable() {
        this.reset();
        super.onDisable();
    }

    @EventHandler
    public void onWorldLoad(WorldLoadEvent event) {
        this.reset();
    }

    @EventHandler
    public void onPacket(EventPacket event) {
        if (mc.player != null && event.isSend()) {
            if (event.getPacket() instanceof PlayerInteractBlockC2SPacket playerInteractBlockC2SPacket
                && mc.player.getStackInHand(playerInteractBlockC2SPacket.getHand()).isOf(Items.RESPAWN_ANCHOR)) {
                BlockHitResult blockHitResult = playerInteractBlockC2SPacket.getBlockHitResult();
                this.ownPlacedAnchors.add(blockHitResult.getBlockPos().offset(blockHitResult.getSide()).toImmutable());
            }
        }
    }

    @EventHandler
    public void onUpdate(EventUpdate event) {
        this.placePos = null;
        if (mc.player != null && mc.world != null && mc.interactionManager != null) {
            this.ownPlacedAnchors.removeIf(pos -> !mc.world.getBlockState(pos).isOf(Blocks.RESPAWN_ANCHOR));
            this.shieldCounts.keySet().removeIf(pos2 -> !mc.world.getBlockState(pos2).isOf(Blocks.RESPAWN_ANCHOR));
            if (ExplosionUtil.anchorsExplode(mc.player.getBlockPos())
                && !AutoTotem.get().isSwapping()
                && mc.currentScreen == null
                && mc.player.isAlive()
                && !mc.player.isSpectator()
                && this.isDelayElapsed()) {
                BlockPos threat = this.findThreat();
                if (threat != null) {
                    boolean isOwnAnchor = this.isOwnAnchor(threat);
                    int shieldSlot = this.findShieldSlot(isOwnAnchor);
                    if (shieldSlot != -1) {
                        BlockHitResult blockHitResult = isOwnAnchor
                            ? this.ownShieldHit(threat, this.interactHitPos(threat))
                            : TargetPlaceUtil.blastShieldHit(threat, pos3 -> true);
                        if (blockHitResult != null) {
                            if (this.blastProfile.reachable(blockHitResult, mc.player.getBlockInteractionRange())) {
                                this.placePos = blockHitResult.getBlockPos().offset(blockHitResult.getSide());
                                if (this.blastProfile.custom()
                                    ? !this.rotate.getValue() || TargetPlaceUtil.aimInTick(blockHitResult)
                                    : this.blastProfile.aim(blockHitResult, this.rotate.getValue())) {
                                    this.placeShield(isOwnAnchor ? threat : null, blockHitResult, shieldSlot);
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    private boolean placeShield(BlockPos pos, BlockHitResult blockHitResult, int slot) {
        if (!TargetPlaceUtil.place(blockHitResult, slot, this.swing.getValue())) {
            return false;
        } else {
            if (pos != null) {
                this.shieldCounts.merge(pos, 1, Integer::sum);
            }

            this.lastPlaceTime = System.currentTimeMillis();
            this.renderPos = blockHitResult.getBlockPos().offset(blockHitResult.getSide());
            return true;
        }
    }

    private BlockHitResult ownShieldHit(BlockPos pos, Vec3d to) {
        if (this.shieldCounts.getOrDefault(pos, 0) >= this.ownAnchorBlocks.getValue().intValue()) {
            return null;
        } else {
            float f = ExplosionUtil.damage(pos.toCenterPos(), 5.0F, mc.player, pos);
            if (f < Math.max(this.minDamage.getValue(), 0.01F)) {
                return null;
            } else {
                Vec3d eyePos = mc.player.getEyePos();
                return TargetPlaceUtil.blastShieldHit(pos, pos2 -> new Box(pos2).raycast(eyePos, to).isEmpty());
            }
        }
    }

    private Vec3d interactHitPos(BlockPos blockPos) {
        BlockHitResult interactHit = TargetPlaceUtil.buildInteractHit(blockPos);
        return interactHit != null ? interactHit.getPos() : blockPos.toCenterPos().add(0.0, 0.5, 0.0);
    }

    private boolean isDelayElapsed() {
        return System.currentTimeMillis() - this.lastPlaceTime >= this.blastProfile.delay(this.shieldDelayMs.getValue().longValue());
    }

    private boolean isThreat(BlockPos pos, boolean flag) {
        if (flag ? !this.anchors.is("Enemy") : !this.anchors.is("Own")) {
            BlockState blockState = mc.world.getBlockState(pos);
            return blockState.isOf(Blocks.RESPAWN_ANCHOR) && (!this.chargedOnly.getValue() || blockState.get(RespawnAnchorBlock.CHARGES) > 0);
        } else {
            return false;
        }
    }

    private boolean isOwnAnchor(BlockPos pos) {
        return AutoAnchor.get().owns(pos) || this.ownPlacedAnchors.contains(pos);
    }

    private int findShieldSlot(boolean flag) {
        int hotbarSlot = TargetPlaceUtil.findHotbarSlot(Items.OBSIDIAN, Items.CRYING_OBSIDIAN);
        int selectedSlot = mc.player.getInventory().getSelectedSlot();
        boolean isOf = mc.player.getInventory().getStack(selectedSlot).isOf(Items.GLOWSTONE);
        int i = isOf ? selectedSlot : TargetPlaceUtil.findHotbarSlot(Items.GLOWSTONE);
        if (this.block.is("Obsidian")) {
            return hotbarSlot;
        } else if (this.block.is("Glowstone")) {
            return i;
        } else if (!flag && !isOf) {
            return hotbarSlot != -1 ? hotbarSlot : i;
        } else {
            return i != -1 ? i : hotbarSlot;
        }
    }

    private BlockPos findThreat() {
        int rangeX = (int)Math.ceil(this.scanRange.getValue().floatValue());
        double d = this.scanRange.getValue() * this.scanRange.getValue();
        Vec3d center = mc.player.getBoundingBox().getCenter();
        BlockPos pos = null;
        float f = Math.max(this.minDamage.getValue(), 0.01F);

        for (BlockPos iterateOutward : BlockPos.iterateOutwards(mc.player.getBlockPos(), rangeX, rangeX, rangeX)) {
            if (mc.world.getBlockState(iterateOutward).isOf(Blocks.RESPAWN_ANCHOR)) {
                Vec3d centerPos = iterateOutward.toCenterPos();
                if (!(centerPos.squaredDistanceTo(center) > d)) {
                    BlockPos immutable = iterateOutward.toImmutable();
                    if (!AnchorMacro.get().isShieldingAnchor(immutable)) {
                        boolean isOwnAnchor = this.isOwnAnchor(immutable);
                        if (this.isThreat(immutable, isOwnAnchor)
                            && (!isOwnAnchor || this.shieldCounts.getOrDefault(immutable, 0) < this.ownAnchorBlocks.getValue().intValue())) {
                            float f2 = ExplosionUtil.damage(centerPos, 5.0F, mc.player, immutable);
                            if (!(f2 < f)) {
                                f = f2;
                                pos = immutable;
                            }
                        }
                    }
                }
            }
        }

        return pos;
    }

    private void reset() {
        this.placePos = null;
        this.renderPos = null;
        this.lastPlaceTime = 0L;
        this.ownPlacedAnchors.clear();
        this.shieldCounts.clear();
    }

    @EventHandler
    public void onRender(EventRender3D event) {
        if (this.render.getValue() && this.renderPos != null) {
            BoxRenderer.draw(
                event, this.bufferAllocator, new Box(this.renderPos), ColorUtil.getClientColor1(1), true, true, true, 0.45F, 1.8F, 40, 180
            );
        }
    }
}
