package zelesta.topka.features.module.impl.player.basefinder;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.block.BlockState;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.util.Hand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import org.jspecify.annotations.Nullable;

@Environment(EnvType.CLIENT)
public final class BaseDescent {
    private static final Direction[] DIRECTIONS = new Direction[]{Direction.SOUTH, Direction.WEST, Direction.NORTH, Direction.EAST};
    private static final double DIG_REACH = 4.4;
    private static final int INT_14 = 14;
    private static final int MAX_REFUSALS = 3;
    private State state = State.IDLE;
    private String why = "";
    private int targetX;
    private int targetY;
    private int targetZ;
    private int arriveRadius;
    private boolean exact;
    private Direction direction = Direction.SOUTH;
    @Nullable
    private BlockPos miningTarget;
    private List<BlockPos> blocksToDig = List.of();
    private int stepTicks;
    @Nullable
    private BlockPos miningPos;
    private int miningTicks;
    private int miningTimeout;
    private int refusals;
    @Nullable
    private BlockPos lastMinedPos;
    private int lastMinedTick;
    private int ticks;
    private final Map<Long, Integer> digCounts = new HashMap<>();
    private final List<BlockPos> ahead = new ArrayList<>();
    private boolean hop;

    public State state() {
        return this.state;
    }

    public String why() {
        return this.why;
    }

    public boolean working() {
        return this.state == State.WORKING;
    }

    public boolean refused() {
        return this.refusals >= 3;
    }

    public void hop(boolean hop) {
        this.hop = hop;
    }

    public List<BlockPos> ahead() {
        return this.ahead;
    }

    public void stop() {
        this.state = State.IDLE;
        this.why = "";
        this.miningTarget = null;
        this.blocksToDig = List.of();
        this.miningPos = null;
        this.miningTicks = 0;
        this.stepTicks = 0;
        this.refusals = 0;
        this.digCounts.clear();
        this.ahead.clear();
    }

    public void down(ClientPlayerEntity player, BaseKit baseKit, int targetY, int arriveRadius) {
        this.start(player, player.getBlockX(), targetY, player.getBlockZ(), arriveRadius, true);
    }

    public void to(ClientPlayerEntity player, BaseKit baseKit, int targetX, int targetY, int targetZ, int arriveRadius) {
        this.start(player, targetX, targetY, targetZ, arriveRadius, false);
    }

    private void start(ClientPlayerEntity player, int targetX, int targetY, int targetZ, int arriveRadius, boolean exact) {
        this.stop();
        this.targetX = targetX;
        this.targetY = targetY;
        this.targetZ = targetZ;
        this.arriveRadius = arriveRadius;
        this.exact = exact;
        this.direction = DIRECTIONS[Math.floorMod(Math.round(player.getYaw() / 90.0F), 4)];
        this.state = State.WORKING;
    }

    private void giveUp(String why) {
        this.state = State.STUCK;
        this.why = why;
        this.miningTarget = null;
        this.blocksToDig = List.of();
        this.miningPos = null;
    }

    public void tick(MinecraftClient client, ClientPlayerEntity player, BaseKit baseKit, BaseControls baseControls) {
        this.ticks++;
        if (this.state == State.WORKING && client.world != null && client.interactionManager != null) {
            BlockPos blockPos = player.getBlockPos();
            int i = this.targetY - blockPos.getY();
            boolean flag2 = Math.abs(i) <= (this.exact ? 0 : 1);
            double d = Math.hypot(this.targetX + 0.5 - player.getX(), this.targetZ + 0.5 - player.getZ());
            if (this.exact ? blockPos.getY() > this.targetY + 1 || !player.isOnGround() : !(d <= this.arriveRadius) || Math.abs(i) > 1) {
                if (this.miningTarget != null || this.planNextStep(client.world, player, blockPos, i)) {
                    if (this.stepTicks++ > 120 + (int)baseKit.digTicks(player) * 4) {
                        this.giveUp("it took too long");
                    } else {
                        this.checkBlockRestored(client.world);
                        if (this.state != State.STUCK) {
                            for (BlockPos vec : this.blocksToDig) {
                                BlockState blockState = client.world.getBlockState(vec);
                                byte b = BaseBlocks.of(blockState);
                                if (b != 0) {
                                    this.clearBlock(client, player, baseKit, baseControls, vec, b);
                                    return;
                                }
                            }

                            this.miningPos = null;
                            this.miningTicks = 0;
                            BlockPos miningTarget = this.miningTarget;
                            Vec3d ofBottomCenter = Vec3d.ofBottomCenter(miningTarget);
                            float f = BaseControls.yawTo(player.getX(), player.getZ(), ofBottomCenter.x, ofBottomCenter.z);
                            baseControls.look(f, 10.0F);
                            boolean flag3 = miningTarget.getY() > blockPos.getY();
                            boolean flag4 = blockPos.equals(miningTarget) || player.getBlockPos().equals(miningTarget) && player.isOnGround();
                            if (flag4) {
                                this.miningTarget = null;
                                this.blocksToDig = List.of();
                                this.stepTicks = 0;
                                this.lastMinedPos = null;
                            } else {
                                boolean flag5 = player.isOnGround() && (flag3 || this.hop && flag2 && player.horizontalCollision);
                                if (!this.isSafeDrop(client.world, miningTarget)) {
                                    this.giveUp("no floor ahead");
                                } else {
                                    baseControls.walk(player, f, flag5, false);
                                    if (!flag3 && player.isOnGround() && BaseControls.offYaw(player, f) > 50.0F) {
                                        baseControls.keys(false, false, false, false, false, false);
                                    }
                                }
                            }
                        }
                    }
                }
            } else {
                this.state = State.THERE;
                baseControls.keys(false, false, false, false, false, false);
            }
        } else {
            baseControls.keys(false, false, false, false, player.isTouchingWater() && !player.isOnGround(), false);
        }
    }

    private boolean planNextStep(ClientWorld clientWorld, ClientPlayerEntity player, BlockPos pos, int i) {
        int i2 = this.targetX - pos.getX();
        int i3 = this.targetZ - pos.getZ();
        if (!this.exact) {
            int i4 = Math.abs(i2);
            int i5 = Math.abs(i3);
            if (i4 > i5) {
                this.direction = i2 >= 0 ? Direction.EAST : Direction.WEST;
            } else if (i5 > i4) {
                this.direction = i3 >= 0 ? Direction.SOUTH : Direction.NORTH;
            }
        }

        int distance = Integer.compare(i, 0);
        if (!this.exact && Math.abs(i) <= 1) {
            distance = 0;
        }

        if (this.exact && i >= 0) {
            distance = 0;
        }

        BlockPos blockPos = pos.offset(this.direction).up(distance);
        ArrayList<BlockPos> pos2 = new ArrayList<>();
        if (distance > 0) {
            pos2.add(pos.up(2));
            pos2.add(blockPos);
            pos2.add(blockPos.up());
        } else if (distance < 0) {
            pos2.add(blockPos.up(2));
            pos2.add(blockPos.up());
            pos2.add(blockPos);
        } else {
            pos2.add(blockPos.up());
            pos2.add(blockPos);
        }

        for (BlockPos pos3 : pos2) {
            String string = this.findHazard(clientWorld, pos3);
            if (string != null) {
                this.giveUp(string);
                return false;
            }
        }

        if (!this.isSafeDrop(clientWorld, blockPos) && !clientWorld.getBlockState(blockPos.down()).isAir()) {
            this.giveUp("no floor ahead");
            return false;
        } else {
            this.miningTarget = blockPos;
            this.blocksToDig = List.copyOf(pos2);
            this.miningPos = null;
            this.miningTicks = 0;
            this.stepTicks = 0;
            this.ahead.clear();
            this.ahead.addAll(pos2);
            return true;
        }
    }

    @Nullable
    private String findHazard(ClientWorld clientWorld, BlockPos pos) {
        byte b = BaseBlocks.of(clientWorld.getBlockState(pos));
        if (b == 9) {
            return "lava ahead";
        } else if (b == 8) {
            return "water ahead";
        } else {
            for (Direction direction : Direction.values()) {
                byte b2 = BaseBlocks.of(clientWorld.getBlockState(pos.offset(direction)));
                if (b2 == 9) {
                    return "lava ahead";
                }

                if (b2 == 8 && b != 0) {
                    return "water ahead";
                }
            }

            if (b == 6) {
                return "protected ground";
            } else {
                return b == 7 ? "somebody's blocks in the way" : null;
            }
        }
    }

    private boolean isSafeDrop(ClientWorld clientWorld, BlockPos pos) {
        for (int i = 1; i <= 4; i++) {
            byte b = BaseBlocks.of(clientWorld.getBlockState(pos.down(i)));
            if (b == 9 || b == 8 && i <= 1) {
                return false;
            }

            if (b != 0 && b != 4) {
                return i <= 3;
            }
        }

        return false;
    }

    private void clearBlock(MinecraftClient client, ClientPlayerEntity player, BaseKit baseKit, BaseControls baseControls, BlockPos vec, byte b) {
        baseControls.keys(false, false, false, false, false, false);
        if (b == 6) {
            this.giveUp("protected ground");
        } else if (b == 7) {
            this.giveUp("somebody's blocks in the way");
        } else if (b != 9 && b != 8) {
            String string = this.findHazard(client.world, vec);
            if (string != null && !string.equals("somebody's blocks in the way")) {
                this.giveUp(string);
            } else {
                int i = this.digCounts.merge(vec.asLong(), 1, Integer::sum);
                if (i > 560) {
                    this.giveUp("gravel keeps falling");
                } else {
                    Vec3d eyePos = player.getEyePos();
                    Vec3d ofCenter = Vec3d.ofCenter(vec);
                    if (eyePos.squaredDistanceTo(ofCenter) > 19.360000000000003) {
                        baseControls.walk(player, BaseControls.yawTo(player.getX(), player.getZ(), ofCenter.x, ofCenter.z), false, false);
                    } else if (this.equipTool(client, player, baseKit)) {
                        baseControls.lookAt(player, ofCenter, false);
                        float f = BaseControls.yawTo(eyePos.x, eyePos.z, ofCenter.x, ofCenter.z);
                        double d = ofCenter.y - eyePos.y;
                        float f2 = (float)(-Math.toDegrees(Math.atan2(d, Math.hypot(ofCenter.x - eyePos.x, ofCenter.z - eyePos.z))));
                        boolean flag2 = BaseControls.offYaw(player, f) < 20.0F
                            && Math.abs(MathHelper.wrapDegrees(f2 - player.getPitch())) < 25.0F;
                        if (!vec.equals(this.miningPos)) {
                            this.miningPos = vec;
                            this.miningTicks = 0;
                            this.miningTimeout = (int)baseKit.digTicks(player) * 3 + 40;
                        }

                        if (flag2) {
                            Direction facing = Direction.getFacing(eyePos.x - ofCenter.x, eyePos.y - ofCenter.y, eyePos.z - ofCenter.z);
                            client.interactionManager.updateBlockBreakingProgress(vec, facing);
                            player.swingHand(Hand.MAIN_HAND);
                            this.lastMinedPos = vec;
                            this.lastMinedTick = this.ticks;
                            if (++this.miningTicks > this.miningTimeout) {
                                this.refusals++;
                                this.miningTicks = 0;
                                if (this.refusals >= 3) {
                                    this.giveUp("protected ground");
                                }
                            }
                        }
                    }
                }
            }
        } else {
            this.giveUp(b == 9 ? "lava ahead" : "water ahead");
        }
    }

    private void checkBlockRestored(ClientWorld clientWorld) {
        if (this.lastMinedPos != null && this.ticks - this.lastMinedTick > 1 && this.ticks - this.lastMinedTick < 12) {
            BlockState blockState = clientWorld.getBlockState(this.lastMinedPos);
            if (BaseBlocks.of(blockState) != 0 && this.miningPos == null) {
                this.refusals++;
                this.lastMinedPos = null;
                if (this.refusals >= 3) {
                    this.giveUp("protected ground");
                }
            }
        }
    }

    private boolean equipTool(MinecraftClient client, ClientPlayerEntity player, BaseKit baseKit) {
        if (baseKit.tool == -1) {
            return false;
        } else if (baseKit.tool < 9) {
            BaseInventory.select(player, baseKit.tool);
            return player.getInventory().getSelectedSlot() == baseKit.tool;
        } else {
            int hotbarRoom = baseKit.hotbarRoom(player);
            if (BaseInventory.toHotbar(client, player, baseKit.tool, hotbarRoom)) {
                BaseInventory.select(player, hotbarRoom);
            }

            return false;
        }
    }

    public static boolean gravelNearby(ClientWorld clientWorld, BlockPos pos) {
        for (BlockPos pos2 : BlockPos.iterate(pos.add(-1, 0, -1), pos.add(1, 3, 1))) {
            if (BaseBlocks.of(clientWorld.getBlockState(pos2)) == 3) {
                return true;
            }
        }

        return false;
    }

    @Environment(EnvType.CLIENT)
    public static enum State {
        IDLE,
        WORKING,
        THERE,
        STUCK;
    }
}
