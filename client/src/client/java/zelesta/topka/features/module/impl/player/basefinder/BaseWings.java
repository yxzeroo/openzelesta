package zelesta.topka.features.module.impl.player.basefinder;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.block.BlockState;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.network.packet.c2s.play.ClientCommandC2SPacket;
import net.minecraft.network.packet.c2s.play.ClientCommandC2SPacket.Mode;
import net.minecraft.registry.tag.FluidTags;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.Heightmap.Type;
import net.minecraft.world.RaycastContext;
import net.minecraft.world.RaycastContext.FluidHandling;
import net.minecraft.world.RaycastContext.ShapeType;
import org.jspecify.annotations.Nullable;

@Environment(EnvType.CLIENT)
public final class BaseWings {
    private static final int TAKEOFF_WINDOW_TICKS = 60;
    private static final int ROCKET_COOLDOWN_TICKS = 14;
    private static final int STUCK_CHECK_TICKS = 60;
    private final BaseRations baseRations = new BaseRations();
    private State state = State.IDLE;
    private String why = "";
    private double targetX;
    private double targetZ;
    private double arriveRadius;
    private int ticks;
    private int glideStartTicks;
    private int rocketCooldown;
    private double cruiseY;
    private boolean takenOff;
    private boolean gliding;
    private double lastCheckX;
    private double lastCheckZ;
    private int lastCheckTick;
    private int detourTicks;
    private int detourSide = 1;
    private int stuckCount;
    private int paceLevel = 1;
    @Nullable
    private BlockPos blockAhead;

    public State state() {
        return this.state;
    }

    public String why() {
        return this.why;
    }

    public double x() {
        return this.targetX;
    }

    public double z() {
        return this.targetZ;
    }

    public boolean working() {
        return this.state == State.WALKING
            || this.state == State.FLYING
            || this.state == State.LANDING;
    }

    public boolean flying() {
        return this.state == State.FLYING || this.state == State.LANDING;
    }

    public boolean landing() {
        return this.state == State.LANDING;
    }

    public double left(ClientPlayerEntity player) {
        return Math.hypot(this.targetX - player.getX(), this.targetZ - player.getZ());
    }

    public void stop(MinecraftClient client) {
        this.baseRations.stop(client);
        this.state = State.IDLE;
        this.why = "";
        this.takenOff = false;
        this.gliding = false;
        this.stuckCount = 0;
        this.detourTicks = 0;
    }

    public void pace(String text) {
        this.paceLevel = text.equals("Fast") ? 2 : (text.equals("Save fireworks") ? 0 : 1);
    }

    public void to(MinecraftClient client, ClientPlayerEntity player, BaseKit baseKit, boolean flag2, double targetX, double targetZ, double arriveRadius) {
        this.stop(client);
        this.targetX = targetX;
        this.targetZ = targetZ;
        this.arriveRadius = arriveRadius;
        this.ticks = 0;
        this.glideStartTicks = 0;
        this.rocketCooldown = 0;
        this.lastCheckX = player.getX();
        this.lastCheckZ = player.getZ();
        this.lastCheckTick = 0;
        double left = this.left(player);
        if (!flag2
            || !baseKit.gliding
            || baseKit.elytraUses < 40
            || baseKit.rockets < 3
            || !(left > 90.0)
            || client.world == null
            || !player.isGliding() && !player.isTouchingWater() && !openSky(client.world, player)) {
            this.state = State.WALKING;
        } else {
            this.state = State.FLYING;
            this.cruiseY = this.cruiseAltitude(client.world, player);
        }
    }

    public void land(ClientPlayerEntity player) {
        this.state = State.LANDING;
        this.targetX = player.getX();
        this.targetZ = player.getZ();
        this.arriveRadius = 3.0;
        this.takenOff = true;
        this.gliding = player.isGliding();
    }

    public void tick(MinecraftClient client, ClientPlayerEntity player, BaseKit baseKit, BaseControls baseControls) {
        this.ticks++;
        if (client.world != null && this.working()) {
            if (this.state == State.WALKING) {
                this.tickWalking(client.world, player, baseControls);
            } else {
                this.tickFlight(client, player, baseKit, baseControls);
            }
        }
    }

    public static boolean openSky(ClientWorld world, ClientPlayerEntity player) {
        BlockPos pos = player.getBlockPos().up(2);

        for (int i = 0; i < 28; i++) {
            BlockState blockState = world.getBlockState(pos.up(i));
            if (!blockState.getCollisionShape(world, pos.up(i)).isEmpty()) {
                return false;
            }
        }

        return true;
    }

    private double cruiseAltitude(ClientWorld clientWorld, ClientPlayerEntity player) {
        double radians = Math.toRadians(BaseControls.yawTo(player.getX(), player.getZ(), this.targetX, this.targetZ));
        int bottomY = clientWorld.getBottomY();

        for (int i = 0; i <= 12; i++) {
            int i2 = MathHelper.floor(player.getX() - Math.sin(radians) * i * 8.0);
            int i3 = MathHelper.floor(player.getZ() + Math.cos(radians) * i * 8.0);
            if (clientWorld.getChunkManager().getWorldChunk(i2 >> 4, i3 >> 4, false) != null) {
                bottomY = Math.max(bottomY, clientWorld.getTopY(Type.MOTION_BLOCKING, i2, i3));
            }
        }

        double d = clientWorld.getBottomY() + clientWorld.getHeight() - 8;
        return Math.min(d, Math.max(bottomY + 22.0, player.getY() + 12.0));
    }

    private void tickFlight(MinecraftClient client, ClientPlayerEntity entity, BaseKit baseKit, BaseControls baseControls) {
        double left = this.left(entity);
        float f = BaseControls.yawTo(entity.getX(), entity.getZ(), this.targetX, this.targetZ);
        if (!entity.isGliding()) {
            if (!entity.isOnGround() && !entity.isTouchingWater()) {
                if (this.gliding) {
                    this.endFlight(entity, left);
                } else {
                    baseControls.look(f, -35.0F);
                    baseControls.keys(false, false, false, false, false, false);
                    if (++this.glideStartTicks >= 3 && entity.getVelocity().y < 0.0 && entity.checkGliding()) {
                        entity.networkHandler.sendPacket(new ClientCommandC2SPacket(entity, Mode.START_FALL_FLYING));
                    }

                    if (this.glideStartTicks > 40) {
                        this.fail("could not take off");
                    }
                }
            } else if (!this.gliding && (!this.takenOff || this.ticks <= 60)) {
                if (!baseKit.gliding) {
                    this.fail("no elytra on");
                } else {
                    if (!this.gliding && !this.takenOff && this.baseRations.can(entity, baseKit)) {
                        baseControls.look(f, -38.0F);
                        baseControls.keys(false, false, false, false, false, false);
                        if (this.baseRations.tick(client, entity, baseKit, this.ticks > 4)) {
                            return;
                        }
                    }

                    if (this.ticks > 180) {
                        this.fail("could not take off");
                    } else {
                        baseControls.look(f, -50.0F);
                        baseControls.keys(false, false, false, false, true, false);
                        this.takenOff = true;
                        this.glideStartTicks = 0;
                    }
                }
            } else {
                this.endFlight(entity, left);
            }
        } else {
            this.baseRations.stop(client);
            this.gliding = true;
            this.takenOff = true;
            baseControls.keys(false, false, false, false, false, false);
            Vec3d velocity = entity.getVelocity();
            double horizontalLength = velocity.horizontalLength();
            boolean flag2 = this.state == State.LANDING
                || left <= this.arriveRadius + 70.0
                || baseKit.rockets < 1 && horizontalLength < 0.9
                || baseKit.elytraUses < 12;
            if (flag2 && this.state == State.FLYING && left > this.arriveRadius + 70.0) {
                this.state = State.LANDING;
            }

            if (left <= this.arriveRadius + 70.0) {
                this.state = State.LANDING;
            }

            double d2 = this.heightAboveGround(client.world, entity);
            float f2;
            if (flag2) {
                double d3 = Math.min(d2, 60.0);
                double degrees = Math.toDegrees(Math.atan2(d3, Math.max(left, 12.0)));
                f2 = (float)MathHelper.clamp(degrees * 1.3, 6.0, 38.0);
                if (left < 14.0 || d2 < 6.0) {
                    f2 = Math.min(f2, 16.0F);
                }
            } else if (entity.getY() < this.cruiseY - 4.0) {
                f2 = -34.0F;
            } else if (entity.getY() > this.cruiseY + 14.0) {
                f2 = 12.0F;
            } else {
                f2 = -6.0F;
            }

            Vec3d vec = velocity.lengthSquared() > 0.04 ? velocity.normalize() : entity.getRotationVec(1.0F);
            double value5 = Math.min(48.0, 10.0 + velocity.length() * 14.0);
            BlockHitResult blockHitResult = client.world
                .raycast(
                    new RaycastContext(
                        entity.getEyePos(), entity.getEyePos().add(vec.multiply(value5)), ShapeType.COLLIDER, FluidHandling.NONE, entity
                    )
                );
            if (blockHitResult.getType() == net.minecraft.util.hit.HitResult.Type.BLOCK
                && (!flag2 || !(left < 20.0) || !(blockHitResult.getPos().y < entity.getY() - 3.0))) {
                f2 = -42.0F;
            }

            baseControls.lookFast(f, f2);
            if (this.rocketCooldown > 0) {
                this.rocketCooldown--;
            }

            double d4 = this.paceLevel == 2 ? 1.9 : (this.paceLevel == 0 ? 1.0 : 1.45);
            if (!flag2 && this.rocketCooldown == 0 && horizontalLength < d4 && baseKit.rockets > 0) {
                this.useRocket(client, entity, baseKit);
            }

            if (this.state == State.LANDING && d2 < 2.5 && entity.isOnGround()) {
                this.endFlight(entity, left);
            }
        }
    }

    private void endFlight(ClientPlayerEntity player, double d) {
        if (!(d <= this.arriveRadius + 30.0) && this.state != State.LANDING) {
            this.state = State.WALKING;
            this.gliding = false;
            this.takenOff = false;
            this.ticks = 0;
        } else {
            this.state = State.THERE;
        }
    }

    private void fail(String why) {
        this.state = State.FAILED;
        this.why = why;
    }

    private void useRocket(MinecraftClient client, ClientPlayerEntity player, BaseKit baseKit) {
        if (client.interactionManager != null) {
            int rocketSlot = baseKit.rocketSlot;
            Hand mainHand = Hand.MAIN_HAND;
            if (rocketSlot == 40) {
                mainHand = Hand.OFF_HAND;
            } else {
                if (rocketSlot >= 9) {
                    BaseInventory.toHotbar(client, player, rocketSlot, baseKit.hotbarRoom(player));
                    this.rocketCooldown = 4;
                    return;
                }

                if (rocketSlot < 0) {
                    return;
                }

                BaseInventory.select(player, rocketSlot);
            }

            if (mainHand == Hand.MAIN_HAND && player.getInventory().getSelectedSlot() != rocketSlot) {
                this.rocketCooldown = 1;
            } else {
                client.interactionManager.interactItem(player, mainHand);
                player.swingHand(mainHand);
                this.rocketCooldown = ROCKET_COOLDOWN_TICKS;
            }
        }
    }

    private double heightAboveGround(ClientWorld clientWorld, ClientPlayerEntity entity) {
        BlockHitResult blockHitResult = clientWorld.raycast(
            new RaycastContext(entity.getEntityPos(), entity.getEntityPos().add(0.0, -80.0, 0.0), ShapeType.COLLIDER, FluidHandling.ANY, entity)
        );
        return blockHitResult.getType() == net.minecraft.util.hit.HitResult.Type.BLOCK ? entity.getY() - blockHitResult.getPos().y : 80.0;
    }

    private void tickWalking(ClientWorld world, ClientPlayerEntity player, BaseControls baseControls) {
        double left = this.left(player);
        if (left <= this.arriveRadius) {
            this.state = State.THERE;
            baseControls.keys(false, false, false, false, false, false);
        } else {
            if (this.ticks - this.lastCheckTick >= 60) {
                double d2 = Math.hypot(player.getX() - this.lastCheckX, player.getZ() - this.lastCheckZ);
                this.lastCheckTick = this.ticks;
                this.lastCheckX = player.getX();
                this.lastCheckZ = player.getZ();
                if (d2 < 2.0) {
                    this.detourSide = -this.detourSide;
                    this.detourTicks = 30;
                    if (++this.stuckCount > 6) {
                        this.fail("no way there");
                        return;
                    }
                }
            }

            float f = BaseControls.yawTo(player.getX(), player.getZ(), this.targetX, this.targetZ);
            if (this.detourTicks > 0) {
                this.detourTicks--;
                f += 75.0F * this.detourSide;
            }

            for (int i = 0; i < 5; i++) {
                BlockPos blockPos = positionAhead(player, f, 1.4);
                byte b = BaseBlocks.of(world.getBlockState(blockPos.down()));
                byte b2 = BaseBlocks.of(world.getBlockState(blockPos));
                byte b3 = BaseBlocks.of(world.getBlockState(blockPos.down(2)));
                boolean flag2 = b2 == 9 || b == 9 || b3 == 9 && b == 0;
                boolean flag3 = b == 0 && b3 == 0 && BaseBlocks.of(world.getBlockState(blockPos.down(3))) == 0;
                if (!flag2 && !flag3) {
                    break;
                }

                f += 50.0F * this.detourSide;
            }

            BlockPos blockPos3 = player.getBlockPos();
            BlockPos blockPos4 = positionAhead(player, f, 0.9);
            boolean flag4 = !world.getBlockState(blockPos4).getCollisionShape(world, blockPos4).isEmpty();
            boolean flag5 = flag4
                && world.getBlockState(blockPos4.up()).getCollisionShape(world, blockPos4.up()).isEmpty()
                && world.getBlockState(blockPos3.up(2)).getCollisionShape(world, blockPos3.up(2)).isEmpty();
            boolean flag6 = player.isTouchingWater() || player.isInLava();
            baseControls.look(f, 6.0F);
            baseControls.walk(player, f, flag6 || flag5 && player.isOnGround() || player.horizontalCollision && player.isOnGround(), false);
            if (flag4 && !flag5 && player.horizontalCollision && this.detourTicks == 0) {
                this.detourSide = -this.detourSide;
                this.detourTicks = 20;
            }

            if (player.isTouchingWater() && world.getFluidState(blockPos3.up()).isIn(FluidTags.WATER)) {
                baseControls.keys(true, false, false, false, true, false);
            }
        }
    }

    private static BlockPos positionAhead(ClientPlayerEntity player, float f, double d) {
        double radians = Math.toRadians(f);
        return BlockPos.ofFloored(player.getX() - Math.sin(radians) * d, player.getY(), player.getZ() + Math.cos(radians) * d);
    }

    @Nullable
    public static BlockPos dry(ClientWorld clientWorld, int i, int i2, int i3, boolean flag2, BasePlan basePlan) {
        for (int b = 0; b <= i3; b += 6) {
            int i4 = b == 0 ? 1 : Math.max(8, b / 2);

            for (int j = 0; j < i4; j++) {
                double d = (Math.PI * 2) * j / i4;
                int i5 = i + (int)Math.round(Math.cos(d) * b);
                int i6 = i2 + (int)Math.round(Math.sin(d) * b);
                if (basePlan == null || basePlan.contains(i5, i6)) {
                    if (clientWorld.getChunkManager().getWorldChunk(i5 >> 4, i6 >> 4, false) == null) {
                        if (b == 0) {
                            return new BlockPos(i5, 0, i6);
                        }
                    } else {
                        int topY = clientWorld.getTopY(Type.WORLD_SURFACE, i5, i6);
                        BlockPos pos = new BlockPos(i5, topY - 1, i6);
                        if (!clientWorld.getFluidState(pos).isIn(FluidTags.WATER) && !clientWorld.getFluidState(pos).isIn(FluidTags.LAVA)) {
                            return new BlockPos(i5, topY, i6);
                        }
                    }
                }
            }

            if (flag2) {
                break;
            }
        }

        return null;
    }

    @Environment(EnvType.CLIENT)
    public static enum State {
        IDLE,
        WALKING,
        FLYING,
        LANDING,
        THERE,
        FAILED;
    }
}
