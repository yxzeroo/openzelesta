package zelesta.topka.features.module.impl.utils;

import java.util.Set;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.FluidBlock;
import net.minecraft.client.util.BufferAllocator;
import net.minecraft.item.ItemStack;
import net.minecraft.network.packet.c2s.play.PlayerActionC2SPacket;
import net.minecraft.network.packet.c2s.play.PlayerActionC2SPacket.Action;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult.Type;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.shape.VoxelShape;
import net.minecraft.world.RaycastContext;
import net.minecraft.world.RaycastContext.FluidHandling;
import net.minecraft.world.RaycastContext.ShapeType;
import zelesta.topka.features.module.api.Category;
import zelesta.topka.features.module.api.Module;
import zelesta.topka.features.module.api.ModuleInfo;
import zelesta.topka.features.module.api.settings.impl.BlockListSetting;
import zelesta.topka.features.module.api.settings.impl.BooleanSetting;
import zelesta.topka.features.module.api.settings.impl.ColorSetting;
import zelesta.topka.features.module.api.settings.impl.ModeSetting;
import zelesta.topka.features.module.api.settings.impl.SliderSetting;
import zelesta.topka.other.manager.event_impl.EventRender3D;
import zelesta.topka.other.manager.event_impl.EventUpdate;
import zelesta.topka.other.manager.event_impl.WorldLoadEvent;
import zelesta.topka.other.manager.events.orbit.EventHandler;
import zelesta.topka.other.manager.rotation.Rotation;
import zelesta.topka.other.manager.rotation.RotationComponent;
import zelesta.topka.other.utils.math.ChatUtil;
import zelesta.topka.other.utils.math.InvUtil;
import zelesta.topka.other.utils.other.Instance;
import zelesta.topka.other.utils.other.TimerUtil;
import zelesta.topka.other.utils.render.BoxRenderer;

@ModuleInfo(
    name = "Nuker",
    desc = "Mines nearby blocks",
    category = Category.OTHER
)
@Environment(EnvType.CLIENT)
public class Nuker extends Module {
    public final ModeSetting mode = new ModeSetting(this, "Mode", "Legit", "Fast", "Packet");
    public final ModeSetting selection = new ModeSetting(this, "Selection", "All", "Select", "Whitelist", "Blacklist");
    public final BlockListSetting blocks = new BlockListSetting(this, "Blocks")
        .setVisible(() -> this.selection.is("Whitelist") || this.selection.is("Blacklist"));
    public final SliderSetting digDistance = new SliderSetting(this, "Dig distance", 4.5F, 1.0F, 6.0F, 0.5F);
    public final SliderSetting digSpeed = new SliderSetting(this, "Dig speed", 1.0F, 1.0F, 5.0F, 1.0F)
        .setVisible(() -> !this.mode.is("Packet"));
    public final SliderSetting delay = new SliderSetting(this, "Delay", 25.0F, 0.0F, 500.0F, 5.0F).setVisible(() -> this.mode.is("Fast"));
    public final SliderSetting blocksPerTick = new SliderSetting(this, "Blocks per tick", 5.0F, 1.0F, 20.0F, 1.0F)
        .setVisible(() -> this.mode.is("Packet"));
    public final BooleanSetting noDigUnderSelf = new BooleanSetting(this, "Don't dig under self", true);
    public final BooleanSetting orePriority = new BooleanSetting(this, "Ore priority", true);
    public final BooleanSetting avoidLava = new BooleanSetting(this, "Avoid lava", true);
    public final BooleanSetting ignoreWalls = new BooleanSetting(this, "Ignore walls", false);
    public final BooleanSetting rotate = new BooleanSetting(this, "Rotate", true).setVisible(() -> !this.mode.is("Packet"));
    public final BooleanSetting pauseOnMining = new BooleanSetting(this, "Pause on manual mine", false);
    public final BooleanSetting protectTool = new BooleanSetting(this, "Protect tool", true);
    public final BooleanSetting swing = new BooleanSetting(this, "Swing", true);
    public final BooleanSetting render = new BooleanSetting(this, "Render", true);
    public final ColorSetting renderColor = new ColorSetting(this, "Render color", -42414).setVisible(this.render::getValue);
    private static final int MIN_TOOL_DURABILITY = 25;
    private static final float MAX_AIM_ERROR_DEGREES = 25.0F;
    private final BufferAllocator bufferAllocator = new BufferAllocator(1536);
    private final TimerUtil timerUtil = new TimerUtil();
    private BlockPos targetPos;
    private Direction direction;
    private Vec3d targetHitPos;
    private Block block;
    private boolean selectKeyWasPressed;

    public static Nuker get() {
        return Instance.get(Nuker.class);
    }

    @Override
    public void onEnable() {
        super.onEnable();
        this.resetTarget();
        this.timerUtil.reset();
        this.selectKeyWasPressed = false;
    }

    @Override
    public void onDisable() {
        super.onDisable();
        this.resetTarget();
    }

    @EventHandler
    public void onWorldLoad(WorldLoadEvent event) {
        this.resetTarget();
        this.block = null;
    }

    private void resetTarget() {
        this.targetPos = null;
        this.direction = null;
        this.targetHitPos = null;
    }

    @EventHandler
    public void onUpdate(EventUpdate event) {
        if (mc.player != null && mc.world != null && mc.interactionManager != null) {
            boolean pressed = mc.options.attackKey.isPressed();
            if (this.selection.is("Select") && pressed && !this.selectKeyWasPressed && mc.crosshairTarget instanceof BlockHitResult blockHitResult) {
                BlockState blockState = mc.world.getBlockState(blockHitResult.getBlockPos());
                if (!blockState.isAir()) {
                    Block block = blockState.getBlock();
                    if (block != this.block) {
                        this.block = block;
                        ChatUtil.addChatMessage("Nuker selected: " + block.getName().getString());
                    }
                }
            }

            this.selectKeyWasPressed = pressed;
            if (this.pauseOnMining.getValue() && pressed) {
                this.resetTarget();
            } else {
                if (this.protectTool.getValue() && !mc.player.getAbilities().creativeMode) {
                    ItemStack mainHandStack = mc.player.getMainHandStack();
                    if (mainHandStack.getMaxDamage() > 0 && mainHandStack.getMaxDamage() - mainHandStack.getDamage() < MIN_TOOL_DURABILITY) {
                        ChatUtil.addChatMessage("Mining stopped to protect your tool.");
                        this.setEnabled(false);
                        return;
                    }
                }

                if (this.selection.is("Select") && this.block == null) {
                    this.resetTarget();
                } else if (this.mode.is("Packet")) {
                    this.packetBreak();
                } else if (!this.mode.is("Fast") || this.timerUtil.isReached(this.delay.getValue().longValue())) {
                    Set<Block> set = !this.selection.is("Whitelist") && !this.selection.is("Blacklist") ? Set.of() : this.blocks.resolveBlocks();
                    Vec3d eyePos = mc.player.getEyePos();
                    float digDistance = this.digDistance.getValue();
                    double d = (double)digDistance * digDistance;
                    int i = this.noDigUnderSelf.getValue() ? mc.player.getBlockPos().getY() : Integer.MIN_VALUE;
                    if (this.targetPos != null) {
                        BlockState state = mc.world.getBlockState(this.targetPos);
                        if (!this.isMineable(this.targetPos, state, eyePos, d, i, set)) {
                            this.resetTarget();
                        } else {
                            Spot spot = this.locateHitSpot(eyePos, this.targetPos);
                            if (spot == null) {
                                this.resetTarget();
                            } else {
                                this.direction = spot.side();
                                this.targetHitPos = spot.pos();
                            }
                        }
                    }

                    if (this.targetPos == null) {
                        Target target = this.selectTarget(eyePos, digDistance, d, i, set);
                        if (target == null) {
                            return;
                        }

                        this.targetPos = target.pos();
                        this.direction = target.side();
                        this.targetHitPos = target.hitPos();
                    }

                    boolean flag2 = true;
                    if (this.rotate.getValue()) {
                        Vec3d vec = this.targetHitPos != null ? this.targetHitPos : Vec3d.ofCenter(this.targetPos);
                        float degrees = (float)Math.toDegrees(Math.atan2(-(vec.x - eyePos.x), vec.z - eyePos.z));
                        float pitch = (float)MathHelper.clamp(
                            -Math.toDegrees(Math.atan2(vec.y - eyePos.y, Math.hypot(vec.x - eyePos.x, vec.z - eyePos.z))), -90.0, 90.0
                        );
                        RotationComponent.update(new Rotation(degrees, pitch), 180.0F, 180.0F, 1, 5);
                        if (this.mode.is("Legit")) {
                            float f3 = Math.abs(MathHelper.wrapDegrees(mc.player.getYaw() - degrees));
                            float f4 = Math.abs(mc.player.getPitch() - pitch);
                            flag2 = f3 < 25.0F && f4 < 25.0F;
                        }
                    }

                    if (flag2) {
                        Direction direction = this.direction != null ? this.direction : facingTowards(eyePos, this.targetPos);
                        if (mc.player.getAbilities().creativeMode && this.mode.is("Fast")) {
                            InvUtil.sendSequencedPacket(
                                sequence -> new PlayerActionC2SPacket(Action.START_DESTROY_BLOCK, this.targetPos, direction, sequence)
                            );
                            mc.interactionManager.breakBlock(this.targetPos);
                        } else {
                            int i2 = Math.max(1, this.digSpeed.getValue().intValue());

                            for (int j = 0; j < i2; j++) {
                                mc.interactionManager.updateBlockBreakingProgress(this.targetPos, direction);
                            }
                        }

                        if (this.swing.getValue()) {
                            mc.player.swingHand(Hand.MAIN_HAND);
                        }

                        if (this.mode.is("Fast")) {
                            this.timerUtil.reset();
                        }
                    }
                }
            }
        }
    }

    private void packetBreak() {
        Set<Block> set = !this.selection.is("Whitelist") && !this.selection.is("Blacklist") ? Set.of() : this.blocks.resolveBlocks();
        int i = this.noDigUnderSelf.getValue() ? mc.player.getBlockPos().getY() : Integer.MIN_VALUE;
        float digDistance = this.digDistance.getValue();
        double d = (double)digDistance * digDistance;
        Vec3d eyePos = mc.player.getEyePos();
        int rangeX = MathHelper.ceil(digDistance);
        int intValue = this.blocksPerTick.getValue().intValue();
        this.resetTarget();
        BlockPos center = BlockPos.ofFloored(eyePos);

        for (BlockPos iterateOutward : BlockPos.iterateOutwards(center, rangeX, rangeX, rangeX)) {
            if (intValue <= 0) {
                return;
            }

            BlockState blockState = mc.world.getBlockState(iterateOutward);
            if (this.isMineable(iterateOutward, blockState, eyePos, d, i, set) && (this.ignoreWalls.getValue() || this.locateHitSpot(eyePos, iterateOutward) != null)) {
                BlockPos immutable = iterateOutward.toImmutable();
                Direction direction = facingTowards(eyePos, immutable);
                if (this.targetPos == null) {
                    this.targetPos = immutable;
                    this.direction = direction;
                }

                InvUtil.sendSequencedPacket(sequence -> new PlayerActionC2SPacket(Action.START_DESTROY_BLOCK, immutable, direction, sequence));
                if (mc.player.getAbilities().creativeMode) {
                    mc.interactionManager.breakBlock(immutable);
                } else {
                    InvUtil.sendSequencedPacket(sequence2 -> new PlayerActionC2SPacket(Action.STOP_DESTROY_BLOCK, immutable, direction, sequence2));
                }

                if (this.swing.getValue()) {
                    mc.player.swingHand(Hand.MAIN_HAND);
                }

                intValue--;
            }
        }
    }

    private Target selectTarget(Vec3d pos, float value, double d, int i, Set<Block> set) {
        int rangeX = MathHelper.ceil(value);
        BlockPos center = BlockPos.ofFloored(pos);
        Target spot2 = null;
        double maxValue = Double.MAX_VALUE;

        for (BlockPos iterateOutward : BlockPos.iterateOutwards(center, rangeX, rangeX, rangeX)) {
            BlockState blockState = mc.world.getBlockState(iterateOutward);
            if (this.isMineable(iterateOutward, blockState, pos, d, i, set)) {
                Spot spot = this.locateHitSpot(pos, iterateOutward);
                if (spot != null) {
                    double squaredDistanceTo = pos.squaredDistanceTo(spot.pos());
                    double d3 = squaredDistanceTo;
                    if (this.orePriority.getValue()) {
                        int orePriority2 = orePriority(blockState.getBlock());
                        if (orePriority2 < 100) {
                            d3 = orePriority2 * 1000.0 + squaredDistanceTo;
                        } else {
                            d3 = 100000.0 + squaredDistanceTo;
                        }
                    }

                    if (d3 < maxValue) {
                        maxValue = d3;
                        spot2 = new Target(iterateOutward.toImmutable(), spot.side(), spot.pos());
                    }
                }
            }
        }

        return spot2;
    }

    private boolean isMineable(BlockPos pos, BlockState state, Vec3d vec, double d, int i, Set<Block> set) {
        if (pos.getY() < i) {
            return false;
        } else if (!state.isAir() && !(state.getBlock() instanceof FluidBlock)) {
            Block block = state.getBlock();
            if (block != Blocks.BEDROCK && block != Blocks.BARRIER && block != Blocks.END_PORTAL_FRAME) {
                if (state.getHardness(mc.world, pos) < 0.0F) {
                    return false;
                } else if (vec.squaredDistanceTo(Vec3d.ofCenter(pos)) > d) {
                    return false;
                } else {
                    return !this.isSelectedBlock(block, set) ? false : !this.avoidLava.getValue() || !this.isNextToLava(pos);
                }
            } else {
                return false;
            }
        } else {
            return false;
        }
    }

    private boolean isSelectedBlock(Block block, Set<Block> set) {
        return switch (this.selection.getValue()) {
            case "Select" -> block == this.block;
            case "Blacklist" -> !set.contains(block);
            case "Whitelist" -> set.contains(block);
            default -> true;
        };
    }

    private boolean isNextToLava(BlockPos pos) {
        for (Direction direction : Direction.values()) {
            if (mc.world.getBlockState(pos.offset(direction)).getBlock() == Blocks.LAVA) {
                return true;
            }
        }

        return false;
    }

    private Spot locateHitSpot(Vec3d start, BlockPos vec) {
        Vec3d pos = Vec3d.ofCenter(vec);
        if (this.ignoreWalls.getValue()) {
            return new Spot(facingTowards(start, vec), pos);
        } else {
            BlockHitResult blockHitResult = mc.world.raycast(new RaycastContext(start, pos, ShapeType.OUTLINE, FluidHandling.NONE, mc.player));
            if (blockHitResult.getType() == Type.BLOCK && blockHitResult.getBlockPos().equals(vec)) {
                return new Spot(blockHitResult.getSide(), blockHitResult.getPos());
            } else {
                Box expand = new Box(vec).expand(-0.08);
                Vec3d[] vecs = new Vec3d[]{
                    new Vec3d(expand.minX, pos.y, pos.z),
                    new Vec3d(expand.maxX, pos.y, pos.z),
                    new Vec3d(pos.x, expand.minY, pos.z),
                    new Vec3d(pos.x, expand.maxY, pos.z),
                    new Vec3d(pos.x, pos.y, expand.minZ),
                    new Vec3d(pos.x, pos.y, expand.maxZ),
                    new Vec3d(expand.minX, expand.minY, expand.minZ),
                    new Vec3d(expand.maxX, expand.minY, expand.minZ),
                    new Vec3d(expand.minX, expand.maxY, expand.minZ),
                    new Vec3d(expand.maxX, expand.maxY, expand.minZ),
                    new Vec3d(expand.minX, expand.minY, expand.maxZ),
                    new Vec3d(expand.maxX, expand.minY, expand.maxZ),
                    new Vec3d(expand.minX, expand.maxY, expand.maxZ),
                    new Vec3d(expand.maxX, expand.maxY, expand.maxZ)
                };

                for (Vec3d end : vecs) {
                    BlockHitResult raycast = mc.world
                        .raycast(new RaycastContext(start, end, ShapeType.OUTLINE, FluidHandling.NONE, mc.player));
                    if (raycast.getType() == Type.BLOCK && raycast.getBlockPos().equals(vec)) {
                        return new Spot(raycast.getSide(), raycast.getPos());
                    }
                }

                return null;
            }
        }
    }

    private static Direction facingTowards(Vec3d vec, BlockPos vec2) {
        Vec3d ofCenter = Vec3d.ofCenter(vec2);
        Direction facing = Direction.getFacing(vec.x - ofCenter.x, vec.y - ofCenter.y, vec.z - ofCenter.z);
        return facing != null ? facing : Direction.UP;
    }

    private static int orePriority(Block block) {
        if (block == Blocks.ANCIENT_DEBRIS) {
            return 0;
        } else if (block == Blocks.DIAMOND_ORE || block == Blocks.DEEPSLATE_DIAMOND_ORE) {
            return 1;
        } else if (block == Blocks.EMERALD_ORE || block == Blocks.DEEPSLATE_EMERALD_ORE) {
            return 2;
        } else if (block == Blocks.GOLD_ORE || block == Blocks.DEEPSLATE_GOLD_ORE || block == Blocks.NETHER_GOLD_ORE) {
            return 3;
        } else if (block == Blocks.IRON_ORE || block == Blocks.DEEPSLATE_IRON_ORE) {
            return 4;
        } else if (block == Blocks.LAPIS_ORE || block == Blocks.DEEPSLATE_LAPIS_ORE) {
            return 5;
        } else {
            return block != Blocks.REDSTONE_ORE && block != Blocks.DEEPSLATE_REDSTONE_ORE ? 100 : 6;
        }
    }

    @EventHandler
    public void onRender(EventRender3D event) {
        if (this.render.getValue() && this.targetPos != null && mc.player != null && mc.world != null) {
            BlockState blockState = mc.world.getBlockState(this.targetPos);
            if (!blockState.isAir()) {
                VoxelShape outlineShape = blockState.getOutlineShape(mc.world, this.targetPos);
                Box box = outlineShape.isEmpty() ? new Box(this.targetPos) : outlineShape.getBoundingBox().offset(this.targetPos);
                BoxRenderer.draw(event, this.bufferAllocator, box, this.renderColor.getValue(), true, true, false, 0.0F, 0.0F, 65, 220);
            }
        }
    }

    @Environment(EnvType.CLIENT)
    private record Spot(Direction side, Vec3d pos) {
    }

    @Environment(EnvType.CLIENT)
    private record Target(BlockPos pos, Direction side, Vec3d hitPos) {
    }
}
