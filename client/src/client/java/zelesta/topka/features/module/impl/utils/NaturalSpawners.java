package zelesta.topka.features.module.impl.utils;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.registry.Registries;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.BlockPos.Mutable;
import net.minecraft.world.World;

@Environment(EnvType.CLIENT)
public final class NaturalSpawners {
    private NaturalSpawners() {
    }

    public static boolean loadedAround(World world, BlockPos pos) {
        return world.isChunkLoaded(pos.getX() - 7 >> 4, pos.getZ() - 7 >> 4)
            && world.isChunkLoaded(pos.getX() + 7 >> 4, pos.getZ() - 7 >> 4)
            && world.isChunkLoaded(pos.getX() - 7 >> 4, pos.getZ() + 7 >> 4)
            && world.isChunkLoaded(pos.getX() + 7 >> 4, pos.getZ() + 7 >> 4);
    }

    public static boolean natural(World world, String text, BlockPos pos) {
        Mutable mutable = new Mutable();
        int getX = pos.getX();
        int getY = pos.getY();
        int getZ = pos.getZ();
        return switch (text) {
            case "spider" -> looksLikeDungeon(world, mutable, getX, getY, getZ) || getY > 50 && countMineshaftBlocks(world, mutable, getX, getY, getZ, false) >= 5;
            case "zombie", "skeleton" -> looksLikeDungeon(world, mutable, getX, getY, getZ);
            case "cave_spider" -> countMineshaftBlocks(world, mutable, getX, getY, getZ, true) >= 5;
            case "" -> looksLikeDungeon(world, mutable, getX, getY, getZ)
                || countMineshaftBlocks(world, mutable, getX, getY, getZ, false) >= 5
                || looksLikeStronghold(world, mutable, getX, getY, getZ);
            case "silverfish" -> looksLikeStronghold(world, mutable, getX, getY, getZ);
            default -> false;
        };
    }

    private static String blockName(World world, Mutable mutable, int x, int y, int z) {
        return Registries.BLOCK.getId(world.getBlockState(mutable.set(x, y, z)).getBlock()).getPath();
    }

    private static boolean looksLikeDungeon(World world, Mutable mutable, int i, int i2, int i3) {
        int i4 = 0;
        int i5 = 0;

        for (int j = -2; j <= 2; j++) {
            for (int k = -2; k <= 2; k++) {
                String string = blockName(world, mutable, i + k, i2 - 1, i3 + j);
                i4 += string.equals("mossy_cobblestone") ? 1 : 0;
                i5 += string.equals("cobblestone") ? 1 : 0;
            }
        }

        if (i4 >= 5 && i4 + i5 >= 11) {
            return true;
        } else {
            int i6 = 0;

            for (int l = 0; l < 4; l++) {
                boolean flag = false;

                for (int m = 3; m <= 4; m++) {
                    int i7 = 0;

                    for (int n = 0; n < 15; n++) {
                        int i8 = n % 5 - 2;
                        int i9 = l % 2 == 0 ? m : -m;
                        String string2 = blockName(
                            world, mutable, l < 2 ? i + i9 : i + i8, i2 + n / 5, l < 2 ? i3 + i8 : i3 + i9
                        );
                        i7 += !string2.equals("cobblestone") && !string2.equals("mossy_cobblestone") ? 0 : 1;
                    }

                    flag |= i7 >= 9;
                }

                i6 += flag ? 1 : 0;
            }

            if (i6 < 3 && i6 != 0) {
                int i10 = 0;

                for (int i11 = 0; i11 < 75; i11++) {
                    i10 += blockName(world, mutable, i + i11 % 5 - 2, i2 + i11 / 25, i3 + i11 / 5 % 5 - 2).equals("cave_air")
                        ? 1
                        : 0;
                }

                return i4 >= 3 && i4 >= i5 || i6 == 2 && i10 >= 45;
            } else {
                return i6 > 0;
            }
        }
    }

    private static int countMineshaftBlocks(World world, Mutable mutable, int i, int i2, int i3, boolean flag) {
        int i4 = 0;

        for (int j = -1; j <= 2; j++) {
            for (int k = -5; k <= 5; k++) {
                for (int l = -5; l <= 5; l++) {
                    String string = blockName(world, mutable, i + l, i2 + j, i3 + k);
                    boolean flag2 = string.equals("cobweb")
                        || flag && (string.equals("rail") || string.endsWith("_planks") || string.endsWith("_fence"));
                    i4 += flag2 ? 1 : 0;
                }
            }
        }

        return i4;
    }

    private static boolean looksLikeStronghold(World world, Mutable mutable, int i, int i2, int i3) {
        int i4 = 0;
        int i5 = 0;
        int i6 = 0;

        for (int j = -3; j <= 3; j++) {
            for (int k = -7; k <= 7; k++) {
                for (int l = -7; l <= 7; l++) {
                    String string = blockName(world, mutable, i + l, i2 + j, i3 + k);
                    i4 += string.equals("end_portal_frame") ? 1 : 0;
                    if (string.contains("stone_brick") && !string.contains("blackstone")) {
                        i5++;
                        i6 += !string.startsWith("mossy") && !string.startsWith("cracked") && !string.startsWith("infested") ? 0 : 1;
                    }
                }
            }
        }

        return i4 >= 3 || i5 >= 24 && i6 * 6 > i5;
    }
}
