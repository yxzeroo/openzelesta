package zelesta.topka.features.module.impl.movement;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.Iterator;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.block.AnvilBlock;
import net.minecraft.block.BedBlock;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.BlockWithEntity;
import net.minecraft.block.Blocks;
import net.minecraft.block.ButtonBlock;
import net.minecraft.block.CraftingTableBlock;
import net.minecraft.block.DoorBlock;
import net.minecraft.block.FallingBlock;
import net.minecraft.block.FenceGateBlock;
import net.minecraft.block.LeverBlock;
import net.minecraft.block.SnowBlock;
import net.minecraft.block.TntBlock;
import net.minecraft.block.TrapdoorBlock;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.VertexConsumerProvider.Immediate;
import net.minecraft.client.util.BufferAllocator;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.Entity;
import net.minecraft.entity.ExperienceOrbEntity;
import net.minecraft.entity.ItemEntity;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.item.BlockItem;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.network.packet.c2s.play.CloseHandledScreenC2SPacket;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.util.Hand;
import net.minecraft.util.PlayerInput;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult.Type;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Direction.Axis;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;
import net.minecraft.world.RaycastContext.FluidHandling;
import net.minecraft.world.RaycastContext.ShapeType;
import org.joml.Matrix4f;
import zelesta.engine.PreLaunch;
import zelesta.topka.features.module.api.Category;
import zelesta.topka.features.module.api.Module;
import zelesta.topka.features.module.api.ModuleInfo;
import zelesta.topka.features.module.api.settings.impl.BooleanSetting;
import zelesta.topka.features.module.api.settings.impl.ColorSetting;
import zelesta.topka.features.module.api.settings.impl.ModeSetting;
import zelesta.topka.features.module.api.settings.impl.SliderSetting;
import zelesta.topka.features.module.impl.render.EntityEsp;
import zelesta.topka.other.manager.event_impl.EventMoveInput;
import zelesta.topka.other.manager.event_impl.EventRender3D;
import zelesta.topka.other.manager.event_impl.EventUpdate;
import zelesta.topka.other.manager.event_impl.MoveEvent;
import zelesta.topka.other.manager.event_impl.WorldLoadEvent;
import zelesta.topka.other.manager.events.orbit.EventHandler;
import zelesta.topka.other.manager.rotation.FreeLookUtil;
import zelesta.topka.other.manager.rotation.Rotation;
import zelesta.topka.other.manager.rotation.RotationComponent;
import zelesta.topka.other.theme.ThemeProvider;
import zelesta.topka.other.utils.aura.ReloadTimer;
import zelesta.topka.other.utils.colors.ColorUtil;
import zelesta.topka.other.utils.other.Instance;
import zelesta.topka.other.utils.player.MoveUtil;

@ModuleInfo(
    name = "Scaffold",
    desc = "Auto-bridges below you",
    category = Category.MOVEMENT
)
@Environment(EnvType.CLIENT)
public class Scaffold extends Module {
    private static volatile boolean nativeModuleGate = false;

    static {
        PreLaunch.confirmNativeTrust(Scaffold.class);
    }

    public final ModeSetting technique = new ModeSetting(this, "Technique", "Normal", "Breezily", "Eagle", "Telly", "Blatant");
    public final SliderSetting edgeDistance = new SliderSetting(this, "Edge distance", 0.45F, 0.25F, 0.49F, 0.01F)
        .setVisible(() -> this.technique.is("Breezily"));
    public final SliderSetting edgeJitter = new SliderSetting(this, "Edge jitter", 0.025F, 0.0F, 0.05F, 0.005F)
        .setVisible(() -> this.technique.is("Breezily"));
    public final SliderSetting turnSpeed = new SliderSetting(this, "Turn speed", 80.0F, 20.0F, 180.0F, 5.0F)
        .setVisible(() -> this.technique.is("Normal") || this.technique.is("Breezily"));
    public final SliderSetting extend = new SliderSetting(this, "Extend", 1.0F, 0.0F, 3.0F, 1.0F)
        .setVisible(() -> this.technique.is("Blatant"));
    public final SliderSetting placeDelay = new SliderSetting(this, "Place delay", 0.0F, 0.0F, 500.0F, 10.0F);
    public final ModeSetting switchMode = new ModeSetting(this, "Switch", "Silent", "Normal", "Inventory", "None");
    public final ModeSetting sameY = new ModeSetting(this, "Same Y", "Off", "On", "Update on jump");
    public final BooleanSetting autoJump = new BooleanSetting(this, "Auto jump", false).setVisible(() -> !this.technique.is("Telly"));
    public final BooleanSetting allowSneak = new BooleanSetting(this, "Allow sneaking", false);
    public final BooleanSetting safeWalk = new BooleanSetting(this, "Safe walk", true)
        .setVisible(() -> !this.technique.is("Eagle") && !this.technique.is("Telly"));
    public final BooleanSetting render = new BooleanSetting(this, "Render", true);
    public final ModeSetting colorMode = new ModeSetting(this, "Color", "Theme", "Rainbow", "Custom")
        .setVisible(() -> this.render.getValue());
    public final SliderSetting rainbowSpeed = new SliderSetting(this, "Rainbow speed", 1.0F, 0.1F, 4.0F, 0.1F)
        .setVisible(() -> this.render.getValue() && this.colorMode.is("Rainbow"));
    public final SliderSetting fillOpacity = new SliderSetting(this, "Fill opacity", 0.3F, 0.05F, 1.0F, 0.05F)
        .setVisible(() -> this.render.getValue());
    public final ColorSetting fillColor = new ColorSetting(this, "Fill color", -11746561)
        .setVisible(() -> this.render.getValue() && this.colorMode.is("Custom"));
    public final ColorSetting lineColor = new ColorSetting(this, "Line color", -1640449)
        .setVisible(() -> this.render.getValue() && this.colorMode.is("Custom"));
    private static final long SPOT_LIFETIME_MILLIS = 600L;
    private static final int INT_NEG_2147483648 = Integer.MIN_VALUE;
    private static final int ROTATION_PRIORITY = 20;
    private static final int ROTATION_HOLD_TICKS = 10;
    private static final float PITCH_SPEED = 45.0F;
    private static final double[] FACE_OFFSETS = new double[]{0.0, -0.15, 0.15, -0.3, 0.3, -0.42, 0.42};
    private final BufferAllocator bufferAllocator = new BufferAllocator(4096);
    private final ReloadTimer reloadTimer = new ReloadTimer();
    private final ReloadTimer towerTimer = new ReloadTimer();
    private final List<Spot> placedSpots = new ArrayList<>();
    private Pose pose;
    private Rotation rotation;
    private int placeY = Integer.MIN_VALUE;
    private int rotationHoldTicks;
    private int airTicks;
    private long placeDelayMillis;
    private int swappedInventorySlot = -1;
    private int swappedHotbarSlot = -1;
    private int previousSlot = -1;
    private float strafeDirection;
    private double edgeOffset = 0.45;
    private long lastOverAirMillis;

    public static Scaffold get() {
        return Instance.get(Scaffold.class);
    }

    @Override
    public void onEnable() {
        super.onEnable();
        this.resetState();
    }

    @Override
    public void onDisable() {
        super.onDisable();
        this.restoreSlots();
        this.resetState();
    }

    @EventHandler
    public void onWorldLoad(WorldLoadEvent event) {
        this.resetState();
    }

    @EventHandler
    public void onMoveInput(EventMoveInput event) {
        if (!nativeModuleGate || mc.player == null || mc.world == null) {
            return;
        }

        boolean isPaused = this.isPaused();
        if (!isPaused) {
            if (this.technique.is("Breezily")) {
                this.steerBreezily(event);
            }

            if ((this.autoJump.getValue() || this.technique.is("Telly") && this.hasPlaceableBlocks())
                && mc.player.isOnGround()
                && (event.getForward() != 0.0F || event.getStrafe() != 0.0F)
            ) {
                PlayerInput input = event.getInput();
                event.setInput(new PlayerInput(input.forward(), input.backward(), input.left(), input.right(), true, input.sneak(), input.sprint()));
            }
        }

        if (RotationComponent.isRotating()) {
            MoveUtil.fixMovement(event, mc.player.getYaw(), this.cameraYaw());
        }

        if (!isPaused) {
            PlayerInput input2 = event.getInput();
            boolean sneak = input2.sneak();
            boolean sprint = input2.sprint();
            boolean flag2 = this.technique.is("Normal") || this.technique.is("Breezily");
            if (this.rotationHoldTicks > 0 && flag2) {
                mc.player.setSprinting(false);
                sprint = false;
            }

            boolean flag3 = this.technique.is("Eagle");
            if ((flag3 || flag2 != flag3 && this.safeWalk.getValue()) && !input2.jump() && mc.player.isOnGround() && this.hasPlaceableBlocks()) {
                sneak = !this.isNearEdge() ? sneak : true;
            }

            event.setInput(new PlayerInput(input2.forward(), input2.backward(), input2.left(), input2.right(), input2.jump(), sneak, sprint));
        }
    }

    @EventHandler
    public void onMove(MoveEvent event) {
        if (mc.player != null
            && mc.world != null
            && this.technique.is("Blatant")
            && this.safeWalk.getValue()
            && !this.isPaused()
            && !mc.options.jumpKey.isPressed()
            && this.hasPlaceableBlocks()
        ) {
            SafeWalk.clampToLedge(event);
        }
    }

    @EventHandler
    public void onUpdate(EventUpdate event) {
        if (!nativeModuleGate || mc.player == null || mc.world == null || mc.interactionManager == null) {
            return;
        }

        long currentTimeMillis = System.currentTimeMillis();
        this.placedSpots.removeIf(spot -> currentTimeMillis - spot.time() >= SPOT_LIFETIME_MILLIS);
        if (this.rotationHoldTicks > 0) {
            this.rotationHoldTicks--;
        }

        this.airTicks = mc.player.isOnGround() ? 0 : this.airTicks + 1;
        this.pose = null;
        if (!this.isPaused() && this.hasPlaceableBlocks()) {
            float[] floats = this.movementKeys();
            boolean flag = floats[0] != 0.0F || floats[1] != 0.0F;
            boolean flag2 = !flag && mc.options.jumpKey.isPressed();
            boolean flag3 = this.technique.is("Telly") && flag;
            int i = this.updatePlaceY(flag2, flag3);
            if (this.technique.is("Eagle")) {
                this.rotationHoldTicks = 0;
                BlockHitResult blockHitResult = this.crosshairHitAt(i);
                if (blockHitResult != null) {
                    this.placeBlock(blockHitResult, flag2);
                }
            } else if (!flag3 || this.airTicks >= 2) {
                boolean flag4 = this.technique.is("Blatant");
                List<BlockPos> list2 = this.targetPositions(i, floats);
                float f = MathHelper.wrapDegrees(Math.round((flag ? MoveUtil.calcMoveYaw(this.cameraYaw(), floats[0], floats[1]) : this.cameraYaw()) / 45.0F) * 45.0F + 180.0F);

                for (BlockPos var15e : list2) {
                    this.pose = this.choosePlacementPose(var15e, f);
                    if (this.pose != null) {
                        break;
                    }
                }

                if (flag4) {
                    this.rotationHoldTicks = 0;
                    if (this.pose != null) {
                        this.placeBlock(this.pose.hit(), flag2);
                    }
                } else {
                    if (this.pose == null) {
                        if (this.rotationHoldTicks > 0 && !list2.isEmpty()) {
                            this.rotationHoldTicks = 10;
                        }
                    } else {
                        this.rotation = this.pose.rotation();
                        this.rotationHoldTicks = 10;
                    }

                    if (this.rotationHoldTicks != 0 && this.rotation != null) {
                        float turnSpeed;
                        if (flag3) {
                            turnSpeed = 180.0F;
                        } else if (this.isOverEdge()) {
                            turnSpeed = 180.0F;
                        } else {
                            turnSpeed = this.turnSpeed.getValue();
                        }

                        RotationComponent.update(this.rotation, turnSpeed, 45.0F, 3, 20);
                        BlockHitResult blockHitResult2 = this.crosshairHitAmong(list2, i);
                        if (blockHitResult2 != null) {
                            this.placeBlock(blockHitResult2, flag2);
                        }
                    }
                }
            } else if (this.rotationHoldTicks > 0) {
                RotationComponent.update(new Rotation(this.cameraYaw(), mc.player.getPitch()), 180.0F, 45.0F, 3, 20);
            }
        } else {
            this.rotationHoldTicks = 0;
            this.rotation = null;
        }
    }

    private void placeBlock(BlockHitResult blockHitResult, boolean flag) {
        BlockPos offset = blockHitResult.getBlockPos().offset(blockHitResult.getSide());
        if (!this.reloadTimer.finished(this.placeDelayMillis) || this.isObstructedByEntity(offset) || !this.placeFromInventory(blockHitResult)) {
            return;
        }

        this.placedSpots.add(new Spot(offset, System.currentTimeMillis()));
        this.reloadTimer.reset();
        this.placeDelayMillis = this.placeDelay.getValue().longValue();
        if (this.technique.is("Eagle")) {
            this.placeDelayMillis += ThreadLocalRandom.current().nextLong(40L, 91L);
        }

        if (flag && this.technique.is("Blatant")) {
            if (this.towerTimer.finished(1500.0)) {
                mc.player.setVelocity(0.0, -0.28, 0.0);
                this.towerTimer.reset();
            } else {
                mc.player.setVelocity(0.0, 0.42, 0.0);
            }
        }
    }

    private BlockHitResult crosshairHitAt(int i) {
        BlockHitResult blockHitResult = this.raycastBlocks(mc.player.getYaw(), mc.player.getPitch());
        if (blockHitResult.getType() != Type.BLOCK) {
            return null;
        }

        if (!this.isSupportBlock(blockHitResult.getBlockPos())) {
            return null;
        }

        BlockPos offset = blockHitResult.getBlockPos().offset(blockHitResult.getSide());
        if (offset.getY() != i) {
            return null;
        }

        if (!this.isReplaceableState(mc.world.getBlockState(offset))) {
            return null;
        }

        int getX = offset.getX();
        double getX2 = mc.player.getX();
        double d2 = offset.getZ() + 0.5 - mc.player.getZ();
        double d3 = getX + 0.5 - getX2;
        return d2 * d2 + d3 * d3 <= 2.25 ? blockHitResult : null;
    }

    private boolean isPaused() {
        return mc.player.getAbilities().flying || mc.player.isSpectator() || mc.options.sneakKey.isPressed() && !this.allowSneak.getValue();
    }

    private float cameraYaw() {
        return FreeLookUtil.active ? FreeLookUtil.freeYaw : mc.player.getYaw();
    }

    private float[] movementKeys() {
        if (mc.currentScreen != null) {
            return new float[]{0.0F, 0.0F};
        }

        float forward = mc.options.forwardKey.isPressed() ? 1.0F : 0.0F;
        float back = mc.options.backKey.isPressed() ? 1.0F : 0.0F;
        float left = mc.options.leftKey.isPressed() ? 1.0F : 0.0F;
        float right = mc.options.rightKey.isPressed() ? 1.0F : 0.0F;
        return new float[]{forward - back, left - right};
    }

    private int updatePlaceY(boolean flag, boolean flag2) {
        int i = MathHelper.floor(mc.player.getY() + 0.001);
        boolean flag3 = this.sameY.is("Off");
        int placeY = i - 1;
        if ((!flag3 || flag2) && !flag) {
            int placeY2 = this.placeY;
            if (placeY2 != Integer.MIN_VALUE
                && placeY >= this.placeY
                && !mc.player.isOnGround()
                && (!this.sameY.is("Update on jump") || !mc.options.jumpKey.isPressed())
            ) {
                return this.placeY;
            }
        }

        this.placeY = placeY;
        return this.placeY;
    }

    private Vec3d horizontalMotion() {
        return new Vec3d(mc.player.getX() - mc.player.lastX, 0.0, mc.player.getZ() - mc.player.lastZ);
    }

    private List<BlockPos> targetPositions(int i, float[] floats) {
        List<BlockPos> positions = new ArrayList<>();
        Vec3d motion = this.horizontalMotion();

        for (int step = 0; step <= 2; step++) {
            this.addIfReplaceable(positions, BlockPos.ofFloored(mc.player.getX() + step * motion.x, i, mc.player.getZ() + step * motion.z));
        }

        if (this.technique.is("Blatant") && (floats[0] != 0.0F || floats[1] != 0.0F)) {
            double yaw = Math.toRadians(MoveUtil.calcMoveYaw(this.cameraYaw(), floats[0], floats[1]));

            for (int step = 1; step <= this.extend.getValue().intValue(); step++) {
                this.addIfReplaceable(positions, BlockPos.ofFloored(mc.player.getX() - step * Math.sin(yaw), i, mc.player.getZ() + step * Math.cos(yaw)));
            }
        }

        int size = positions.size();

        for (int index = 0; index < size; index++) {
            BlockPos pos = positions.get(index);
            if (!this.hasSupportNeighbor(pos)) {
                List<BlockPos> neighbors = new ArrayList<>();

                for (Direction direction : Direction.Type.HORIZONTAL) {
                    neighbors.add(pos.offset(direction));
                }

                neighbors.sort(Comparator.comparingDouble(neighbor -> neighbor.getSquaredDistance(mc.player.getEntityPos())));
                neighbors.forEach(neighbor -> this.addIfReplaceable(positions, neighbor));
            }
        }

        return positions;
    }

    private boolean hasSupportNeighbor(BlockPos pos) {
        Direction[] directions = Direction.values();
        int length = directions.length;
        int i = 0;

        while (i < length) {
            if (!this.isSupportBlock(pos.offset(directions[i]))) {
                i++;
                continue;
            }

            return true;
        }

        return false;
    }

    private void addIfReplaceable(List<BlockPos> pos, BlockPos pos2) {
        if (!pos.contains(pos2) && this.isReplaceableState(mc.world.getBlockState(pos2))) {
            pos.add(pos2);
        }
    }

    private static float nativeYawTo(double d, double d2) {
        return (Float)PreLaunch.invokeNative0(39962, d, d2);
    }

    private static float nativePitchTo(double d, double d2, double d3) {
        return (Float)PreLaunch.invokeNative0(39963, d, d2, d3);
    }

    private Pose choosePlacementPose(BlockPos pos, float f) {
        Vec3d eyePos = mc.player.getEyePos();
        double range = mc.player.getBlockInteractionRange();
        Rotation current = new Rotation(mc.player);
        List<Pose> poses = new ArrayList<>();

        for (Direction direction : Direction.values()) {
            BlockPos support = pos.offset(direction);
            if (this.isSupportBlock(support)) {
                Direction side = direction.getOpposite();
                Vec3d normal = Vec3d.of(side.getVector());
                Vec3d center = Vec3d.ofCenter(support).add(normal.multiply(0.5));
                if (!(eyePos.subtract(center).dotProduct(normal) <= 0.02)) {
                    for (double first : FACE_OFFSETS) {
                        for (double second : FACE_OFFSETS) {
                            Vec3d point = center.add(
                                side.getAxis() == Axis.X ? 0.0 : first,
                                side.getAxis() == Axis.Y ? 0.0 : side.getAxis() == Axis.X ? first : second,
                                side.getAxis() == Axis.Z ? 0.0 : second
                            );
                            if (!(eyePos.distanceTo(point) > range)) {
                                Vec3d delta = point.subtract(eyePos);
                                Rotation rotation = new Rotation(
                                    nativeYawTo(delta.x, delta.z),
                                    MathHelper.clamp(nativePitchTo(delta.x, delta.y, delta.z), -89.5F, 89.5F)
                                );
                                float cost = current.getDelta(rotation) + Math.abs(MathHelper.wrapDegrees(rotation.yaw - f));
                                poses.add(new Pose(new BlockHitResult(point, side, support, false), rotation, cost));
                            }
                        }
                    }
                }
            }
        }

        poses.sort(Comparator.comparingDouble(Pose::cost));

        for (Pose pose : poses) {
            BlockHitResult result = this.raycastBlocks(pose.rotation().yaw, pose.rotation().pitch);
            if (result.getType() == Type.BLOCK
                && result.getBlockPos().equals(pose.hit().getBlockPos())
                && result.getSide() == pose.hit().getSide()) {
                return pose;
            }
        }

        return null;
    }

    private BlockHitResult raycastBlocks(float f, float f2) {
        Vec3d eyePos = mc.player.getEyePos();
        Vec3d end = eyePos.add(Vec3d.fromPolar(f2, f).multiply(mc.player.getBlockInteractionRange()));
        return mc.world.raycast(new RaycastContext(eyePos, end, ShapeType.OUTLINE, FluidHandling.NONE, mc.player));
    }

    private BlockHitResult crosshairHitAmong(List<BlockPos> pos, int i) {
        BlockHitResult blockHitResult = this.raycastBlocks(mc.player.getYaw(), mc.player.getPitch());
        if (blockHitResult.getType() != Type.BLOCK) {
            return null;
        }

        if (!this.isSupportBlock(blockHitResult.getBlockPos())) {
            return null;
        }

        BlockPos offset = blockHitResult.getBlockPos().offset(blockHitResult.getSide());
        if (offset.getY() == i) {
            return pos.contains(offset) ? blockHitResult : null;
        }

        return null;
    }

    private boolean isSupportBlock(BlockPos pos) {
        BlockState blockState = mc.world.getBlockState(pos);
        if (blockState.isReplaceable()) {
            return false;
        }

        if (blockState.getOutlineShape(mc.world, pos).isEmpty()) {
            return false;
        }

        if (mc.player.isSneaking()) {
            return true;
        }

        Block block = blockState.getBlock();
        return !(block instanceof BlockWithEntity)
            && !(block instanceof CraftingTableBlock)
            && !(block instanceof AnvilBlock)
            && !(block instanceof BedBlock)
            && !(block instanceof DoorBlock)
            && !(block instanceof TrapdoorBlock)
            && !(block instanceof FenceGateBlock)
            && !(block instanceof ButtonBlock)
            && !(block instanceof LeverBlock);
    }

    private boolean placeFromInventory(BlockHitResult blockHitResult) {
        PlayerInventory inventory = mc.player.getInventory();
        Hand hand;
        if (this.isPlaceableStack(mc.player.getOffHandStack())) {
            hand = Hand.OFF_HAND;
        } else {
            if (!this.isPlaceableStack(mc.player.getMainHandStack())) {
                if (this.switchMode.is("None")) {
                    return false;
                }

                int selectedSlot = inventory.getSelectedSlot();
                int slot = this.largestStackSlot(0, 9);
                if (slot == -1) {
                    this.toggleInventorySwap(selectedSlot);
                    return false;
                }

                if (this.previousSlot == -1) {
                    this.previousSlot = selectedSlot;
                }

                inventory.setSelectedSlot(slot);
                boolean flag = this.interactWithBlock(Hand.MAIN_HAND, blockHitResult);
                if (!this.switchMode.is("Silent")) {
                    return flag;
                }

                inventory.setSelectedSlot(selectedSlot);
                this.previousSlot = -1;
                return flag;
            }

            hand = Hand.MAIN_HAND;
        }

        return this.interactWithBlock(hand, blockHitResult);
    }

    private boolean interactWithBlock(Hand hand, BlockHitResult blockHitResult) {
        if (!mc.interactionManager.interactBlock(mc.player, hand, blockHitResult).isAccepted()) {
            return false;
        }

        mc.player.swingHand(hand);
        return true;
    }

    private void toggleInventorySwap(int swappedHotbarSlot) {
        if (!this.switchMode.is("Inventory") || mc.currentScreen != null) {
            return;
        }

        if (this.swappedInventorySlot == -1) {
            int swappedInventorySlot = this.largestStackSlot(9, 36);
            if (swappedInventorySlot != -1) {
                this.swapSlots(swappedInventorySlot, swappedHotbarSlot);
                this.swappedInventorySlot = swappedInventorySlot;
                this.swappedHotbarSlot = swappedHotbarSlot;
            }
        } else {
            this.swapSlots(this.swappedInventorySlot, this.swappedHotbarSlot);
            this.swappedInventorySlot = -1;
        }
    }

    private void swapSlots(int i, int i2) {
        int syncId = mc.player.playerScreenHandler.syncId;
        mc.interactionManager.clickSlot(syncId, i, i2, SlotActionType.SWAP, mc.player);
        mc.player.networkHandler.sendPacket(new CloseHandledScreenC2SPacket(syncId));
    }

    private void restoreSlots() {
        if (mc.player != null && mc.interactionManager != null) {
            if (this.swappedInventorySlot != -1) {
                this.swapSlots(this.swappedInventorySlot, this.swappedHotbarSlot);
            }

            if (this.previousSlot != -1) {
                mc.player.getInventory().setSelectedSlot(this.previousSlot);
            }
        }
    }

    private boolean hasPlaceableBlocks() {
        if (this.isPlaceableStack(mc.player.getOffHandStack())) {
            return true;
        }

        if (this.isPlaceableStack(mc.player.getMainHandStack())) {
            return true;
        }

        if (this.switchMode.is("None")) {
            return false;
        }

        int i;
        int i2;
        if (this.switchMode.is("Inventory")) {
            i = -890024156;
            i2 = -890024120;
        } else {
            i = -445012042;
            i2 = -445012033;
        }

        return this.largestStackSlot(0, i2 - i) != -1;
    }

    private boolean hasGroundAt(Vec3d vec) {
        return mc.world.getBlockCollisions(
            mc.player,
            mc.player.getBoundingBox().expand(-0.1, 0.0, -0.1).offset(vec.x, -0.6, vec.z)
        ).iterator().hasNext();
    }

    private boolean isNearEdge() {
        return !this.hasGroundAt(this.horizontalMotion().multiply(1.5));
    }

    private boolean isOverEdge() {
        return !mc.player.isOnGround() || this.isNearEdge();
    }

    private void steerBreezily(EventMoveInput event) {
        PlayerInput input = event.getInput();
        if (!input.forward() || input.sneak()) {
            return;
        }

        BlockPos pos = BlockPos.ofFloored(mc.player.getX(), mc.player.getY() + -0.01, mc.player.getZ());
        long currentTimeMillis = System.currentTimeMillis();
        if (mc.world.getBlockState(pos).isAir()) {
            this.lastOverAirMillis = currentTimeMillis;
        } else if (currentTimeMillis - this.lastOverAirMillis > 500L) {
            return;
        }

        double getX = mc.player.getX();
        double d2 = Math.floor(mc.player.getX());
        double getZ = mc.player.getZ();
        double d4 = Math.floor(mc.player.getZ());
        double edgeOffset = this.edgeOffset;
        int i = Math.floorMod(Math.round(this.cameraYaw() / 90.0F), 4);
        double d6 = getX - d2;
        double d7 = 1.0 - edgeOffset;
        float strafeDirection;
        if (i != 0) {
            if (i != 2) {
                double d8 = getZ - d4;
                if (i != 3) {
                    strafeDirection = d8 > d7 ? 1.0F : 0.0F;
                    if (!(d8 > edgeOffset) && d8 != edgeOffset && edgeOffset > d8) {
                        strafeDirection = -1.0F;
                    }
                } else {
                    strafeDirection = d8 > d7 ? -1.0F : 0.0F;
                    if (!(d8 > edgeOffset) && d8 != edgeOffset && edgeOffset > d8) {
                        strafeDirection = 1.0F;
                    }
                }
            } else {
                strafeDirection = d6 > d7 ? -1.0F : 0.0F;
                if (!(d6 > edgeOffset) && d6 != edgeOffset && edgeOffset > d6) {
                    strafeDirection = 1.0F;
                }
            }
        } else {
            strafeDirection = d6 > d7 ? 1.0F : 0.0F;
            if (!(d6 > edgeOffset) && d6 != edgeOffset && edgeOffset > d6) {
                strafeDirection = -1.0F;
            }
        }

        if (strafeDirection != 0.0F && strafeDirection != this.strafeDirection) {
            this.strafeDirection = strafeDirection;
            this.edgeOffset = this.edgeDistance.getValue().floatValue() + ThreadLocalRandom.current().nextDouble(
                -this.edgeJitter.getValue(),
                this.edgeJitter.getValue().floatValue() + 1.0E-6
            );
        }

        event.setStrafe(-this.strafeDirection);
    }

    @EventHandler
    public void onRender3D(EventRender3D event) {
        if (this.render.getValue() && mc.player != null && mc.world != null) {
            if (this.pose != null || !this.placedSpots.isEmpty()) {
                MatrixStack matrixStack = event.getMatrixStack();
                Matrix4f positionMatrix = matrixStack.peek().getPositionMatrix();
                Vec3d cameraPos = mc.gameRenderer.getCamera().getCameraPos();
                Immediate immediate = VertexConsumerProvider.immediate(this.bufferAllocator);
                long currentTimeMillis = System.currentTimeMillis();

                for (Spot spot : this.placedSpots) {
                    this.drawBlockBox(immediate, positionMatrix, cameraPos, new Box(spot.pos()), 1.0F - (float)(currentTimeMillis - spot.time()) / 600.0F);
                }

                if (this.pose != null) {
                    this.drawBlockBox(immediate, positionMatrix, cameraPos, new Box(this.pose.hit().getBlockPos().offset(this.pose.hit().getSide())), 1.0F);
                }

                immediate.draw();
            }
        }
    }

    private void drawBlockBox(Immediate immediate, Matrix4f matrix4f, Vec3d vec, Box box, float f) {
        int fillColor;
        if (this.colorMode.is("Custom")) {
            fillColor = this.fillColor.getValue();
        } else {
            fillColor = this.renderColor();
        }

        int lineColor;
        if (this.colorMode.is("Custom")) {
            lineColor = this.lineColor.getValue();
        } else {
            lineColor = this.renderColor();
        }

        int[] fourColors = this.fourColors(fillColor);
        int[] fourColors2 = this.fourColors(lineColor);
        EntityEsp.drawBoxFill(
            immediate.getBuffer(EntityEsp.BOX_FILL_LAYER),
            matrix4f,
            box.minX - vec.x,
            box.minY - vec.y,
            box.minZ - vec.z,
            box.maxX - vec.x,
            box.maxY - vec.y,
            box.maxZ - vec.z,
            fourColors,
            (int)(this.fillOpacity.getValue() * 255.0F * f)
        );
        EntityEsp.drawBoxOutline(
            immediate.getBuffer(EntityEsp.BOX_LINE_LAYER),
            matrix4f,
            box.minX - vec.x,
            box.minY - vec.y,
            box.minZ - vec.z,
            box.maxX - vec.x,
            box.maxY - vec.y,
            box.maxZ - vec.z,
            fourColors2,
            (int)(f * 230.0F),
            1000000.0,
            0.0
        );
    }

    private int renderColor() {
        return switch (this.colorMode.getValue()) {
            case "Rainbow" -> ColorUtil.getGlobalRainbow(this.rainbowSpeed.getValue());
            case "Custom" -> this.fillColor.getValue();
            default -> ThemeProvider.getVisualColor();
        };
    }

    private boolean isObstructedByEntity(BlockPos pos) {
        Box box = new Box(pos);

        for (Entity entity : mc.world.getEntities()) {
            if (entity.isSpectator()
                || !entity.isAlive()
                || entity instanceof ItemEntity
                || entity instanceof ExperienceOrbEntity
                || !entity.getBoundingBox().intersects(box)
            ) {
                continue;
            }

            return true;
        }

        return false;
    }

    private boolean isPlaceableStack(ItemStack stack) {
        Item item = stack.getItem();
        if (!(item instanceof BlockItem)) {
            return false;
        }

        Block block = ((BlockItem)item).getBlock();
        return !(block instanceof FallingBlock)
            && !(block instanceof BlockWithEntity)
            && !(block instanceof TntBlock)
            && Block.isShapeFullCube(block.getDefaultState().getCollisionShape(mc.world, BlockPos.ORIGIN));
    }

    private boolean isReplaceableState(BlockState state) {
        if (state.isReplaceable()) {
            return true;
        }

        if (!state.isOf(Blocks.SNOW)) {
            return false;
        }

        int i = state.get(SnowBlock.LAYERS);
        return i < 8;
    }

    private int largestStackSlot(int i, int i2) {
        int count = 0;
        int i4 = -1;

        for (int j = i; j < i2; j++) {
            ItemStack stack = mc.player.getInventory().getStack(j);
            if (this.isPlaceableStack(stack) && stack.getCount() > count) {
                count = stack.getCount();
                i4 = j;
            }
        }

        return i4;
    }

    private void resetState() {
        this.pose = null;
        this.rotation = null;
        this.placeY = Integer.MIN_VALUE;
        this.rotationHoldTicks = 0;
        this.airTicks = 0;
        this.placeDelayMillis = 0L;
        this.towerTimer.reset();
        this.swappedInventorySlot = -1;
        this.swappedHotbarSlot = -1;
        this.previousSlot = -1;
        this.placedSpots.clear();
    }

    private int[] fourColors(int i) {
        return new int[]{i, i, i, i};
    }

    @Environment(EnvType.CLIENT)
    private record Pose(BlockHitResult hit, Rotation rotation, float cost) {
    }

    @Environment(EnvType.CLIENT)
    private record Spot(BlockPos pos, long time) {
    }
}
