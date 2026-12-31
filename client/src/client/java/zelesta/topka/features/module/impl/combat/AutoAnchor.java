package zelesta.topka.features.module.impl.combat;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.RespawnAnchorBlock;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Items;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult.Type;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;
import net.minecraft.world.RaycastContext.FluidHandling;
import net.minecraft.world.RaycastContext.ShapeType;
import zelesta.topka.features.module.api.Category;
import zelesta.topka.features.module.api.Module;
import zelesta.topka.features.module.api.ModuleInfo;
import zelesta.topka.features.module.api.settings.impl.BooleanSetting;
import zelesta.topka.features.module.api.settings.impl.ModeSetting;
import zelesta.topka.features.module.api.settings.impl.SliderSetting;
import zelesta.topka.other.manager.event_impl.EventUpdate;
import zelesta.topka.other.manager.event_impl.WorldLoadEvent;
import zelesta.topka.other.manager.events.orbit.EventHandler;
import zelesta.topka.other.utils.aura.ReloadTimer;
import zelesta.topka.other.utils.other.Instance;
import zelesta.topka.other.utils.player.ExplosionUtil;
import zelesta.topka.other.utils.player.TargetPlaceUtil;

@ModuleInfo(
    name = "Auto Anchor",
    desc = "Auto anchor combat",
    category = Category.COMBAT
)
@Environment(EnvType.CLIENT)
public class AutoAnchor extends Module {
    private static final int ANCHOR_SEARCH_RADIUS = 3;
    private static final long DETONATION_MEMORY_MS = 400L;
    private final BlastProfile blastProfile = new BlastProfile(this);
    private final BlastSafety blastSafety = new BlastSafety(this, 10.0F);
    private final BlastTargets blastTargets = new BlastTargets(this);
    public final ModeSetting mode = new ModeSetting(this, "Mode", "Auto", "Exploder");
    public final SliderSetting range = new SliderSetting(this, "Range", 4.5F, 2.0F, 6.0F, 0.1F);
    public final SliderSetting targetRange = new SliderSetting(this, "Target range", 10.0F, 4.0F, 16.0F, 0.5F)
        .setVisible(() -> this.mode.is("Auto"));
    public final SliderSetting minDamage = new SliderSetting(this, "Min damage", 6.0F, 1.0F, 36.0F, 0.5F)
        .setVisible(() -> this.mode.is("Auto"));
    private final BooleanSetting useExistingAnchors = new BooleanSetting(this, "Use existing anchors", false)
        .setVisible(() -> this.mode.is("Auto"));
    private final BooleanSetting facePlace = new BooleanSetting(this, "Face place", false).setVisible(() -> this.mode.is("Auto"));
    private final SliderSetting facePlaceHp = new SliderSetting(this, "Face place HP", 8.0F, 1.0F, 36.0F, 0.5F)
        .setVisible(this.facePlace::getValue);
    private final SliderSetting facePlaceDamage = new SliderSetting(this, "Face place damage", 2.0F, 0.0F, 20.0F, 0.5F)
        .setVisible(this.facePlace::getValue);
    public final SliderSetting cooldown = new SliderSetting(this, "Cooldown (ms)", 50.0F, 0.0F, 2000.0F, 25.0F);
    public final BooleanSetting instant = new BooleanSetting(this, "Instant detonate", true).setVisible(() -> this.mode.is("Auto"));
    public final BooleanSetting autoCharge = new BooleanSetting(this, "Auto charge", true).setVisible(() -> this.mode.is("Exploder"));
    public final BooleanSetting rotate = new BooleanSetting(this, "Rotate", true);
    public final BooleanSetting swing = new BooleanSetting(this, "Swing", true);
    private final SliderSetting chargeDelayMs = new SliderSetting(this, "Charge delay (ms)", 0.0F, 0.0F, 500.0F, 25.0F);
    private final ReloadTimer reloadTimer = new ReloadTimer();
    private BlockPos activeAnchorPos;
    private final Set<BlockPos> placedAnchors = new HashSet<>();
    private final Map<BlockPos, Long> detonatedAt = new HashMap<>();
    private final ReloadTimer cooldownTimer = new ReloadTimer();

    public static AutoAnchor get() {
        return Instance.get(AutoAnchor.class);
    }

    public boolean owns(BlockPos pos) {
        return this.isEnabled() && this.placedAnchors.contains(pos);
    }

    @Override
    public void onDisable() {
        super.onDisable();
        this.clearState();
    }

    @EventHandler
    public void onWorldLoad(WorldLoadEvent event) {
        this.clearState();
    }

    private void clearState() {
        this.placedAnchors.clear();
        this.detonatedAt.clear();
        this.activeAnchorPos = null;
        this.cooldownTimer.reset();
    }

    @EventHandler
    public void onUpdate(EventUpdate event) {
        if (!this.blastSafety.paused() && !AntiAnchor.get().isShielding() && !AnchorMacro.get().busy()) {
            long currentTimeMillis = System.currentTimeMillis();
            this.placedAnchors.removeIf(pos -> !mc.world.getBlockState(pos).isOf(Blocks.RESPAWN_ANCHOR));
            this.detonatedAt
                .entrySet()
                .removeIf(entry -> currentTimeMillis - entry.getValue() > DETONATION_MEMORY_MS || !mc.world.getBlockState(entry.getKey()).isOf(Blocks.RESPAWN_ANCHOR));
            if (ExplosionUtil.anchorsExplode(mc.player.getBlockPos())
                && this.cooldownTimer.finished(this.blastProfile.delay(this.cooldown.getValue().longValue()))) {
                int hotbarSlot = TargetPlaceUtil.findHotbarSlot(Items.GLOWSTONE);
                int detonateSlot = TargetPlaceUtil.detonateSlot();
                if (detonateSlot != -1) {
                    if (!this.mode.is("Exploder")) {
                        PlayerEntity player = this.blastTargets.find(this.targetRange.getValue());
                        if (player != null) {
                            int slot = TargetPlaceUtil.findHotbarSlot(Items.RESPAWN_ANCHOR);
                            Spot spot = this.pickPlacementSpot(player, hotbarSlot);
                            if (spot == null && slot != -1 && hotbarSlot != -1) {
                                spot = this.pickExistingAnchorSpot(player);
                            }

                            if (spot != null && this.blastProfile.aim(spot.hit(), this.rotate.getValue())) {
                                if (spot.place()) {
                                    this.placeAnchor(spot, slot, hotbarSlot, detonateSlot);
                                } else {
                                    this.chargeAndDetonate(spot.pos(), spot.hit(), hotbarSlot, detonateSlot);
                                }
                            }
                        }
                    } else {
                        BlockHitResult blockHitResult = this.blastProfile.legit() || !this.rotate.getValue() && !this.blastProfile.grim()
                            ? this.getCrosshairAnchor()
                            : this.searchPlacementHit(hotbarSlot);
                        if (blockHitResult != null && this.isReachable(blockHitResult) && this.isUsableAnchor(blockHitResult.getBlockPos(), hotbarSlot)) {
                            if (this.blastProfile.aim(blockHitResult, this.rotate.getValue())) {
                                this.chargeAndDetonate(blockHitResult.getBlockPos(), blockHitResult, hotbarSlot, detonateSlot);
                            }
                        }
                    }
                }
            }
        }
    }

    private boolean isUsableAnchor(BlockPos pos, int i) {
        BlockState blockState = mc.world.getBlockState(pos);
        if (blockState.isOf(Blocks.RESPAWN_ANCHOR) && !this.detonatedAt.containsKey(pos)) {
            return blockState.get(RespawnAnchorBlock.CHARGES) != 0 || i != -1 && (!this.mode.is("Exploder") || this.autoCharge.getValue())
                ? this.blastSafety.anchor(pos)
                : false;
        } else {
            return false;
        }
    }

    private BlockHitResult getCrosshairAnchor() {
        return mc.crosshairTarget instanceof BlockHitResult blockHitResult
                && blockHitResult.getType() == Type.BLOCK
                && mc.world.getBlockState(blockHitResult.getBlockPos()).isOf(Blocks.RESPAWN_ANCHOR)
            ? blockHitResult
            : null;
    }

    private BlockHitResult searchPlacementHit(int i) {
        Vec3d eyePos = mc.player.getEyePos();
        double reach = this.blastProfile.reach(this.range.getValue().floatValue());
        int i2 = (int)Math.ceil(reach);
        BlockPos blockPos = mc.player.getBlockPos();
        BlockHitResult blockHitResult = null;
        double maxValue = Double.MAX_VALUE;

        for (BlockPos vec : BlockPos.iterate(blockPos.add(-i2, -i2, -i2), blockPos.add(i2, i2, i2))) {
            if (this.isUsableAnchor(vec, i)) {
                for (Direction direction : Direction.values()) {
                    Vec3d vec2 = Vec3d.ofCenter(vec).add(Vec3d.of(direction.getVector()).multiply(0.5));
                    double distanceTo = eyePos.distanceTo(vec2);
                    if (!(distanceTo > reach) && !(distanceTo >= maxValue)) {
                        Vec3d end = vec2.add(vec2.subtract(eyePos).normalize().multiply(0.01));
                        BlockHitResult raycast = mc.world
                            .raycast(new RaycastContext(eyePos, end, ShapeType.OUTLINE, FluidHandling.NONE, mc.player));
                        if (raycast.getType() == Type.BLOCK && raycast.getBlockPos().equals(vec) && raycast.getSide() == direction) {
                            blockHitResult = raycast;
                            maxValue = distanceTo;
                        }
                    }
                }
            }
        }

        return blockHitResult;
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

    private Spot pickPlacementSpot(PlayerEntity player, int i) {
        Spot spot = null;
        float requiredDamage = this.requiredDamage(player);
        int rangeX = (int)Math.ceil(this.blastProfile.reach(this.range.getValue().floatValue()) + 1.0);

        for (BlockPos pos : this.useExistingAnchors.getValue()
            ? BlockPos.iterateOutwards(mc.player.getBlockPos(), rangeX, rangeX, rangeX)
            : this.placedAnchors) {
            if (mc.world.getBlockState(pos).isOf(Blocks.RESPAWN_ANCHOR)) {
                BlockPos immutable = pos.toImmutable();
                BlockHitResult hit = this.blastProfile.interact(immutable);
                if (this.isReachable(hit) && this.isUsableAnchor(immutable, i)) {
                    float f2 = ExplosionUtil.damage(immutable.toCenterPos(), 5.0F, player, immutable);
                    if (!(f2 < requiredDamage)) {
                        requiredDamage = f2;
                        spot = new Spot(immutable, hit, false);
                    }
                }
            }
        }

        return spot;
    }

    private Spot pickExistingAnchorSpot(PlayerEntity player) {
        Spot spot = null;
        float requiredDamage = this.requiredDamage(player);
        double d = (this.range.getValue().floatValue() + 1.0) * (this.range.getValue().floatValue() + 1.0);
        BlockPos blockPos = player.getBlockPos();

        for (BlockPos pos : BlockPos.iterate(blockPos.add(-3, -1, -3), blockPos.add(3, 2, 3))) {
            Vec3d centerPos = pos.toCenterPos();
            if (!(mc.player.getEyePos().squaredDistanceTo(centerPos) > d) && !(ExplosionUtil.damage(centerPos, 5.0F, player, 1.0F) < requiredDamage)) {
                BlockPos immutable = pos.toImmutable();
                if (TargetPlaceUtil.canPlaceAt(immutable)) {
                    BlockHitResult hit = this.blastProfile.placement(immutable);
                    if (hit != null && this.isReachable(hit)) {
                        float f2 = ExplosionUtil.damage(centerPos, 5.0F, player, immutable);
                        if (!(f2 < requiredDamage) && this.blastSafety.anchor(immutable)) {
                            requiredDamage = f2;
                            spot = new Spot(immutable, hit, true);
                        }
                    }
                }
            }
        }

        return spot;
    }

    private void placeAnchor(Spot spot, int slot, int glowstoneSlot, int igniteSlot) {
        if (TargetPlaceUtil.place(spot.hit(), slot, this.swing.getValue())) {
            if (mc.world.getBlockState(spot.pos()).isOf(Blocks.RESPAWN_ANCHOR)) {
                this.placedAnchors.add(spot.pos());
                if (!this.blastProfile.singleAction() && (this.blastProfile.instant() || this.instant.getValue())) {
                    BlockHitResult blockHitResult = this.rotate.getValue() && !this.blastProfile.instant()
                        ? TargetPlaceUtil.sentRaycast(this.range.getValue().floatValue() + 1.0)
                        : this.blastProfile.interact(spot.pos());
                    if (blockHitResult != null
                        && blockHitResult.getType() == Type.BLOCK
                        && blockHitResult.getBlockPos().equals(spot.pos())
                        && this.isReachable(blockHitResult)) {
                        this.chargeAndDetonate(spot.pos(), blockHitResult, glowstoneSlot, igniteSlot);
                    }
                }
            }
        }
    }

    private void chargeAndDetonate(BlockPos pos, BlockHitResult hitResult, int glowstoneSlot, int igniteSlot) {
        if (pos.equals(this.activeAnchorPos) && !this.reloadTimer.finished(this.blastProfile.delay(this.chargeDelayMs.getValue().longValue()))) {
            return;
        }

        if (!this.blastSafety.anchor(pos)) {
            return;
        }

        boolean sneaking = mc.player.isSneaking();
        if (sneaking) {
            TargetPlaceUtil.sendSneak(false);
        }

        try {
            if (!this.blastProfile.singleAction()) {
                AntiAnchor.get().shieldNow(pos, hitResult.getPos());
            }

            BlockState state = mc.world.getBlockState(pos);
            if (!state.isOf(Blocks.RESPAWN_ANCHOR)) {
                return;
            }

            if (state.get(RespawnAnchorBlock.CHARGES) == 0) {
                if (glowstoneSlot == -1 || !TargetPlaceUtil.place(hitResult, glowstoneSlot, this.swing.getValue())) {
                    return;
                }

                this.activeAnchorPos = pos.toImmutable();
                this.reloadTimer.reset();
                if (this.blastProfile.singleAction() || this.blastProfile.delay(this.chargeDelayMs.getValue().longValue()) > 0L) {
                    return;
                }
            }

            if (!TargetPlaceUtil.place(hitResult, igniteSlot, this.swing.getValue())) {
                return;
            }

            this.detonatedAt.put(pos.toImmutable(), System.currentTimeMillis());
            this.activeAnchorPos = null;
            this.cooldownTimer.reset();
        } finally {
            if (sneaking) {
                TargetPlaceUtil.sendSneak(true);
            }
        }
    }

    private boolean isReachable(BlockHitResult blockHitResult) {
        return this.blastProfile.reachable(blockHitResult, this.range.getValue().floatValue());
    }

    @Environment(EnvType.CLIENT)
    private record Spot(BlockPos pos, BlockHitResult hit, boolean place) {
    }
}
