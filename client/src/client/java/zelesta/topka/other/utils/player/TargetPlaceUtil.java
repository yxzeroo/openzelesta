package zelesta.topka.other.utils.player;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.function.Predicate;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.block.BedBlock;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.RespawnAnchorBlock;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.decoration.EndCrystalEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.BlockItem;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.network.packet.c2s.play.HandSwingC2SPacket;
import net.minecraft.network.packet.c2s.play.PlayerInputC2SPacket;
import net.minecraft.network.packet.c2s.play.PlayerInteractEntityC2SPacket;
import net.minecraft.network.packet.c2s.play.UpdateSelectedSlotC2SPacket;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.util.PlayerInput;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult.Type;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;
import net.minecraft.world.RaycastContext.FluidHandling;
import net.minecraft.world.RaycastContext.ShapeType;
import zelesta.engine.Client;
import zelesta.topka.features.module.api.Module;
import zelesta.topka.features.module.impl.combat.AutoTotem;
import zelesta.topka.other.manager.rotation.Rotation;
import zelesta.topka.other.manager.rotation.RotationComponent;
import zelesta.topka.other.utils.annotation.IMinecraft;
import zelesta.topka.other.utils.aura.GcdUtil;

@Environment(EnvType.CLIENT)
public class TargetPlaceUtil implements IMinecraft {
    private static final Direction[] DIRECTIONS = new Direction[]{
        Direction.UP, Direction.NORTH, Direction.SOUTH, Direction.WEST, Direction.EAST, Direction.DOWN
    };
    private static final double FACE_TOLERANCE = 0.0311;
    private static final int ROTATION_PRIORITY = 20;
    private static Module currentPlacer;

    public static PlayerEntity findTarget(float f) {
        if (mc.player != null && mc.world != null) {
            PlayerEntity player = null;
            double d = f * f;

            for (PlayerEntity player2 : mc.world.getPlayers()) {
                if (player2 != mc.player
                    && !player2.isSpectator()
                    && player2.isAlive()
                    && !Client.get().friendManager().isFriend(player2.getName().getString())) {
                    double squaredDistanceTo = player2.squaredDistanceTo(mc.player);
                    if (squaredDistanceTo < d) {
                        d = squaredDistanceTo;
                        player = player2;
                    }
                }
            }

            return player;
        } else {
            return null;
        }
    }

    public static int findHotbarSlot(Item... items) {
        if (mc.player == null) {
            return -1;
        } else {
            for (int i = 0; i < 9; i++) {
                ItemStack stack = mc.player.getInventory().getStack(i);
                if (!stack.isEmpty()) {
                    for (Item item : items) {
                        if (stack.getItem() == item) {
                            return i;
                        }
                    }
                }
            }

            return -1;
        }
    }

    public static Vec3d faceCenter(BlockPos vec, Direction direction) {
        Vec3d ofCenter = Vec3d.ofCenter(vec);
        return ofCenter.add(direction.getOffsetX() * 0.5, direction.getOffsetY() * 0.5, direction.getOffsetZ() * 0.5);
    }

    public static BlockHitResult buildPlacementHit(BlockPos pos) {
        if (mc.player != null && mc.world != null) {
            Vec3d eyePos = mc.player.getEyePos();

            for (Direction side : DIRECTIONS) {
                BlockPos blockPos = pos.offset(side.getOpposite());
                BlockState blockState = mc.world.getBlockState(blockPos);
                if (!blockState.isAir() && !isExplosiveBlock(blockState.getBlock()) && isFaceVisible(blockPos, side, eyePos)) {
                    return new BlockHitResult(faceCenter(blockPos, side), side, blockPos, false);
                }
            }

            return null;
        } else {
            return null;
        }
    }

    public static BlockHitResult buildInteractHit(BlockPos blockPos) {
        if (mc.player != null && mc.world != null) {
            Vec3d eyePos = mc.player.getEyePos();

            for (Direction side : DIRECTIONS) {
                if (isFaceVisible(blockPos, side, eyePos) && isSideOpen(blockPos, side)) {
                    return new BlockHitResult(faceCenter(blockPos, side), side, blockPos, false);
                }
            }

            return null;
        } else {
            return null;
        }
    }

    private static boolean isSideOpen(BlockPos pos, Direction direction) {
        BlockState blockState = mc.world.getBlockState(pos.offset(direction));
        return blockState.isAir() || blockState.isReplaceable();
    }

    private static boolean isExplosiveBlock(Block block) {
        return block instanceof RespawnAnchorBlock || block instanceof BedBlock;
    }

    public static int detonateSlot() {
        int selectedSlot = mc.player.getInventory().getSelectedSlot();
        if (!(mc.player.getInventory().getStack(selectedSlot).getItem() instanceof BlockItem)) {
            return selectedSlot;
        } else {
            for (int i = 0; i < 9; i++) {
                if (!(mc.player.getInventory().getStack(i).getItem() instanceof BlockItem)) {
                    return i;
                }
            }

            return -1;
        }
    }

    public static boolean placementRotating() {
        return RotationComponent.isRotating() && RotationComponent.currentPriority == 20;
    }

    private static boolean isFaceVisible(BlockPos pos, Direction direction, Vec3d vec) {
        return switch (direction) {
            case UP -> vec.y >= pos.getY() + 1 - FACE_TOLERANCE;
            case DOWN -> vec.y <= pos.getY() + FACE_TOLERANCE;
            case NORTH -> vec.z <= pos.getZ() + FACE_TOLERANCE;
            case SOUTH -> vec.z >= pos.getZ() + 1 - FACE_TOLERANCE;
            case WEST -> vec.x <= pos.getX() + FACE_TOLERANCE;
            case EAST -> vec.x >= pos.getX() + 1 - FACE_TOLERANCE;
        };
    }

    public static float[] anglesTo(Vec3d vec) {
        Vec3d vec2 = vec.subtract(mc.player.getEyePos());
        float degrees = (float)Math.toDegrees(Math.atan2(vec2.z, vec2.x)) - 90.0F;
        float f = (float)MathHelper.clamp(-Math.toDegrees(Math.atan2(vec2.y, Math.hypot(vec2.x, vec2.z))), -90.0, 90.0);
        return new float[]{MathHelper.wrapDegrees(degrees), f};
    }

    public static float[] snappedAnglesTo(Vec3d vec) {
        float[] anglesTo2 = anglesTo(vec);
        float f = mc.player.getYaw() + GcdUtil.getSensitivity(MathHelper.wrapDegrees(anglesTo2[0] - mc.player.getYaw()));
        float f2 = MathHelper.clamp(mc.player.getPitch() + GcdUtil.getSensitivity(anglesTo2[1] - mc.player.getPitch()), -90.0F, 90.0F);
        return new float[]{f, f2};
    }

    public static void aimAt(Vec3d vec) {
        if (mc.player != null) {
            aimAngles(anglesTo(vec));
        }
    }

    public static void aimAngles(float[] floats) {
        RotationComponent.update(new Rotation(floats[0], floats[1]), 180.0F, 180.0F, 0, 20);
    }

    public static BlockHitResult blastShieldHit(BlockPos pos, Predicate<BlockPos> predicate) {
        return blastShieldHit(pos, pos.toCenterPos(), predicate);
    }

    public static BlockHitResult blastShieldHit(BlockPos o, Vec3d to, Predicate<BlockPos> predicate) {
        if (mc.player != null && mc.world != null) {
            List<Vec3d> vecs = new ArrayList<>();

            for (Vec3d samplePoint : ExplosionUtil.samplePoints(mc.player)) {
                if (ExplosionUtil.reaches(samplePoint, to, o, mc.player)) {
                    vecs.add(samplePoint);
                }
            }

            if (vecs.isEmpty()) {
                return null;
            } else {
                BlockPos blockPos = mc.player.getBlockPos();
                BlockPos start = new BlockPos(
                    Math.min(o.getX(), blockPos.getX()) - 1,
                    Math.min(o.getY(), blockPos.getY()) - 1,
                    Math.min(o.getZ(), blockPos.getZ()) - 1
                );
                BlockPos end = new BlockPos(
                    Math.max(o.getX(), blockPos.getX()) + 1,
                    Math.max(o.getY(), blockPos.getY() + 1) + 1,
                    Math.max(o.getZ(), blockPos.getZ()) + 1
                );
                List<Spot> spots = new ArrayList<>();

                for (BlockPos pos : BlockPos.iterate(start, end)) {
                    if (!pos.equals(o) && !pos.equals(o.up()) && predicate.test(pos)) {
                        Box box = new Box(pos);
                        int covered = 0;

                        for (Vec3d from : vecs) {
                            if (box.raycast(from, to).isPresent()) {
                                covered++;
                            }
                        }

                        if (covered > 0) {
                            spots.add(new Spot(pos.toImmutable(), covered, pos.getSquaredDistance(o)));
                        }
                    }
                }

                spots.sort(
                    Comparator.<Spot>comparingInt(spot -> -spot.covered())
                        .thenComparingInt(spot2 -> spot2.pos().getY())
                        .thenComparingDouble(Spot::distance)
                );
                double d = mc.player.getBlockInteractionRange() * mc.player.getBlockInteractionRange();

                for (Spot spot3 : spots) {
                    if (canPlaceAt(spot3.pos())) {
                        BlockHitResult placementHit = buildPlacementHit(spot3.pos());
                        if (placementHit != null && mc.player.getEyePos().squaredDistanceTo(placementHit.getPos()) <= d) {
                            return placementHit;
                        }
                    }
                }

                return null;
            }
        } else {
            return null;
        }
    }

    public static boolean canPlaceAt(BlockPos pos) {
        if (mc.world != null && mc.world.isInBuildLimit(pos)) {
            BlockState blockState = mc.world.getBlockState(pos);
            return !blockState.isAir() && !blockState.isReplaceable()
                ? false
                : mc.world
                    .getOtherEntities(
                        null,
                        new Box(pos),
                        entity -> !entity.isSpectator() && (entity instanceof LivingEntity || entity instanceof EndCrystalEntity)
                    )
                    .isEmpty();
        } else {
            return false;
        }
    }

    public static boolean attackBlockingCrystals(List<BlockPos> pos) {
        if (mc.player == null) {
            return false;
        } else {
            for (BlockPos pos2 : pos) {
                EndCrystalEntity entity = mc.world
                    .getOtherEntities(null, new Box(pos2), entity2 -> entity2 instanceof EndCrystalEntity)
                    .stream()
                    .map(entity3 -> (EndCrystalEntity)entity3)
                    .findFirst()
                    .orElse(null);
                if (entity != null) {
                    mc.player.networkHandler.sendPacket(PlayerInteractEntityC2SPacket.attack(entity, mc.player.isSneaking()));
                    mc.player.networkHandler.sendPacket(new HandSwingC2SPacket(Hand.MAIN_HAND));
                    return true;
                }
            }

            return false;
        }
    }

    public static boolean verifySentRotation(BlockHitResult blockHitResult) {
        if (mc.player != null && mc.world != null) {
            double distanceTo = blockHitResult.getPos().distanceTo(mc.player.getEyePos());
            if (distanceTo < 0.1) {
                return false;
            } else {
                BlockHitResult blockHitResult2 = sentRaycast(distanceTo + 1.0);
                return blockHitResult2.getType() == Type.BLOCK && blockHitResult2.getBlockPos().equals(blockHitResult.getBlockPos()) && blockHitResult2.getSide() == blockHitResult.getSide();
            }
        } else {
            return false;
        }
    }

    public static boolean rayHitsBlock(BlockPos pos, float yaw, float pitch) {
        Vec3d eyePos = mc.player.getEyePos();
        Vec3d to = eyePos.add(Vec3d.fromPolar(pitch, yaw).multiply(mc.player.getBlockInteractionRange() + 1.0));
        return new Box(pos).raycast(eyePos, to).isPresent();
    }

    public static boolean sentLookHits(BlockPos pos) {
        return rayHitsBlock(pos, mc.player.lastYawClient, mc.player.lastPitchClient);
    }

    public static boolean aimInTick(BlockHitResult blockHitResult) {
        aimAt(blockHitResult.getPos());
        return rayHitsBlock(blockHitResult.getBlockPos(), mc.player.getYaw(), mc.player.getPitch());
    }

    public static BlockHitResult sentRaycast(double value) {
        Vec3d eyePos = mc.player.getEyePos();
        Vec3d end = eyePos.add(Vec3d.fromPolar(mc.player.lastPitchClient, mc.player.lastYawClient).multiply(value));
        return mc.world.raycast(new RaycastContext(eyePos, end, ShapeType.OUTLINE, FluidHandling.NONE, mc.player));
    }

    public static Module currentPlacer() {
        return currentPlacer;
    }

    public static boolean place(BlockHitResult blockHitResult, int slot, boolean flag, Module module) {
        boolean[] flags = new boolean[1];
        withPlacer(module, () -> flags[0] = place(blockHitResult, slot, flag));
        return flags[0];
    }

    public static void sendSneak(boolean sneak) {
        PlayerInput playerInput = mc.player.input.playerInput;
        mc.player
            .networkHandler
            .sendPacket(
                new PlayerInputC2SPacket(
                    new PlayerInput(playerInput.forward(), playerInput.backward(), playerInput.left(), playerInput.right(), playerInput.jump(), sneak, playerInput.sprint())
                )
            );
    }

    public static void withPlacer(Module module, Runnable action) {
        currentPlacer = module;

        try {
            action.run();
        } finally {
            currentPlacer = null;
        }
    }

    public static boolean place(BlockHitResult hitResult, int slot, boolean flag) {
        if (mc.player != null && mc.interactionManager != null && slot != -1 && !AutoTotem.get().isSwapping()) {
            int selectedSlot = mc.player.getInventory().getSelectedSlot();
            boolean flag2 = selectedSlot != slot;
            if (flag2) {
                mc.player.getInventory().setSelectedSlot(slot);
                mc.player.networkHandler.sendPacket(new UpdateSelectedSlotC2SPacket(slot));
            }

            ActionResult actionResult = mc.interactionManager.interactBlock(mc.player, Hand.MAIN_HAND, hitResult);
            boolean accepted = actionResult.isAccepted();
            if (accepted && flag) {
                mc.player.swingHand(Hand.MAIN_HAND);
            }

            if (flag2) {
                mc.player.getInventory().setSelectedSlot(selectedSlot);
                mc.player.networkHandler.sendPacket(new UpdateSelectedSlotC2SPacket(selectedSlot));
            }

            return accepted;
        } else {
            return false;
        }
    }

    @Environment(EnvType.CLIENT)
    private record Spot(BlockPos pos, int covered, double distance) {
    }
}
