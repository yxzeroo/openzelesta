package zelesta.topka.features.module.impl.utils;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.block.AbstractTorchBlock;
import net.minecraft.block.AnvilBlock;
import net.minecraft.block.BedBlock;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.ButtonBlock;
import net.minecraft.block.CraftingTableBlock;
import net.minecraft.block.DoorBlock;
import net.minecraft.block.FenceGateBlock;
import net.minecraft.block.LeverBlock;
import net.minecraft.block.NoteBlock;
import net.minecraft.block.RespawnAnchorBlock;
import net.minecraft.block.TrapdoorBlock;
import net.minecraft.block.WallMountedBlock;
import net.minecraft.block.WallRedstoneTorchBlock;
import net.minecraft.block.WallTorchBlock;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.network.ClientPlayerInteractionManager;
import net.minecraft.item.BlockItem;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.network.packet.c2s.play.PlayerActionC2SPacket;
import net.minecraft.network.packet.c2s.play.PlayerActionC2SPacket.Action;
import net.minecraft.network.packet.c2s.play.UpdateSelectedSlotC2SPacket;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult.Type;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;
import net.minecraft.world.RaycastContext.FluidHandling;
import net.minecraft.world.RaycastContext.ShapeType;
import net.minecraft.world.attribute.EnvironmentAttributes;
import zelesta.topka.features.module.api.Category;
import zelesta.topka.features.module.api.Module;
import zelesta.topka.features.module.api.ModuleInfo;
import zelesta.topka.features.module.api.settings.impl.BooleanSetting;
import zelesta.topka.features.module.api.settings.impl.ModeSetting;
import zelesta.topka.features.module.api.settings.impl.MultiBooleanSetting;
import zelesta.topka.features.module.api.settings.impl.SliderSetting;
import zelesta.topka.features.module.impl.combat.AutoTotem;
import zelesta.topka.other.manager.event_impl.EventTick;
import zelesta.topka.other.manager.event_impl.InteractBlockEvent;
import zelesta.topka.other.manager.event_impl.WorldLoadEvent;
import zelesta.topka.other.manager.events.orbit.EventHandler;
import zelesta.topka.other.utils.math.InvUtil;
import zelesta.topka.other.utils.other.Instance;
import zelesta.topka.other.utils.player.TargetPlaceUtil;

@ModuleInfo(
    name = "ErrorKillerFlager",
    desc = "Breaks levers & places",
    category = Category.OTHER
)
@Environment(EnvType.CLIENT)
public class ErrorKillerFlager extends Module {
    private final ModeSetting breakMode = new ModeSetting(this, "Break mode", "Instant", "Legit");
    private final ModeSetting method = new ModeSetting(this, "Method", "Auto", "Fluid", "Packet")
        .setVisible(() -> this.breakMode.is("Instant"));
    private final ModeSetting fluid = new ModeSetting(this, "Fluid", "Auto", "Water", "Lava")
        .setVisible(() -> this.breakMode.is("Instant") && !this.method.is("Packet"));
    private final SliderSetting placeDelay = new SliderSetting(this, "Place delay", 0.0F, 0.0F, 1000.0F, 10.0F);
    private final BooleanSetting triggerOnNeighbors = new BooleanSetting(this, "Trigger on neighbors", true);
    private final BooleanSetting autoPlace = new BooleanSetting(this, "Auto place", true);
    private final ModeSetting blocks = new ModeSetting(this, "Blocks", "Any Block", "Web & Full", "Cobweb Only");
    private final BooleanSetting keepSprint = new BooleanSetting(this, "Keep sprint", true);
    private final MultiBooleanSetting torches = new MultiBooleanSetting(
        this, "Targets", new BooleanSetting("Levers", true), new BooleanSetting("Buttons", true), new BooleanSetting("Torches", false)
    );
    private static final long BREAK_TIMEOUT_MILLIS = 3000L;
    private static final double[] HIT_OFFSETS = new double[]{0.1, 0.9, 0.25, 0.75, 0.5};
    private static final double[] DOUBLES2 = new double[]{0.5, 0.25, 0.75};
    private State state = State.IDLE;
    private BlockPos triggerPos;
    private BlockHitResult blockHitResult;
    private Direction direction = Direction.UP;
    private Hand bucketHand = Hand.MAIN_HAND;
    private int previousSlot = -1;
    private ItemSlot itemSlot;
    private boolean wasSprinting;
    private boolean performingAction;
    private long nextStepMillis;
    private long breakStartMillis;

    public static ErrorKillerFlager get() {
        return Instance.get(ErrorKillerFlager.class);
    }

    @Override
    public void onDisable() {
        super.onDisable();
        this.reset(true);
    }

    @EventHandler
    public void onWorldLoad(WorldLoadEvent event) {
        this.reset(false);
    }

    @EventHandler
    public void onInteractBlock(InteractBlockEvent event) {
        if (this.performingAction
            || this.state != State.IDLE
            || mc.player == null
            || mc.world == null
            || mc.interactionManager == null
            || mc.getNetworkHandler() == null
            || mc.currentScreen != null
            || event.getPlayer() != mc.player
            || AutoTotem.get().isSwapping()
            || !this.isAllowedBlock(mc.player.getStackInHand(event.getHand()))
        ) {
            return;
        }

        BlockHitResult hitResult = event.getHitResult();
        BlockPos triggerPos = this.locateTriggerPos(hitResult);
        if (triggerPos == null || !mc.world.isInBuildLimit(triggerPos)) {
            return;
        }

        double blockInteractionRange = mc.player.getBlockInteractionRange();
        double squaredDistanceTo = mc.player.getEyePos().squaredDistanceTo(triggerPos.toCenterPos());
        double d2 = blockInteractionRange + 1.0;
        if (!(squaredDistanceTo > d2 * d2)) {
            BlockHitResult placementHit = this.getPlacementHit(triggerPos, hitResult, this.locateSupport(triggerPos, hitResult));
            event.cancel();
            this.triggerPos = triggerPos.toImmutable();
            this.bucketHand = event.getHand();
            this.blockHitResult = placementHit;
            this.direction = hitResult.getSide();
            this.previousSlot = mc.player.getInventory().getSelectedSlot();
            this.wasSprinting = this.keepSprint.getValue() && (mc.player.isSprinting() || mc.options.sprintKey.isPressed());
            this.itemSlot = null;
            if (this.breakMode.is("Legit")) {
                this.startBreaking();
            } else {
                this.breakTarget();
            }
        }
    }

    @EventHandler
    public void onTick(EventTick event) {
        if (this.state == State.IDLE) {
            return;
        }

        boolean flag3;
        if (mc.player == null || mc.world == null || mc.interactionManager == null || mc.getNetworkHandler() == null) {
            flag3 = false;
        } else if (this.triggerPos != null && mc.world.isInBuildLimit(this.triggerPos)) {
            double blockInteractionRange = mc.player.getBlockInteractionRange();
            double squaredDistanceTo = mc.player.getEyePos().squaredDistanceTo(this.triggerPos.toCenterPos());
            double d2 = blockInteractionRange + 1.5;
            if (squaredDistanceTo > d2 * d2) {
                flag3 = true;
            } else {
                long currentTimeMillis = System.currentTimeMillis();
                int ordinal = this.state.ordinal();
                if (ordinal != 1) {
                    if (ordinal - 1 != 1) {
                        if (ordinal - 2 == 1) {
                            if (currentTimeMillis < this.nextStepMillis) {
                                return;
                            }

                            if (!this.isTriggerBlock(mc.world.getBlockState(this.triggerPos))) {
                                this.runWithoutRetrigger(()->{
                                    this.autoPlaceBlock(this.blockHitResult);
                                    this.restoreSprint();
                                });
                            }
                        }

                        this.reset(true);
                    } else if (currentTimeMillis >= this.nextStepMillis) {
                        this.runWithoutRetrigger(()->{
                            this.scoopFluid(this.triggerPos, this.itemSlot);
                            this.restoreSlot();
                            if (!this.isTriggerBlock(mc.world.getBlockState(this.triggerPos))) {
                                this.autoPlaceBlock(this.blockHitResult);
                            }

                            this.restoreSprint();
                        });

                        this.reset(true);
                        return;
                    }

                    return;
                }

                if (this.isTargetGone()) {
                    long longValue = this.placeDelay.getValue().longValue();
                    if (longValue <= 0L) {
                        this.runWithoutRetrigger(()->{
                            this.autoPlaceBlock(this.blockHitResult);
                            this.restoreSprint();
                        });

                        this.reset(true);
                    } else {
                        this.nextStepMillis = currentTimeMillis + longValue;
                        this.state = State.PLACING;
                    }

                    return;
                }

                if (currentTimeMillis - this.breakStartMillis <= BREAK_TIMEOUT_MILLIS) {
                    mc.interactionManager.updateBlockBreakingProgress(this.triggerPos, this.direction);
                    return;
                }

                flag3 = true;
            }
        } else {
            flag3 = true;
        }

        this.reset(flag3);
    }

    private void startBreaking() {
        mc.interactionManager.attackBlock(this.triggerPos, this.direction);
        mc.player.swingHand(Hand.MAIN_HAND);
        this.breakStartMillis = System.currentTimeMillis();
        this.state = State.BREAKING;
    }

    private void breakTarget() {
        String mode = this.method.getValue();
        boolean fluid = switch (mode) {
            case "Fluid" -> true;
            case "Packet" -> false;
            default -> !mc.player.getAbilities().creativeMode;
        };
        if (fluid) {
            if (this.startFluidPlacement()) {
                return;
            }

            if (mode.equals("Fluid")) {
                this.reset(true);
                return;
            }
        }

        this.startBlockPlacement();
    }

    private boolean startFluidPlacement() {
        if (mc.world.getFluidState(this.triggerPos).isStill()) {
            this.runWithoutRetrigger(()->{
                this.scoopFluid(this.triggerPos, null);
                this.restoreSlot();
                this.autoPlaceBlock(this.blockHitResult);
                this.restoreSprint();
            });

            this.reset(true);
            return true;
        }

        ItemSlot fluidBucket = this.selectFluidBucket(this.triggerPos);
        if (fluidBucket == null) {
            return false;
        }

        Support support = this.locateSupport(this.triggerPos, this.blockHitResult);
        PlacementAim data = this.aimPlacement(this.triggerPos, support);
        if (data == null) {
            return false;
        }

        BlockHitResult blockHitResult = this.blockHitResult;
        BlockHitResult blockHitResult3;
        if (blockHitResult != null) {
            if (support != null) {
                if (data.support().pos().equals(support.pos())) {
                    blockHitResult3 = data.support().face() == support.face() ? new BlockHitResult(
                        data.point(),
                        data.support().face(),
                        data.support().pos(),
                        false
                    ) : blockHitResult;
                } else {
                    blockHitResult3 = blockHitResult;
                }
            } else {
                blockHitResult3 = blockHitResult;
            }
        } else {
            blockHitResult3 = new BlockHitResult(data.point(), data.support().face(), data.support().pos(), false);
        }

        this.blockHitResult = blockHitResult3;
        long longValue = this.placeDelay.getValue().longValue();
        if (longValue <= 0L) {
            boolean[] flags = new boolean[1];
            this.runWithoutRetrigger(()->{
                flags[0] = this.useItemFrom(fluidBucket, data.angles());
                this.restoreSprint();
            });

            if (!flags[0]) {
                return false;
            }

            this.itemSlot = fluidBucket;
            this.nextStepMillis = System.currentTimeMillis() + 50L;
            this.state = State.DRAINING;
            return true;
        }

        boolean[] flags2 = new boolean[1];
        this.runWithoutRetrigger(()->{
            flags2[0] = this.useItemFrom(fluidBucket, data.angles());
            this.restoreSprint();
        });

        if (!flags2[0]) {
            return false;
        }

        this.itemSlot = fluidBucket;
        this.nextStepMillis = longValue + System.currentTimeMillis();
        this.state = State.DRAINING;
        return true;
    }

    private void startBlockPlacement() {
        long longValue = this.placeDelay.getValue().longValue();
        BlockPos blockPos = this.triggerPos;
        Direction direction = this.direction;
        BlockHitResult blockHitResult = this.blockHitResult;
        this.runWithoutRetrigger(()->{
            mc.player.swingHand(Hand.MAIN_HAND);
            InvUtil.sendSequencedPacket(sequence -> new PlayerActionC2SPacket(Action.START_DESTROY_BLOCK, blockPos, direction, sequence));
            InvUtil.sendSequencedPacket(sequence2 -> new PlayerActionC2SPacket(Action.STOP_DESTROY_BLOCK, blockPos, direction, sequence2));
            if (this.autoPlace.getValue()
                || mc.player.getAbilities().creativeMode
                || mc.world.getBlockState(blockPos).getHardness(mc.world, blockPos) <= 0.0F
            ) {
                mc.world.removeBlock(blockPos, false);
            }

            if (longValue <= 0L) {
                this.autoPlaceBlock(blockHitResult);
            }

            this.restoreSprint();
        });

        if (longValue > 0L) {
            this.nextStepMillis = longValue + System.currentTimeMillis();
            this.state = State.PLACING;
        } else {
            this.reset(true);
        }
    }

    private boolean useItemFrom(ItemSlot data, float[] floats) {
        if (data.hand() == Hand.MAIN_HAND) {
            this.selectSlot(data.slot());
        }

        return this.interactItemAt(data.hand(), floats).isAccepted();
    }

    private void scoopFluid(BlockPos pos, ItemSlot data) {
        if (mc.world.getFluidState(pos).isStill()) {
            ItemSlot emptyBucket = this.selectEmptyBucket(data);
            if (emptyBucket != null) {
                float[] aimAtFluid = this.aimAtFluid(pos);
                if (aimAtFluid != null) {
                    if (emptyBucket.hand() == Hand.MAIN_HAND) {
                        this.selectSlot(emptyBucket.slot());
                    }

                    this.interactItemAt(emptyBucket.hand(), aimAtFluid);
                }
            }
        }
    }

    private ActionResult interactItemAt(Hand hand, float[] floats) {
        float yaw = mc.player.getYaw();
        float pitch = mc.player.getPitch();
        boolean flag3 = false;
        ActionResult actionResult;
        try {
            flag3 = true;
            mc.player.setYaw(floats[0]);
            mc.player.setPitch(floats[1]);
            actionResult = mc.interactionManager.interactItem(mc.player, hand);
            flag3 = false;
        } finally {
            if (flag3) {
                mc.player.setYaw(yaw);
                mc.player.setPitch(pitch);
            }
        }

        ActionResult actionResult2 = actionResult;
        mc.player.setYaw(yaw);
        mc.player.setPitch(pitch);
        return actionResult2;
    }

    private void autoPlaceBlock(BlockHitResult blockHitResult) {
        if (!this.autoPlace.getValue() || blockHitResult == null) {
            return;
        }

        double blockInteractionRange = mc.player.getBlockInteractionRange();
        double squaredDistanceTo = mc.player.getEyePos().squaredDistanceTo(blockHitResult.getPos());
        double d2 = blockInteractionRange + 0.5;
        if (squaredDistanceTo > d2 * d2) {
            return;
        }

        this.restoreSlot();
        if (!(mc.player.getStackInHand(this.bucketHand).getItem() instanceof BlockItem)) {
            return;
        }

        BlockState blockState = mc.world.getBlockState(blockHitResult.getBlockPos());
        boolean flag3;
        if (mc.player.isSneaking()) {
            flag3 = false;
        } else if (this.isInteractableBlock(blockState)) {
            flag3 = true;
            TargetPlaceUtil.sendSneak(true);
        } else {
            flag3 = false;
        }

        try {
            ClientPlayerInteractionManager clientPlayerInteractionManager = mc.interactionManager;
            ClientPlayerEntity player = mc.player;
            if (clientPlayerInteractionManager.interactBlock(player, this.bucketHand, blockHitResult).isAccepted()) {
                mc.player.swingHand(this.bucketHand);
            }
        } finally {
            if (flag3) {
                TargetPlaceUtil.sendSneak(false);
            }
        }
    }

    private void runWithoutRetrigger(Runnable action) {
        this.performingAction = true;
        try {
            action.run();
        } finally {
            this.performingAction = false;
        }
    }

    private void reset(boolean flag3) {
        if (flag3) {
            this.restoreSlot();
        }

        this.state = State.IDLE;
        this.triggerPos = null;
        this.blockHitResult = null;
        this.bucketHand = Hand.MAIN_HAND;
        this.previousSlot = -1;
        this.itemSlot = null;
        this.wasSprinting = false;
        this.performingAction = false;
    }

    private void restoreSlot() {
        if (this.previousSlot >= 0) {
            int previousSlot = this.previousSlot;
            if (previousSlot <= 8 && mc.player != null && mc.getNetworkHandler() != null) {
                this.selectSlot(this.previousSlot);
            }
        }
    }

    private void selectSlot(int selectedSlot) {
        if (selectedSlot >= 0 && selectedSlot <= 8 && mc.player != null && mc.getNetworkHandler() != null && mc.player.getInventory().getSelectedSlot() != selectedSlot) {
            mc.player.getInventory().setSelectedSlot(selectedSlot);
            mc.getNetworkHandler().sendPacket(new UpdateSelectedSlotC2SPacket(selectedSlot));
        }
    }

    private void restoreSprint() {
        if (this.wasSprinting && mc.player != null && !mc.options.sneakKey.isPressed() && mc.options.forwardKey.isPressed()) {
            mc.player.setSprinting(true);
        }
    }

    private BlockPos locateTriggerPos(BlockHitResult blockHitResult) {
        BlockPos blockPos = blockHitResult.getBlockPos();
        if (this.isTriggerBlock(mc.world.getBlockState(blockPos))) {
            return blockPos;
        }

        if (!this.triggerOnNeighbors.getValue()) {
            return null;
        }

        BlockPos offset = blockPos.offset(blockHitResult.getSide());
        return this.isTriggerBlock(mc.world.getBlockState(offset)) ? offset : null;
    }

    private boolean isTriggerBlock(BlockState state) {
        Block block = state.getBlock();
        MultiBooleanSetting multiBooleanSetting;
        String text;
        if (block instanceof LeverBlock) {
            multiBooleanSetting = this.torches;
            text = "Levers";
        } else {
            if (!(block instanceof ButtonBlock)) {
                return block instanceof AbstractTorchBlock && this.torches.getValue("Torches");
            }

            multiBooleanSetting = this.torches;
            text = "Buttons";
        }

        return multiBooleanSetting.getValue(text);
    }

    private boolean isTargetGone() {
        return !this.isTriggerBlock(mc.world.getBlockState(this.triggerPos)) && !mc.world.getFluidState(this.triggerPos).isStill();
    }

    private boolean isAllowedBlock(ItemStack stack) {
        if (stack == null || stack.isEmpty() || !(stack.getItem() instanceof BlockItem blockItem)) {
            return false;
        }

        return switch (this.blocks.getValue()) {
            case "Cobweb Only" -> stack.isOf(Items.COBWEB);
            case "Web & Full" -> stack.isOf(Items.COBWEB) || blockItem.getBlock().getDefaultState().isFullCube(mc.world, BlockPos.ORIGIN);
            default -> true;
        };
    }

    private Support locateSupport(BlockPos pos, BlockHitResult blockHitResult) {
        if (blockHitResult != null && blockHitResult.getBlockPos().offset(blockHitResult.getSide()).equals(pos)) {
            BlockState blockState = mc.world.getBlockState(blockHitResult.getBlockPos());
            if (!blockState.isAir() && !blockState.isReplaceable()) {
                return new Support(blockHitResult.getBlockPos().toImmutable(), blockHitResult.getSide());
            }
        }

        Direction attachmentDirection = this.getAttachmentDirection(mc.world.getBlockState(pos));
        if (attachmentDirection != null) {
            BlockPos offset = pos.offset(attachmentDirection.getOpposite());
            BlockState blockState2 = mc.world.getBlockState(offset);
            if (!blockState2.isAir() && !blockState2.isReplaceable()) {
                return new Support(offset.toImmutable(), attachmentDirection);
            }
        }

        for (Direction direction : Direction.values()) {
            BlockPos pos3 = pos.offset(direction);
            BlockState blockState3 = mc.world.getBlockState(pos3);
            if (!blockState3.isAir() && !blockState3.isReplaceable()) {
                return new Support(pos3.toImmutable(), direction.getOpposite());
            }
        }

        return null;
    }

    private Direction getAttachmentDirection(BlockState state) {
        Block block = state.getBlock();
        if (block instanceof WallMountedBlock) {
            return switch (state.get(WallMountedBlock.FACE)) {
                case FLOOR -> Direction.UP;
                case CEILING -> Direction.DOWN;
                case WALL -> state.get(WallMountedBlock.FACING);
            };
        }

        if (block instanceof WallRedstoneTorchBlock) {
            return state.get(WallRedstoneTorchBlock.FACING);
        }

        if (block instanceof WallTorchBlock) {
            return state.get(WallTorchBlock.FACING);
        }

        return block instanceof AbstractTorchBlock ? Direction.UP : null;
    }

    private BlockHitResult getPlacementHit(BlockPos pos, BlockHitResult blockHitResult, Support support) {
        if (blockHitResult != null && blockHitResult.getBlockPos().offset(blockHitResult.getSide()).equals(pos)) {
            return blockHitResult;
        }

        if (support != null) {
            return new BlockHitResult(TargetPlaceUtil.faceCenter(support.pos(), support.face()), support.face(), support.pos(), false);
        }

        return null;
    }

    private PlacementAim aimPlacement(BlockPos pos, Support support) {
        Vec3d eyePos = mc.player.getEyePos();
        double blockInteractionRange = mc.player.getBlockInteractionRange();
        float[] angles = new float[]{mc.player.getYaw(), mc.player.getPitch()};
        BlockHitResult blockHitResult = this.raycast(eyePos, angles, blockInteractionRange, FluidHandling.NONE);
        if (blockHitResult.getType() == Type.BLOCK && blockHitResult.getBlockPos().offset(blockHitResult.getSide()).equals(pos)) {
            return new PlacementAim(new Support(blockHitResult.getBlockPos().toImmutable(), blockHitResult.getSide()), blockHitResult.getPos(), angles);
        }

        if (support != null) {
            PlacementAim data = this.aimAtFace(support, eyePos, blockInteractionRange);
            if (data != null) {
                return data;
            }
        }

        for (Direction direction : Direction.values()) {
            BlockPos offset = pos.offset(direction);
            Direction opposite = direction.getOpposite();
            if (support == null || !offset.equals(support.pos()) || opposite != support.face()) {
                BlockState blockState = mc.world.getBlockState(offset);
                if (!blockState.isAir() && !blockState.isReplaceable()) {
                    PlacementAim data3 = this.aimAtFace(new Support(offset.toImmutable(), opposite), eyePos, blockInteractionRange);
                    if (data3 != null) {
                        return data3;
                    }
                }
            }
        }

        return null;
    }

    private PlacementAim aimAtFace(Support support, Vec3d vec, double d) {
        BlockPos pos = support.pos();
        Direction face = support.face();
        double depth = switch (face) {
            case DOWN, WEST, NORTH -> 0.0;
            default -> 1.0;
        };

        for (double first : HIT_OFFSETS) {
            for (double second : HIT_OFFSETS) {
                Vec3d point = switch (face.getAxis()) {
                    case X -> new Vec3d(pos.getX() + depth, pos.getY() + first, pos.getZ() + second);
                    case Y -> new Vec3d(pos.getX() + first, pos.getY() + depth, pos.getZ() + second);
                    case Z -> new Vec3d(pos.getX() + first, pos.getY() + second, pos.getZ() + depth);
                };
                if (!(vec.squaredDistanceTo(point) > d * d)) {
                    float[] angles = TargetPlaceUtil.anglesTo(point);
                    BlockHitResult result = this.raycast(vec, angles, d, FluidHandling.NONE);
                    if (result.getType() == Type.BLOCK && result.getBlockPos().equals(pos) && result.getSide() == face) {
                        return new PlacementAim(support, point, angles);
                    }
                }
            }
        }

        return null;
    }

    private float[] aimAtFluid(BlockPos pos) {
        Vec3d eyePos = mc.player.getEyePos();
        double blockInteractionRange = mc.player.getBlockInteractionRange();
        float[] floats = new float[]{mc.player.getYaw(), mc.player.getPitch()};
        BlockHitResult blockHitResult = this.raycast(eyePos, floats, blockInteractionRange, FluidHandling.SOURCE_ONLY);
        if (blockHitResult.getType() == Type.BLOCK && blockHitResult.getBlockPos().equals(pos)) {
            return floats;
        }

        for (double d : DOUBLES2) {
            for (double d2 : DOUBLES2) {
                for (double d3 : DOUBLES2) {
                    Vec3d vec = new Vec3d(pos.getX() + d, pos.getY() + d2, pos.getZ() + d3);
                    double squaredDistanceTo = eyePos.squaredDistanceTo(vec);
                    if (!(squaredDistanceTo > blockInteractionRange * blockInteractionRange)) {
                        float[] anglesTo = TargetPlaceUtil.anglesTo(vec);
                        BlockHitResult blockHitResult3 = this.raycast(eyePos, anglesTo, blockInteractionRange, FluidHandling.SOURCE_ONLY);
                        if (blockHitResult3.getType() == Type.BLOCK && blockHitResult3.getBlockPos().equals(pos)) {
                            return anglesTo;
                        }
                    }
                }
            }
        }

        return null;
    }

    private BlockHitResult raycast(Vec3d vec, float[] floats, double d, FluidHandling fluidHandling) {
        Vec3d end = vec.add(Vec3d.fromPolar(floats[1], floats[0]).multiply(d));
        return mc.world.raycast(new RaycastContext(vec, end, ShapeType.OUTLINE, fluidHandling, mc.player));
    }

    private ItemSlot selectFluidBucket(BlockPos pos) {
        boolean evaporates = Boolean.TRUE.equals(
            mc.world.getEnvironmentAttributes().getAttributeValue(EnvironmentAttributes.WATER_EVAPORATES_GAMEPLAY, pos)
        );
        switch (this.fluid.getValue()) {
            case "Water":
                return this.locateItemSlot(Items.WATER_BUCKET);
            case "Lava":
                return this.locateItemSlot(Items.LAVA_BUCKET);
            default:
                if (!evaporates) {
                    ItemSlot water = this.locateItemSlot(Items.WATER_BUCKET);
                    if (water != null) {
                        return water;
                    }
                }

                return this.locateItemSlot(Items.LAVA_BUCKET);
        }
    }

    private ItemSlot selectEmptyBucket(ItemSlot data) {
        if (data != null && mc.player.getStackInHand(data.hand()).isOf(Items.BUCKET) && data.hand() == Hand.OFF_HAND) {
            return data;
        }

        if (data != null && data.hand() == Hand.MAIN_HAND && data.slot() >= 0) {
            int slot = data.slot();
            if (slot <= 8 && mc.player.getInventory().getStack(data.slot()).isOf(Items.BUCKET)) {
                return data;
            }
        }

        return this.locateItemSlot(Items.BUCKET);
    }

    private ItemSlot locateItemSlot(Item item) {
        int selectedSlot = mc.player.getInventory().getSelectedSlot();
        if (mc.player.getInventory().getStack(selectedSlot).isOf(item)) {
            return new ItemSlot(Hand.MAIN_HAND, selectedSlot);
        }

        for (int i = 0; i < 9; i++) {
            if (mc.player.getInventory().getStack(i).isOf(item)) {
                return new ItemSlot(Hand.MAIN_HAND, i);
            }
        }

        if (this.bucketHand == Hand.MAIN_HAND) {
            return mc.player.getOffHandStack().isOf(item) ? new ItemSlot(Hand.OFF_HAND, -1) : null;
        }

        return null;
    }

    private boolean isInteractableBlock(BlockState state) {
        if (state.hasBlockEntity()) {
            return true;
        }

        Block block = state.getBlock();
        return block instanceof DoorBlock
            || block instanceof TrapdoorBlock
            || block instanceof FenceGateBlock
            || block instanceof CraftingTableBlock
            || block instanceof AnvilBlock
            || block instanceof NoteBlock
            || block instanceof LeverBlock
            || block instanceof ButtonBlock
            || block instanceof BedBlock
            || block instanceof RespawnAnchorBlock;
    }

    @Environment(EnvType.CLIENT)
    private record PlacementAim(Support support, Vec3d point, float[] angles) {
    }

    @Environment(EnvType.CLIENT)
    private record ItemSlot(Hand hand, int slot) {
    }

    @Environment(EnvType.CLIENT)
    private static enum State {
        IDLE,
        BREAKING,
        DRAINING,
        PLACING;
    }

    @Environment(EnvType.CLIENT)
    private record Support(BlockPos pos, Direction face) {
    }
}
