package zelesta.topka.features.module.impl.combat;

import java.util.Comparator;
import java.util.Iterator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.block.AnvilBlock;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.BlockWithEntity;
import net.minecraft.block.Blocks;
import net.minecraft.block.ButtonBlock;
import net.minecraft.block.DoorBlock;
import net.minecraft.block.FenceGateBlock;
import net.minecraft.block.LeverBlock;
import net.minecraft.block.NoteBlock;
import net.minecraft.block.ShapeContext;
import net.minecraft.block.TrapdoorBlock;
import net.minecraft.client.network.ClientPlayNetworkHandler;
import net.minecraft.client.network.PlayerListEntry;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.decoration.EndCrystalEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.BlockItem;
import net.minecraft.item.ItemStack;
import net.minecraft.network.packet.c2s.play.PlayerInteractBlockC2SPacket;
import net.minecraft.network.packet.c2s.play.PlayerMoveC2SPacket.LookAndOnGround;
import net.minecraft.network.packet.s2c.play.BlockBreakingProgressS2CPacket;
import net.minecraft.network.packet.s2c.play.BlockUpdateS2CPacket;
import net.minecraft.network.packet.s2c.play.ChunkDeltaUpdateS2CPacket;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult.Type;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Direction.Axis;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;
import net.minecraft.world.RaycastContext.FluidHandling;
import net.minecraft.world.RaycastContext.ShapeType;
import zelesta.engine.Client;
import zelesta.engine.PreLaunch;
import zelesta.topka.features.module.api.Module;
import zelesta.topka.features.module.api.settings.impl.BooleanSetting;
import zelesta.topka.features.module.api.settings.impl.ColorSetting;
import zelesta.topka.features.module.api.settings.impl.ModeSetting;
import zelesta.topka.features.module.api.settings.impl.MultiBooleanSetting;
import zelesta.topka.features.module.api.settings.impl.SliderSetting;
import zelesta.topka.other.manager.event_impl.EventPacket;
import zelesta.topka.other.manager.event_impl.EventRender3D;
import zelesta.topka.other.theme.ThemeShading;
import zelesta.topka.other.utils.annotation.IMinecraft;
import zelesta.topka.other.utils.player.TargetPlaceUtil;

@Environment(EnvType.CLIENT)
abstract class CombatPlacer extends Module {
    private static volatile boolean nativeModuleGate = false;

    static {
        PreLaunch.confirmNativeTrust(CombatPlacer.class);
    }

    private static final int AIM_HOLD_TICKS = 3;
    private static final int RETRY_DELAY_TICKS = 1;
    private static final long BREAK_PROGRESS_TIMEOUT_MS = 1500L;
    private static final double[] HIT_OFFSETS = new double[]{0.2, 0.8};
    final ModeSetting timing = new ModeSetting(this, "Timing", "Vanilla", "Instant").onAction(this::clearAim);
    final SliderSetting blocksPerAction = new SliderSetting(this, "Blocks per action", 6.0F, 2.0F, 20.0F, 1.0F).setVisible(this::isInstant);
    final SliderSetting delayPerAction = new SliderSetting(this, "Delay per action", 0.0F, 0.0F, 10.0F, 1.0F).setVisible(this::isInstant);
    final BooleanSetting rotate = new BooleanSetting(this, "Rotate", true).onAction(this::clearAim);
    final ModeSetting placeMode = new ModeSetting(this, "Place mode", "Packet", "Normal").set("Normal");
    final ModeSetting interactMode = new ModeSetting(this, "Interact", "Vanilla", "Strict", "Air Place", "Grim")
        .set("Strict")
        .onAction(this::clearAim);
    final ModeSetting switchMode = new ModeSetting(this, "Switch", "Silent", "Normal", "Alternative");
    final SliderSetting range = new SliderSetting(this, "Range", 4.0F, 2.0F, 10.0F, 0.1F).setVisible(this::showRange);
    final SliderSetting wallRange = new SliderSetting(this, "Wall range", 4.0F, 0.0F, 10.0F, 0.1F).setVisible(this::showRange);
    final MultiBooleanSetting pause = new MultiBooleanSetting(
        this,
        "Pause",
        new BooleanSetting("Mining", false),
        new BooleanSetting("Eating", false),
        new BooleanSetting("Inventory", false),
        new BooleanSetting("Blink", false)
    );
    final ModeSetting render = new ModeSetting(this, "Render", "Shader", "Fill", "Line", "Both", "None").set("Both");
    final ModeSetting animation = new ModeSetting(
            this, "Animation", "Fade", "Hover", "Decrease", "Static", "Flash", "Grow", "Fill", "TNT", "Pull"
        )
        .setVisible(this::isRenderEnabled);
    final BooleanSetting syncColors = new BooleanSetting(this, "Sync colors", false).setVisible(this::isRenderEnabled);
    final ColorSetting fillColor = new ColorSetting(this, "Fill color", -1).setVisible(() -> this.isRenderEnabled() && !this.syncColors.getValue());
    final ColorSetting outlineColor = new ColorSetting(this, "Outline color", -1)
        .setVisible(() -> this.isRenderEnabled() && !this.syncColors.getValue());
    final BooleanSetting useInventory = new BooleanSetting(this, "Use inventory", true).setVisible(() -> !this.switchMode.is("Normal"));
    final BooleanSetting cancelInScreens = new BooleanSetting(this, "Cancel in screens", false);
    final BooleanSetting ignoreFriends = new BooleanSetting(this, "Ignore friends", true);
    final BooleanSetting ignoreSpectators = new BooleanSetting(this, "Ignore spectators", true);
    final BooleanSetting includeInvisibles = new BooleanSetting(this, "Include invisibles", false);
    final BooleanSetting ignoreMoving = new BooleanSetting(this, "Ignore moving", false);
    final BooleanSetting swing = new BooleanSetting(this, "Swing", true);
    private final PlaceRenderer placeRenderer = new PlaceRenderer();
    private final Map<BlockPos, Integer> retryAfterAge = new ConcurrentHashMap<>();
    private final Map<BlockPos, PlacedBlock> placedBlocks = new ConcurrentHashMap<>();
    private final Map<BlockPos, BreakProgress> breakProgress = new ConcurrentHashMap<>();
    private volatile boolean blocksChanged;
    private AimedCell aimedCell;
    private int lastPlaceAge = -1000;

    private boolean isInstant() {
        return this.timing.is("Instant");
    }

    boolean showRange() {
        return true;
    }

    private boolean isRenderEnabled() {
        return !this.render.is("None");
    }

    private void clearAim() {
        this.aimedCell = null;
    }

    final void resetPlacement() {
        this.clearAim();
        this.retryAfterAge.clear();
        this.placedBlocks.clear();
        this.breakProgress.clear();
        this.blocksChanged = false;
        this.placeRenderer.clear();
        this.lastPlaceAge = -1000;
    }

    @Override
    protected void onEnable() {
        super.onEnable();
        this.resetPlacement();
    }

    @Override
    protected void onDisable() {
        super.onDisable();
        this.resetPlacement();
    }

    public final boolean busy() {
        return this.isEnabled() && mc.player != null && this.aimedCell != null;
    }

    final boolean consumeUrgentChange() {
        if (!this.blocksChanged) {
            return false;
        } else {
            this.blocksChanged = false;
            return true;
        }
    }

    final void trackPacket(EventPacket event) {
        if (!event.isSend()) {
            if (event.getPacket() instanceof BlockBreakingProgressS2CPacket blockBreakingProgressS2CPacket) {
                BlockPos immutable = blockBreakingProgressS2CPacket.getPos().toImmutable();
                int progress = blockBreakingProgressS2CPacket.getProgress();
                if (progress >= 0 && progress <= 9) {
                    this.breakProgress.put(immutable, new BreakProgress(blockBreakingProgressS2CPacket.getEntityId(), progress, System.currentTimeMillis()));
                } else {
                    this.breakProgress.remove(immutable);
                }
            } else if (event.getPacket() instanceof BlockUpdateS2CPacket blockUpdateS2CPacket) {
                this.onBlockChanged(blockUpdateS2CPacket.getPos(), blockUpdateS2CPacket.getState());
            } else if (event.getPacket() instanceof ChunkDeltaUpdateS2CPacket chunkDeltaUpdateS2CPacket) {
                chunkDeltaUpdateS2CPacket.visitUpdates(this::onBlockChanged);
            }
        }
    }

    private void onBlockChanged(BlockPos pos, BlockState state) {
        if (state.isReplaceable()) {
            boolean flag2 = this.placedBlocks.remove(pos) != null;
            boolean flag3 = this.retryAfterAge.remove(pos) != null;
            if (flag2 || flag3) {
                this.blocksChanged = true;
            }
        } else {
            PlacedBlock placedBlock = this.placedBlocks.get(pos);
            if (placedBlock != null && !placedBlock.seenSolid()) {
                this.placedBlocks.put(pos.toImmutable(), new PlacedBlock(placedBlock.timeMs(), true));
            }
        }
    }

    final int miningProgressByOther(BlockPos pos) {
        if (mc.player == null) {
            return -1;
        } else {
            BreakProgress data = this.breakProgress.get(pos);
            if (data == null) {
                return -1;
            } else if (System.currentTimeMillis() - data.timeMs() > 1500L) {
                this.breakProgress.remove(pos);
                return -1;
            } else {
                return data.entityId() == mc.player.getId() ? -1 : data.progress();
            }
        }
    }

    final boolean isBeingMinedByOther(BlockPos pos) {
        return this.miningProgressByOther(pos) >= 0;
    }

    final Set<BlockPos> recentPlacedPositions() {
        return (Set<BlockPos>)(this.placedBlocks.isEmpty() ? Set.of() : new LinkedHashSet<>(this.placedBlocks.keySet()));
    }

    final int latency(PlayerEntity player) {
        ClientPlayNetworkHandler networkHandler = mc.getNetworkHandler();
        PlayerListEntry playerListEntry = networkHandler == null ? null : networkHandler.getPlayerListEntry(player.getUuid());
        return playerListEntry == null ? 0 : playerListEntry.getLatency();
    }

    private void pruneTrackers(int i, long l) {
        this.retryAfterAge.values().removeIf(i2 -> i2 <= i);
        this.breakProgress.values().removeIf(data -> l - data.timeMs() > 1500L);
        long latency = this.latency(mc.player);
        long l3 = Math.clamp(latency + 50L, 50L, 160L);
        long l4 = Math.clamp(latency * 2L + 50L, 120L, 450L);
        Iterator<Entry<BlockPos, PlacedBlock>> iterator = this.placedBlocks.entrySet().iterator();

        while (iterator.hasNext()) {
            Entry<BlockPos, PlacedBlock> entry = (Entry)iterator.next();
            BlockPos pos = entry.getKey();
            PlacedBlock data2 = entry.getValue();
            long l5 = data2.seenSolid() ? l4 : l3;
            if (l - data2.timeMs() > l5) {
                iterator.remove();
            } else {
                boolean replaceable = mc.world.getBlockState(pos).isReplaceable();
                if (!replaceable) {
                    if (!data2.seenSolid()) {
                        entry.setValue(new PlacedBlock(data2.timeMs(), true));
                    }
                } else if (data2.seenSolid()) {
                    iterator.remove();
                    this.retryAfterAge.remove(pos);
                }
            }
        }
    }

    final boolean ready() {
        return mc.player != null
            && mc.world != null
            && mc.interactionManager != null
            && mc.player.isAlive()
            && !mc.player.isSpectator()
            && !AutoTotem.get().isSwapping()
            && (!this.cancelInScreens.getValue() && !this.pause.getValue("Inventory") || mc.currentScreen == null)
            && (!this.pause.getValue("Mining") || !mc.interactionManager.isBreakingBlock())
            && (!this.pause.getValue("Eating") || !mc.player.isUsingItem())
            && (!this.pause.getValue("Blink") || !FakeLag.get().isEnabled());
    }

    final void renderPlacement(EventRender3D event) {
        if (!this.isRenderEnabled()) {
            this.placeRenderer.clear();
        } else {
            int i = this.syncColors.getValue() ? ThemeShading.getColor1() : this.fillColor.getValue();
            int i2 = this.syncColors.getValue() ? ThemeShading.getColor1() : this.outlineColor.getValue();
            this.placeRenderer.render(event, this.render.getValue(), this.animation.getValue(), i, i2);
        }
    }

    final boolean validTarget(PlayerEntity entity) {
        double floatValue = this.range.getValue().floatValue();
        return entity != mc.player
            && entity.isAlive()
            && mc.player.squaredDistanceTo(entity) <= floatValue * floatValue
            && (!this.ignoreSpectators.getValue() || !entity.isSpectator())
            && (this.includeInvisibles.getValue() || !entity.isInvisible())
            && (!this.ignoreMoving.getValue() || entity.getEntityPos().squaredDistanceTo(entity.lastX, entity.lastY, entity.lastZ) < 0.0025)
            && (!this.ignoreFriends.getValue() || !Client.get().friendManager().isFriend(entity.getName().getString()));
    }

    final Comparator<PlayerEntity> byView() {
        Vec3d eyePos = mc.player.getEyePos();
        Vec3d vec = Vec3d.fromPolar(mc.player.getPitch(), mc.player.getYaw());
        return Comparator.comparingDouble(player -> -vec.dotProduct(player.getBoundingBox().getCenter().subtract(eyePos).normalize()));
    }

    abstract List<BlockPos> plannedCells();

    abstract boolean usable(ItemStack stack);

    boolean canBreakCrystal(EndCrystalEntity endCrystalEntity) {
        return true;
    }

    Hand placementHand() {
        return Hand.MAIN_HAND;
    }

    final void updatePlacement(boolean flag2) {
        if (nativeModuleGate) {
            if (!flag2 && this.ready()) {
                Hand placementHand = this.placementHand();
                int slot = placementHand == Hand.MAIN_HAND ? this.getPlacementSlot() : -1;
                ItemStack stack = placementHand == Hand.OFF_HAND
                    ? mc.player.getOffHandStack()
                    : (slot >= 0 ? mc.player.getInventory().getStack(slot) : ItemStack.EMPTY);
                if (this.usable(stack) && stack.getItem() instanceof BlockItem blockItem) {
                    int age = mc.player.age;
                    long currentTimeMillis = System.currentTimeMillis();
                    this.pruneTrackers(age, currentTimeMillis);
                    int i2 = this.isInstant() ? this.delayPerAction.getValue().intValue() : 0;
                    if (i2 <= 0 || age - this.lastPlaceAge > i2) {
                        List<BlockPos> plannedCells = this.plannedCells();
                        if (plannedCells.isEmpty()) {
                            this.clearAim();
                        } else {
                            int i3 = this.isInstant() ? Math.clamp((long)this.blocksPerAction.getValue().intValue(), 1, 20) : 1;
                            if (!mc.player.getAbilities().creativeMode) {
                                i3 = Math.min(i3, stack.getCount());
                            }

                            boolean packetMode = this.placeMode.is("Packet");
                            boolean useTempLook = this.rotate.getValue() && this.isInstant();
                            boolean flag5 = this.rotate.getValue() && !this.isInstant();
                            Set<BlockPos> set = new LinkedHashSet<>(this.placedBlocks.keySet());
                            if (this.aimedCell != null) {
                                AimedCell aimedCell = this.aimedCell;
                                this.clearAim();
                                BlockHitResult blockHitResult = plannedCells.contains(aimedCell.cell()) && this.canPlaceBlockAt(aimedCell.cell(), blockItem)
                                    ? this.searchPlacementHit(aimedCell.cell(), set, packetMode)
                                    : null;
                                if (blockHitResult != null && flag5) {
                                    if (this.isAimingAt(blockHitResult)) {
                                        PlacementSession helper = new PlacementSession(placementHand, slot, useTempLook, packetMode);

                                        try {
                                            if (this.attempt(helper, aimedCell.cell(), blockHitResult, currentTimeMillis)) {
                                                set.add(aimedCell.cell().toImmutable());
                                                i3--;
                                            }
                                        } finally {
                                            helper.close();
                                        }
                                    } else {
                                        if (age - aimedCell.age() < AIM_HOLD_TICKS) {
                                            this.aimedCell = aimedCell;
                                            TargetPlaceUtil.aimAt(blockHitResult.getPos());
                                            return;
                                        }

                                        this.retryAfterAge.put(aimedCell.cell(), age + 1);
                                    }
                                }
                            }

                            int i4 = this.isInstant() ? 6 : 1;
                            PlacementSession helper2 = new PlacementSession(placementHand, slot, useTempLook, packetMode);

                            try {
                                for (int j = 0; j < i4 && i3 > 0; j++) {
                                    boolean flag6 = false;
                                    Iterator<BlockPos> iterator = plannedCells.iterator();

                                    while (true) {
                                        if (iterator.hasNext()) {
                                            BlockPos blockPos = iterator.next();
                                            if (i3 > 0) {
                                                if (this.retryAfterAge.containsKey(blockPos) || !this.isFreeCell(blockPos)) {
                                                    continue;
                                                }

                                                PlacedBlock placedBlock = this.placedBlocks.get(blockPos);
                                                if (placedBlock != null && !placedBlock.seenSolid()) {
                                                    continue;
                                                }

                                                BlockHitResult placementHit = this.searchPlacementHit(blockPos, set, packetMode);
                                                if (placementHit == null) {
                                                    continue;
                                                }

                                                List<EndCrystalEntity> entitiesByClass = mc.world
                                                    .getEntitiesByClass(EndCrystalEntity.class, new Box(blockPos), Entity::isAlive);
                                                if (!entitiesByClass.isEmpty()) {
                                                    EndCrystalEntity first = entitiesByClass.getFirst();
                                                    if (!(mc.player.squaredDistanceTo(first) <= 9.0) || !this.canBreakCrystal(first)) {
                                                        continue;
                                                    }

                                                    mc.interactionManager.attackEntity(mc.player, first);
                                                    if (this.swing.getValue()) {
                                                        mc.player.swingHand(Hand.MAIN_HAND);
                                                    }

                                                    this.lastPlaceAge = age;
                                                }

                                                if (!this.canPlaceBlockAt(blockPos, blockItem)) {
                                                    continue;
                                                }

                                                if (this.rotate.getValue()) {
                                                    if (flag5 && !this.isAimingAt(placementHit)) {
                                                        if (this.lastPlaceAge != age) {
                                                            this.aimedCell = new AimedCell(blockPos, age);
                                                            TargetPlaceUtil.aimAt(placementHit.getPos());
                                                            return;
                                                        }
                                                        continue;
                                                    }

                                                    if (!useTempLook) {
                                                        TargetPlaceUtil.aimAt(placementHit.getPos());
                                                    }
                                                }

                                                if (this.attempt(helper2, blockPos, placementHit, currentTimeMillis)) {
                                                    set.add(blockPos.toImmutable());
                                                    i3--;
                                                    flag6 = true;
                                                    continue;
                                                }

                                                if (this.isInstant()) {
                                                    continue;
                                                }
                                            }
                                        }

                                        if (!flag6) {
                                            return;
                                        }
                                        break;
                                    }
                                }
                            } finally {
                                helper2.close();
                            }
                        }
                    }
                } else {
                    this.clearAim();
                }
            } else {
                this.clearAim();
            }
        }
    }

    final boolean hasSupport(BlockPos blockPos) {
        return this.searchPlacementHit(blockPos, Set.of(), this.placeMode.is("Packet")) != null;
    }

    final boolean hasSupport(BlockPos blockPos, Set<BlockPos> set) {
        return this.searchPlacementHit(blockPos, set, this.placeMode.is("Packet")) != null;
    }

    private boolean canPlaceBlockAt(BlockPos pos, BlockItem blockItem) {
        return this.isFreeCell(pos) && mc.world.canPlace(blockItem.getBlock().getDefaultState(), pos, ShapeContext.absent());
    }

    private boolean isFreeCell(BlockPos pos) {
        return mc.world.isInBuildLimit(pos) && mc.world.getWorldBorder().contains(pos) && mc.world.getBlockState(pos).isReplaceable();
    }

    private BlockHitResult searchPlacementHit(BlockPos blockPos, Set<BlockPos> set, boolean flag2) {
        Vec3d eyePos = mc.player.getEyePos();
        double d = Math.min((double)this.range.getValue().floatValue(), mc.player.getBlockInteractionRange());
        double d2 = d * d;
        double d3 = Math.min(d, (double)this.wallRange.getValue().floatValue());
        double d4 = d3 * d3;
        boolean flag3 = this.interactMode.is("Vanilla");
        BlockHitResult blockHitResult = null;
        double positiveInfinity = Double.POSITIVE_INFINITY;

        for (Direction side : Direction.values()) {
            BlockPos offset = blockPos.offset(side.getOpposite());
            boolean flag4 = !mc.world.getBlockState(offset).isReplaceable();
            boolean flag5 = !flag4 && flag2 && set.contains(offset);
            if (flag4 || flag5) {
                if (flag5) {
                    Vec3d vec = TargetPlaceUtil.faceCenter(offset, side);
                    double squaredDistanceTo = eyePos.squaredDistanceTo(vec);
                    if (!(squaredDistanceTo > d2) && !(squaredDistanceTo >= positiveInfinity) && (flag3 || isFaceVisible(offset, side, eyePos))) {
                        BlockHitResult raycast = mc.world
                            .raycast(new RaycastContext(eyePos, vec, ShapeType.OUTLINE, FluidHandling.NONE, mc.player));
                        if (raycast.getType() == Type.MISS) {
                            blockHitResult = new BlockHitResult(vec, side, offset, false);
                            positiveInfinity = squaredDistanceTo;
                        }
                    }
                } else {
                    BlockHitResult bestFaceHit = this.searchBestFaceHit(eyePos, offset, side, d2, positiveInfinity);
                    if (bestFaceHit != null) {
                        double squaredDistanceTo2 = eyePos.squaredDistanceTo(bestFaceHit.getPos());
                        blockHitResult = bestFaceHit;
                        positiveInfinity = squaredDistanceTo2;
                    } else {
                        Vec3d vec2 = TargetPlaceUtil.faceCenter(offset, side);
                        double squaredDistanceTo3 = eyePos.squaredDistanceTo(vec2);
                        if (squaredDistanceTo3 <= d4 && d3 > 0.0 && squaredDistanceTo3 < positiveInfinity && (flag3 || isFaceVisible(offset, side, eyePos))) {
                            blockHitResult = new BlockHitResult(vec2, side, offset, false);
                            positiveInfinity = squaredDistanceTo3;
                        }
                    }
                }
            }
        }

        return blockHitResult == null && this.interactMode.is("Air Place") && eyePos.squaredDistanceTo(blockPos.toCenterPos()) <= d2
            ? new BlockHitResult(blockPos.toCenterPos(), Direction.UP, blockPos, false)
            : blockHitResult;
    }

    private BlockHitResult searchBestFaceHit(Vec3d start, BlockPos vec, Direction direction, double d, double d2) {
        Vec3d vec2 = TargetPlaceUtil.faceCenter(vec, direction);
        double squaredDistanceTo = start.squaredDistanceTo(vec2);
        if (squaredDistanceTo <= d && squaredDistanceTo < d2) {
            BlockHitResult blockHitResult = raycastFace(start, vec, direction, vec2);
            if (blockHitResult != null) {
                return blockHitResult;
            }
        }

        BlockHitResult blockHitResult2 = null;
        double d4 = Math.min(d2, d + 1.0E-6);
        Axis axis = direction.getAxis();

        for (double d5 : HIT_OFFSETS) {
            for (double d6 : HIT_OFFSETS) {
                Vec3d vec3 = switch (axis) {
                    case X -> new Vec3d(vec.getX() + (direction == Direction.EAST ? 1.0 : 0.0), vec.getY() + d5, vec.getZ() + d6);
                    case Y -> new Vec3d(vec.getX() + d5, vec.getY() + (direction == Direction.UP ? 1.0 : 0.0), vec.getZ() + d6);
                    case Z -> new Vec3d(vec.getX() + d5, vec.getY() + d6, vec.getZ() + (direction == Direction.SOUTH ? 1.0 : 0.0));
                };
                double squaredDistanceTo2 = start.squaredDistanceTo(vec3);
                if (!(squaredDistanceTo2 > d) && !(squaredDistanceTo2 >= d4)) {
                    BlockHitResult blockHitResult3 = raycastFace(start, vec, direction, vec3);
                    if (blockHitResult3 != null) {
                        blockHitResult2 = blockHitResult3;
                        d4 = squaredDistanceTo2;
                    }
                }
            }
        }

        return blockHitResult2;
    }

    private static BlockHitResult raycastFace(Vec3d start, BlockPos o, Direction direction, Vec3d vec) {
        Vec3d end = vec.subtract(Vec3d.of(direction.getVector()).multiply(0.001));
        BlockHitResult blockHitResult = mc.world.raycast(new RaycastContext(start, end, ShapeType.OUTLINE, FluidHandling.NONE, mc.player));
        return blockHitResult.getType() == Type.BLOCK && blockHitResult.getBlockPos().equals(o) && blockHitResult.getSide() == direction ? blockHitResult : null;
    }

    private boolean isAimingAt(BlockHitResult blockHitResult) {
        return !(this.wallRange.getValue() > 0.0F) && !mc.world.getBlockState(blockHitResult.getBlockPos()).isReplaceable()
            ? TargetPlaceUtil.verifySentRotation(blockHitResult)
            : TargetPlaceUtil.sentLookHits(blockHitResult.getBlockPos());
    }

    private static boolean isFaceVisible(BlockPos pos, Direction direction, Vec3d vec) {
        Vec3d vec2 = vec.subtract(TargetPlaceUtil.faceCenter(pos, direction));
        return vec2.dotProduct(Vec3d.of(direction.getVector())) >= 0.0;
    }

    private static boolean isInteractable(Block block) {
        return block instanceof BlockWithEntity
            || block == Blocks.CRAFTING_TABLE
            || block instanceof DoorBlock
            || block instanceof TrapdoorBlock
            || block instanceof FenceGateBlock
            || block instanceof LeverBlock
            || block instanceof ButtonBlock
            || block instanceof NoteBlock
            || block instanceof AnvilBlock;
    }

    final void tryPrePlaceFloor(List<BlockPos> pos) {
        if (!pos.isEmpty() && this.ready()) {
            Hand placementHand = this.placementHand();
            int slot = placementHand == Hand.MAIN_HAND ? this.getPlacementSlot() : -1;
            ItemStack stack = placementHand == Hand.OFF_HAND
                ? mc.player.getOffHandStack()
                : (slot >= 0 ? mc.player.getInventory().getStack(slot) : ItemStack.EMPTY);
            if (this.usable(stack) && stack.getItem() instanceof BlockItem) {
                boolean rotate = this.rotate.getValue();
                PlacementSession helper = new PlacementSession(placementHand, slot, rotate, true);

                try {
                    for (BlockPos blockPos : pos) {
                        if (!mc.world.getBlockState(blockPos).isReplaceable()
                            && mc.world.getEntitiesByClass(PlayerEntity.class, new Box(blockPos), LivingEntity::isAlive).isEmpty()) {
                            BlockHitResult blockHitResult = this.searchPlacementHit(blockPos, Set.of(), false);
                            if (blockHitResult != null && !blockHitResult.getBlockPos().equals(blockPos)) {
                                if (!helper.ensureSlot()) {
                                    return;
                                }

                                if (!this.usable(mc.player.getStackInHand(helper.hand))) {
                                    return;
                                }

                                helper.ensureLook(blockHitResult);
                                boolean flag3 = !mc.player.isSneaking() && isInteractable(mc.world.getBlockState(blockHitResult.getBlockPos()).getBlock());
                                if (flag3) {
                                    TargetPlaceUtil.sendSneak(true);
                                }

                                try {
                                    TargetPlaceUtil.withPlacer(
                                        this,
                                        () -> mc.interactionManager
                                            .sendSequencedPacket(
                                                mc.world, sequence -> new PlayerInteractBlockC2SPacket(helper.hand, blockHitResult, sequence)
                                            )
                                    );
                                } finally {
                                    if (flag3) {
                                        TargetPlaceUtil.sendSneak(false);
                                    }
                                }
                            }
                        }
                    }
                } finally {
                    helper.close();
                }
            }
        }
    }

    private void sendLook(float yaw, float pitch) {
        mc.player.networkHandler.sendPacket(new LookAndOnGround(yaw, pitch, mc.player.isOnGround(), mc.player.horizontalCollision));
    }

    private boolean attempt(PlacementSession helper, BlockPos o, BlockHitResult blockHitResult, long timeMs) {
        if (!helper.ensureSlot()) {
            return false;
        } else if (!this.usable(mc.player.getStackInHand(helper.hand))) {
            return false;
        } else {
            helper.ensureLook(blockHitResult);
            boolean flag2 = !mc.player.isSneaking()
                && !blockHitResult.getBlockPos().equals(o)
                && isInteractable(mc.world.getBlockState(blockHitResult.getBlockPos()).getBlock());
            if (flag2) {
                TargetPlaceUtil.sendSneak(true);
            }

            boolean[] flags = new boolean[]{false};

            try {
                TargetPlaceUtil.withPlacer(
                    this,
                    () -> {
                        if (helper.packetMode) {
                            mc.interactionManager
                                .sendSequencedPacket(mc.world, sequence -> new PlayerInteractBlockC2SPacket(helper.hand, blockHitResult, sequence));
                            flags[0] = true;
                        } else {
                            flags[0] = mc.interactionManager.interactBlock(mc.player, helper.hand, blockHitResult).isAccepted();
                        }
                    }
                );
            } finally {
                if (flag2) {
                    TargetPlaceUtil.sendSneak(false);
                }
            }

            BlockPos immutable = o.toImmutable();
            if (!flags[0]) {
                this.retryAfterAge.put(immutable, mc.player.age + 1);
                return false;
            } else {
                boolean seenSolid = !helper.packetMode && !mc.world.getBlockState(immutable).isReplaceable();
                this.placedBlocks.put(immutable, new PlacedBlock(timeMs, seenSolid));
                this.retryAfterAge.remove(immutable);
                this.lastPlaceAge = mc.player.age;
                if (this.swing.getValue()) {
                    mc.player.swingHand(helper.hand);
                }

                if (this.isRenderEnabled()) {
                    this.placeRenderer.add(immutable);
                }

                return true;
            }
        }
    }

    private int getPlacementSlot() {
        int selectedSlot = mc.player.getInventory().getSelectedSlot();
        if (this.usable(mc.player.getMainHandStack())) {
            return selectedSlot;
        } else {
            int i = this.useInventory.getValue() && this.canSwapFromInventory() ? 36 : 9;

            for (int j = 0; j < i; j++) {
                if (this.usable(mc.player.getInventory().getStack(j))) {
                    return j;
                }
            }

            return -1;
        }
    }

    private boolean canSwapFromInventory() {
        return mc.player.currentScreenHandler == mc.player.playerScreenHandler && mc.player.playerScreenHandler.getCursorStack().isEmpty();
    }

    private void swapSlots(int slotId, int button) {
        mc.interactionManager.clickSlot(mc.player.playerScreenHandler.syncId, slotId, button, SlotActionType.SWAP, mc.player);
    }

    private void selectSlot(int slot) {
        if (mc.player.getInventory().getSelectedSlot() != slot) {
            mc.player.getInventory().setSelectedSlot(slot);
            mc.interactionManager.syncSelectedSlot();
        }
    }

    @Environment(EnvType.CLIENT)
    private record AimedCell(BlockPos cell, int age) {
    }

    @Environment(EnvType.CLIENT)
    private record PlacedBlock(long timeMs, boolean seenSolid) {
    }

    @Environment(EnvType.CLIENT)
    private record BreakProgress(int entityId, int progress, long timeMs) {
    }

    @Environment(EnvType.CLIENT)
    private final class PlacementSession {
        final Hand hand;
        final int slot;
        final boolean useTempLook;
        final boolean packetMode;
        final int originalSelected;
        final float originalYaw;
        final float originalPitch;
        boolean slotAcquired;
        boolean inventorySwap;
        int screenSlot;
        boolean tempLookActive;
        float lastTempYaw;
        float lastTempPitch;

        PlacementSession(Hand hand, int slot, boolean useTempLook, boolean packetMode) {
            this.hand = hand;
            this.slot = slot;
            this.useTempLook = useTempLook;
            this.packetMode = packetMode;
            this.originalSelected = IMinecraft.mc.player.getInventory().getSelectedSlot();
            this.originalYaw = IMinecraft.mc.player.lastYawClient;
            this.originalPitch = IMinecraft.mc.player.lastPitchClient;
        }

        boolean ensureSlot() {
            if (this.slotAcquired) {
                return true;
            } else {
                if (this.hand == Hand.MAIN_HAND && this.slot != this.originalSelected) {
                    this.inventorySwap = this.slot >= 9 || CombatPlacer.this.switchMode.is("Alternative");
                    this.screenSlot = this.slot < 9 ? this.slot + 36 : this.slot;
                    if (this.inventorySwap) {
                        if (!CombatPlacer.this.canSwapFromInventory()) {
                            return false;
                        }

                        CombatPlacer.this.swapSlots(this.screenSlot, this.originalSelected);
                    } else {
                        CombatPlacer.this.selectSlot(this.slot);
                    }
                }

                this.slotAcquired = true;
                return true;
            }
        }

        void ensureLook(BlockHitResult blockHitResult) {
            if (this.useTempLook) {
                if (!this.tempLookActive || !TargetPlaceUtil.rayHitsBlock(blockHitResult.getBlockPos(), this.lastTempYaw, this.lastTempPitch)) {
                    float[] snappedAnglesTo = TargetPlaceUtil.snappedAnglesTo(blockHitResult.getPos());
                    CombatPlacer.this.sendLook(snappedAnglesTo[0], snappedAnglesTo[1]);
                    this.lastTempYaw = snappedAnglesTo[0];
                    this.lastTempPitch = snappedAnglesTo[1];
                    this.tempLookActive = true;
                }
            }
        }

        void close() {
            if (this.tempLookActive) {
                CombatPlacer.this.sendLook(this.originalYaw, this.originalPitch);
                this.tempLookActive = false;
            }

            if (this.slotAcquired) {
                if (this.inventorySwap) {
                    CombatPlacer.this.swapSlots(this.screenSlot, this.originalSelected);
                } else if (this.hand == Hand.MAIN_HAND && !CombatPlacer.this.switchMode.is("Normal")) {
                    CombatPlacer.this.selectSlot(this.originalSelected);
                }

                this.slotAcquired = false;
            }
        }
    }
}
