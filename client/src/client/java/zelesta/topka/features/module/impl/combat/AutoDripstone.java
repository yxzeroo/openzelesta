package zelesta.topka.features.module.impl.combat;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.TrapdoorBlock;
import net.minecraft.block.enums.BlockHalf;
import net.minecraft.client.network.PlayerListEntry;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.BlockItem;
import net.minecraft.item.Items;
import net.minecraft.network.packet.c2s.play.PlayerInteractBlockC2SPacket;
import net.minecraft.network.packet.c2s.play.UpdateSelectedSlotC2SPacket;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Direction.Type;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;
import net.minecraft.world.RaycastContext.FluidHandling;
import net.minecraft.world.RaycastContext.ShapeType;
import zelesta.engine.Client;
import zelesta.topka.features.module.api.Category;
import zelesta.topka.features.module.api.Module;
import zelesta.topka.features.module.api.ModuleInfo;
import zelesta.topka.features.module.api.settings.impl.BooleanSetting;
import zelesta.topka.features.module.api.settings.impl.ModeSetting;
import zelesta.topka.features.module.api.settings.impl.SliderSetting;
import zelesta.topka.other.manager.event_impl.EventTick;
import zelesta.topka.other.manager.event_impl.EventUpdate;
import zelesta.topka.other.manager.event_impl.InteractBlockEvent;
import zelesta.topka.other.manager.events.orbit.EventHandler;
import zelesta.topka.other.utils.aura.ReloadTimer;
import zelesta.topka.other.utils.math.InvUtil;
import zelesta.topka.other.utils.other.Instance;
import zelesta.topka.other.utils.player.PlacementFinder;
import zelesta.topka.other.utils.player.TargetPlaceUtil;

@ModuleInfo(
    name = "AutoDripstone",
    desc = "Drops dripstone trap",
    category = Category.COMBAT
)
@Environment(EnvType.CLIENT)
public class AutoDripstone extends Module {
    private static final double ALIGNED_DISTANCE = 0.8;
    private static final double ARM_AWAY_DISTANCE = 8.0;
    private static final double MAX_TARGET_SPEED = 0.1;
    private static final int MAX_DROP_HEIGHT = 4;
    private static final long MS_PER_TICK = 50L;
    public final ModeSetting mode = new ModeSetting(this, "Mode", "Auto", "Instant");
    public final SliderSetting delay = new SliderSetting(this, "Delay", 0.0F, 0.0F, 15.0F, 1.0F);
    public final BooleanSetting rotate = new BooleanSetting(this, "Rotate", true).setVisible(() -> this.mode.is("Auto"));
    public final BooleanSetting fastOpen = new BooleanSetting(this, "Fast open", true).setVisible(() -> this.mode.is("Auto"));
    public final BooleanSetting placeTrapdoor = new BooleanSetting(this, "Place trapdoor", true).setVisible(() -> this.mode.is("Auto"));
    public final BooleanSetting armAway = new BooleanSetting(this, "Arm when not below", false).setVisible(() -> this.mode.is("Auto"));
    private final ReloadTimer reloadTimer = new ReloadTimer();
    private long nextActionTime;
    private boolean placingInstantly;

    public static AutoDripstone get() {
        return Instance.get(AutoDripstone.class);
    }

    @EventHandler
    public void onUpdate(EventUpdate event) {
        if (this.mode.is("Auto") && mc.player != null && mc.world != null && mc.interactionManager != null) {
            if (this.reloadTimer.finished(this.getDelayMillis()) && System.currentTimeMillis() >= this.nextActionTime) {
                List<PlayerEntity> players = this.collectTargets();
                if (!players.isEmpty()) {
                    BlockPos blockPos = this.pickTrapdoor(players);
                    boolean flag2 = blockPos == null
                        ? this.placeTrapdoor.getValue() && this.tryPlaceTrapdoor(players)
                        : this.useTrapdoor(blockPos, this.horizontalDistanceToTarget(blockPos, players) < 0.8);
                    if (flag2) {
                        this.scheduleNextAction();
                    }
                }
            }
        }
    }

    @EventHandler
    public void onInteractBlock(InteractBlockEvent event) {
        if (this.mode.is("Instant") && !this.placingInstantly && event.getHand() == Hand.MAIN_HAND) {
            if (this.tryInstantDrop(event.getHitResult())) {
                event.cancel();
            }
        }
    }

    @EventHandler
    public void onInstantTick(EventTick event) {
        if (this.mode.is("Instant") && mc.player != null && mc.world != null && mc.currentScreen == null && mc.options.useKey.isPressed()) {
            if (mc.crosshairTarget instanceof BlockHitResult blockHitResult) {
                this.tryInstantDrop(blockHitResult);
            }
        }
    }

    private long getDelayMillis() {
        return Math.round(this.delay.getValue()) * 50L;
    }

    private void scheduleNextAction() {
        PlayerListEntry playerListEntry = mc.getNetworkHandler().getPlayerListEntry(mc.player.getUuid());
        this.nextActionTime = System.currentTimeMillis() + 50L + (playerListEntry == null ? 0 : Math.max(0, playerListEntry.getLatency()));
        this.reloadTimer.reset();
    }

    private boolean useTrapdoor(BlockPos blockPos, boolean flag2) {
        BlockPos down = blockPos.down();
        boolean isOf = mc.world.getBlockState(down).isOf(Blocks.POINTED_DRIPSTONE);
        if (mc.world.getBlockState(blockPos).get(TrapdoorBlock.OPEN)) {
            if (!isOf && this.getDripstoneSlot() != -1) {
                this.aimAtBlock(blockPos);
                this.clickTrapdoor(blockPos);
                return true;
            } else {
                return false;
            }
        } else if (isOf) {
            if (!flag2) {
                return false;
            } else {
                this.aimAtBlock(blockPos);
                this.dropDripstone(blockPos);
                return true;
            }
        } else {
            return this.armDripstone(blockPos, down, flag2);
        }
    }

    private List<PlayerEntity> collectTargets() {
        List<PlayerEntity> players = new ArrayList<>();

        for (PlayerEntity player : mc.world.getPlayers()) {
            if (player != mc.player && player.isAlive() && !player.isSpectator() && !this.isFriend(player)) {
                players.add(player);
            }
        }

        return players;
    }

    private BlockPos pickTrapdoor(List<PlayerEntity> players) {
        double blockInteractionRange = mc.player.getBlockInteractionRange();
        int i = (int)Math.ceil(blockInteractionRange);
        BlockPos blockPos = mc.player.getBlockPos();
        Vec3d eyePos = mc.player.getEyePos();
        BlockPos pos = null;
        double d = this.armAway.getValue() ? ARM_AWAY_DISTANCE : 0.8;

        for (int j = -i; j <= i; j++) {
            for (int k = -i; k <= i; k++) {
                for (int l = -i; l <= i; l++) {
                    BlockPos pos2 = blockPos.add(j, k, l);
                    if (this.isUsableTrapdoor(pos2) && !(eyePos.distanceTo(pos2.toCenterPos()) > blockInteractionRange)) {
                        double d2 = this.horizontalDistanceToTarget(pos2, players);
                        if (d2 < d) {
                            d = d2;
                            pos = pos2;
                        }
                    }
                }
            }
        }

        return pos;
    }

    private boolean isUsableTrapdoor(BlockPos pos) {
        BlockState blockState = mc.world.getBlockState(pos);
        if (blockState.getBlock() instanceof TrapdoorBlock && blockState.get(TrapdoorBlock.HALF) == BlockHalf.BOTTOM) {
            BlockState blockState2 = mc.world.getBlockState(pos.down());
            return blockState2.isAir() || blockState2.isOf(Blocks.POINTED_DRIPSTONE);
        } else {
            return false;
        }
    }

    private double horizontalDistanceToTarget(BlockPos pos, List<PlayerEntity> players) {
        Vec3d centerPos = pos.toCenterPos();
        double maxValue = Double.MAX_VALUE;

        for (PlayerEntity player : players) {
            if (!(player.getY() >= pos.getY())) {
                maxValue = Math.min(maxValue, Math.hypot(centerPos.x - player.getX(), centerPos.z - player.getZ()));
            }
        }

        return maxValue;
    }

    private boolean isFriend(PlayerEntity player) {
        return Client.get().friendManager().isFriend(player.getName().getString());
    }

    private boolean tryPlaceTrapdoor(List<PlayerEntity> players) {
        int trapdoorSlot = this.getTrapdoorSlot();
        if (trapdoorSlot == -1) {
            return false;
        } else {
            double blockInteractionRange = mc.player.getBlockInteractionRange();

            for (PlayerEntity player : players) {
                if (!(Math.hypot(player.getX() - player.lastX, player.getZ() - player.lastZ) > 0.1)) {
                    BlockHitResult blockHitResult = this.searchTrapdoorPlacement(player, blockInteractionRange);
                    if (blockHitResult != null) {
                        if (this.rotate.getValue()) {
                            TargetPlaceUtil.aimAt(blockHitResult.getPos());
                            if (!TargetPlaceUtil.verifySentRotation(blockHitResult)) {
                                return false;
                            }
                        }

                        this.placeSilently(blockHitResult, trapdoorSlot);
                        return true;
                    }
                }
            }

            return false;
        }
    }

    private BlockHitResult searchTrapdoorPlacement(PlayerEntity player, double d) {
        BlockPos pos = BlockPos.ofFloored(player.getX(), player.getEyeY(), player.getZ());
        BlockHitResult blockHitResult = null;

        for (int i = 1; i <= MAX_DROP_HEIGHT; i++) {
            BlockPos pos2 = pos.up(i);
            if (!mc.world.getBlockState(pos2).isReplaceable()) {
                break;
            }

            if (i >= 2) {
                BlockHitResult sideSupport = this.searchSideSupport(pos2, d);
                if (sideSupport != null) {
                    blockHitResult = sideSupport;
                }
            }
        }

        return blockHitResult;
    }

    private BlockHitResult searchSideSupport(BlockPos pos, double d) {
        Vec3d eyePos = mc.player.getEyePos();
        BlockHitResult blockHitResult = null;
        double maxValue = Double.MAX_VALUE;

        for (Direction direction : Type.HORIZONTAL) {
            BlockPos offset = pos.offset(direction);
            Direction opposite = direction.getOpposite();
            if (mc.world.getBlockState(offset).isSideSolidFullSquare(mc.world, offset, opposite)) {
                Vec3d vec = TargetPlaceUtil.faceCenter(offset, opposite);
                Vec3d vec2 = new Vec3d(vec.x, pos.getY() + 0.25, vec.z);
                double distanceTo = eyePos.distanceTo(vec2);
                if (!(distanceTo > d) && !(distanceTo >= maxValue)) {
                    BlockHitResult raycast = mc.world
                        .raycast(new RaycastContext(eyePos, vec2, ShapeType.COLLIDER, FluidHandling.NONE, mc.player));
                    if (raycast.getType() == net.minecraft.util.hit.HitResult.Type.BLOCK && raycast.getBlockPos().equals(offset)) {
                        maxValue = distanceTo;
                        blockHitResult = new BlockHitResult(vec2, opposite, offset, false);
                    }
                }
            }
        }

        return blockHitResult;
    }

    private boolean armDripstone(BlockPos blockPos, BlockPos pos, boolean flag2) {
        int dripstoneSlot = this.getDripstoneSlot();
        if (dripstoneSlot == -1) {
            return false;
        } else {
            float blockInteractionRange = (float)mc.player.getBlockInteractionRange();
            BlockHitResult blockHitResult = PlacementFinder.find(pos, "Strict", blockInteractionRange, blockInteractionRange, pos3 -> false);
            if (blockHitResult == null) {
                return false;
            } else {
                if (this.rotate.getValue()) {
                    TargetPlaceUtil.aimAt(blockHitResult.getPos());
                    if (!TargetPlaceUtil.verifySentRotation(blockHitResult)) {
                        return false;
                    }
                }

                this.placeSilently(blockHitResult, dripstoneSlot);
                if (flag2) {
                    this.dropDripstone(blockPos);
                }

                return true;
            }
        }
    }

    private void dropDripstone(BlockPos blockPos) {
        this.clickTrapdoor(blockPos);
        if (this.fastOpen.getValue()) {
            this.clickTrapdoor(blockPos);
        }
    }

    private void aimAtBlock(BlockPos pos) {
        if (this.rotate.getValue()) {
            TargetPlaceUtil.aimAt(pos.toCenterPos());
        }
    }

    private void placeSilently(BlockHitResult blockHitResult, int selectedSlot2) {
        int selectedSlot = mc.player.getInventory().getSelectedSlot();
        if (selectedSlot != selectedSlot2) {
            this.selectSlot(selectedSlot2);
        }

        TargetPlaceUtil.sendSneak(true);
        InvUtil.sendSequencedPacket(sequence -> new PlayerInteractBlockC2SPacket(Hand.MAIN_HAND, blockHitResult, sequence));
        mc.player.swingHand(Hand.MAIN_HAND);
        TargetPlaceUtil.sendSneak(false);
        if (selectedSlot != selectedSlot2) {
            this.selectSlot(selectedSlot);
        }
    }

    private void clickTrapdoor(BlockPos blockPos) {
        double d = 0.5 + ThreadLocalRandom.current().nextDouble() * 0.1;
        Vec3d pos = new Vec3d(blockPos.getX() + d, blockPos.getY(), blockPos.getZ() + d);
        mc.interactionManager.interactBlock(mc.player, Hand.MAIN_HAND, new BlockHitResult(pos, Direction.DOWN, blockPos, false));
        mc.player.swingHand(Hand.MAIN_HAND);
    }

    private boolean tryInstantDrop(BlockHitResult blockHitResult) {
        if (mc.player != null && mc.world != null && mc.interactionManager != null && !mc.player.isSpectator()) {
            BlockPos blockPos = blockHitResult.getBlockPos();
            BlockState blockState = mc.world.getBlockState(blockPos);
            if (blockState.getBlock() instanceof TrapdoorBlock && !blockState.get(TrapdoorBlock.OPEN)) {
                BlockPos down = blockPos.down();
                Direction side = blockState.get(TrapdoorBlock.FACING);
                BlockPos offset = down.offset(side.getOpposite());
                if (mc.world.getBlockState(down).isReplaceable() && !mc.world.getBlockState(offset).isReplaceable()) {
                    int dripstoneSlot = this.getDripstoneSlot();
                    if (dripstoneSlot != -1 && this.reloadTimer.finished(this.getDelayMillis())) {
                        Vec3d vec = new Vec3d(
                            offset.getX() + 0.5 + side.getOffsetX() * 0.5, offset.getY() + 0.5, offset.getZ() + 0.5 + side.getOffsetZ() * 0.5
                        );
                        double blockInteractionRange = mc.player.getBlockInteractionRange();
                        if (mc.player.getEyePos().squaredDistanceTo(vec) > blockInteractionRange * blockInteractionRange) {
                            return false;
                        } else {
                            this.reloadTimer.reset();
                            this.placingInstantly = true;

                            try {
                                this.placeFromSlot(new BlockHitResult(vec, side, offset, false), dripstoneSlot);
                            } finally {
                                this.placingInstantly = false;
                            }

                            return true;
                        }
                    } else {
                        return false;
                    }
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

    private void placeFromSlot(BlockHitResult hitResult, int selectedSlot2) {
        int selectedSlot = mc.player.getInventory().getSelectedSlot();
        if (selectedSlot != selectedSlot2) {
            this.selectSlot(selectedSlot2);
        }

        if (mc.interactionManager.interactBlock(mc.player, Hand.MAIN_HAND, hitResult).isAccepted()) {
            mc.player.swingHand(Hand.MAIN_HAND);
        }

        if (selectedSlot != selectedSlot2) {
            this.selectSlot(selectedSlot);
        }
    }

    private void selectSlot(int selectedSlot) {
        mc.player.getInventory().setSelectedSlot(selectedSlot);
        mc.player.networkHandler.sendPacket(new UpdateSelectedSlotC2SPacket(selectedSlot));
    }

    private int getDripstoneSlot() {
        for (int i = 0; i < 9; i++) {
            if (mc.player.getInventory().getStack(i).isOf(Items.POINTED_DRIPSTONE)) {
                return i;
            }
        }

        return -1;
    }

    private int getTrapdoorSlot() {
        for (int i = 0; i < 9; i++) {
            if (mc.player.getInventory().getStack(i).getItem() instanceof BlockItem blockItem
                && blockItem.getBlock() instanceof TrapdoorBlock
                && blockItem.getBlock() != Blocks.IRON_TRAPDOOR) {
                return i;
            }
        }

        return -1;
    }
}
