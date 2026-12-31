package zelesta.topka.features.module.impl.player.basefinder;

import java.util.Set;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.block.AbstractFireBlock;
import net.minecraft.block.AbstractRedstoneGateBlock;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.CampfireBlock;
import net.minecraft.block.CarpetBlock;
import net.minecraft.block.FallingBlock;
import net.minecraft.block.PaleMossCarpetBlock;
import net.minecraft.block.PillarBlock;
import net.minecraft.block.SnowBlock;
import net.minecraft.registry.Registries;
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.registry.tag.FluidTags;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction.Axis;
import net.minecraft.util.shape.VoxelShape;
import net.minecraft.world.EmptyBlockView;
import org.jspecify.annotations.Nullable;

@Environment(EnvType.CLIENT)
public final class BaseBlocks {
    public static final byte AIR = 0;
    public static final byte SOLID = 1;
    public static final byte HARD = 2;
    public static final byte FALLING = 3;
    public static final byte THIN = 4;
    public static final byte SPIKE = 5;
    public static final byte UNBREAKABLE = 6;
    public static final byte KEPT = 7;
    public static final byte WATER = 8;
    public static final byte LAVA = 9;
    public static final byte WEB = 10;
    private static final Set<Block> HAZARD_BLOCKS = Set.of(
        Blocks.POWDER_SNOW, Blocks.SWEET_BERRY_BUSH, Blocks.LILY_PAD, Blocks.BIG_DRIPLEAF, Blocks.CACTUS
    );
    private static final double MAX_FLAT_HEIGHT = 0.24;
    @Nullable
    private static BaseBlocks baseBlocks;
    public final byte[] space;
    public final byte[] evidence;

    private BaseBlocks() {
        int i = Block.STATE_IDS.size();
        this.space = new byte[i];
        this.evidence = new byte[i];

        for (int j = 0; j < i; j++) {
            BlockState state = Block.STATE_IDS.get(j);
            if (state != null) {
                boolean flag = state.isOf(Blocks.DEEPSLATE) && state.get(PillarBlock.AXIS) != Axis.Y;
                String path = Registries.BLOCK.getId(state.getBlock()).getPath();
                BaseKind baseKind = flag ? BaseKind.BUILT : BaseKind.of(path);
                byte classify2 = classify(state);
                this.evidence[j] = (byte)baseKind.ordinal();
                this.space[j] = solid(classify2) && classify2 != 5 && BaseKind.keep(baseKind, path) ? 7 : classify2;
            }
        }
    }

    public static BaseBlocks get() {
        BaseBlocks baseBlocks2 = baseBlocks;
        if (baseBlocks2 == null) {
            baseBlocks2 = baseBlocks = new BaseBlocks();
        }

        return baseBlocks2;
    }

    public static boolean solid(byte b) {
        return b == 1 || b == 2 || b == 3 || b == 5 || b == 6 || b == 7;
    }

    public static byte of(BlockState state) {
        return get().space[Block.getRawIdFromState(state)];
    }

    private static byte classify(BlockState state) {
        if (state.isAir()) {
            return 0;
        } else if (state.getFluidState().isIn(FluidTags.LAVA)) {
            return 9;
        } else {
            Block block = state.getBlock();
            if (block == Blocks.COBWEB) {
                return 10;
            } else if (!HAZARD_BLOCKS.contains(block) && !(block instanceof AbstractFireBlock) && !(block instanceof CampfireBlock)) {
                boolean flag = false;

                boolean flag2;
                try {
                    VoxelShape collisionShape = state.getCollisionShape(EmptyBlockView.INSTANCE, BlockPos.ORIGIN);
                    flag2 = !collisionShape.isEmpty();
                    double d = flag2 ? collisionShape.getMax(Axis.Y) : 0.0;
                    flag = d > 1.01;
                    if (flag2 && d < MAX_FLAT_HEIGHT) {
                        return (byte)(!(block instanceof CarpetBlock)
                                && !(block instanceof PaleMossCarpetBlock)
                                && !(block instanceof SnowBlock)
                                && !(block instanceof AbstractRedstoneGateBlock)
                            ? 4
                            : 0);
                    }
                } catch (RuntimeException exception) {
                    flag2 = true;
                }

                if (!flag2) {
                    return (byte)(state.getFluidState().isEmpty() ? 0 : 8);
                } else if (state.isOf(Blocks.POINTED_DRIPSTONE)) {
                    return 5;
                } else {
                    float hardness = block.getHardness();
                    if (!(hardness < 0.0F) && !(hardness >= 40.0F)) {
                        return (byte)(flag
                            ? 5
                            : (block instanceof FallingBlock ? 3 : (hardness >= 1.5F && !state.isIn(BlockTags.PICKAXE_MINEABLE) ? 2 : 1)));
                    } else {
                        return 6;
                    }
                }
            } else {
                return 4;
            }
        }
    }
}
