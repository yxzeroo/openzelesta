package zelesta.topka.features.module.impl.player.basefinder;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.block.BarrelBlock;
import net.minecraft.block.BeaconBlock;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.ChestBlock;
import net.minecraft.block.ShulkerBoxBlock;
import net.minecraft.block.TrappedChestBlock;
import net.minecraft.block.enums.ChestType;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.Entity;
import net.minecraft.entity.ItemEntity;
import net.minecraft.entity.decoration.EndCrystalEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.registry.Registries;
import net.minecraft.screen.ScreenHandler;
import net.minecraft.screen.slot.Slot;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.BlockPos.Mutable;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;
import net.minecraft.world.RaycastContext.FluidHandling;
import net.minecraft.world.RaycastContext.ShapeType;
import org.jspecify.annotations.Nullable;

@Environment(EnvType.CLIENT)
public final class BaseLook {
    private static final Set<String> JUNK_ITEM_IDS = Set.of(
        "stone",
        "cobblestone",
        "deepslate",
        "cobbled_deepslate",
        "tuff",
        "dirt",
        "coarse_dirt",
        "grass_block",
        "gravel",
        "sand",
        "red_sand",
        "sandstone",
        "granite",
        "diorite",
        "andesite",
        "calcite",
        "netherrack",
        "clay_ball",
        "flint",
        "stick",
        "rotten_flesh",
        "spider_eye",
        "poisonous_potato",
        "wheat_seeds",
        "beetroot_seeds",
        "melon_seeds",
        "pumpkin_seeds",
        "bowl",
        "snowball",
        "egg",
        "feather",
        "kelp",
        "bamboo",
        "cactus",
        "torch",
        "ladder",
        "furnace",
        "crafting_table",
        "chest",
        "hopper",
        "leather_boots",
        "leather_helmet",
        "stone_pickaxe",
        "stone_sword",
        "stone_axe",
        "stone_shovel",
        "wooden_pickaxe",
        "wooden_sword",
        "wooden_axe",
        "wooden_shovel",
        "wooden_hoe",
        "stone_hoe",
        "glass_bottle",
        "string",
        "ink_sac",
        "vine",
        "moss_block",
        "pointed_dripstone",
        "dripstone_block",
        "cobweb"
    );
    private static final Set<String> VALUABLE_ITEM_IDS = Set.of(
        "spawner",
        "beacon",
        "elytra",
        "totem_of_undying",
        "nether_star",
        "netherite_ingot",
        "netherite_block",
        "netherite_scrap",
        "ancient_debris",
        "enchanted_golden_apple",
        "diamond_block",
        "emerald_block",
        "gold_block",
        "iron_block",
        "mace",
        "heavy_core",
        "trident",
        "netherite_upgrade_smithing_template",
        "dragon_egg",
        "dragon_head",
        "conduit",
        "heart_of_the_sea"
    );
    private static final double REACH = 4.2;
    private static final int SCREEN_TIMEOUT_TICKS = 24;
    private static final int MAX_CONTAINERS = 40;
    private static final int LOOK_TIMEOUT_TICKS = 2000;
    private static final int OPEN_DELAY_TICKS = 4;
    private static final int OPEN_TIMEOUT_TICKS = 45;
    private static final int APPROACH_TIMEOUT_TICKS = 500;
    private static final int DIRECT_ATTEMPTS = 2;
    private static final int REQUIRED_LOADED_RADIUS = 9;
    private BaseSites.Spot now;
    private final List<BlockPos> containers = new ArrayList<>();
    private final Set<BlockPos> done = new HashSet<>();
    private final List<BaseSpawners.Passed> spawnersToVisit = new ArrayList<>();
    private BaseSpawners baseSpawners;
    private int containerCount;
    private int blockedContainers;
    private int beaconCount;
    private int openedCount;
    private int lootedCount;
    private int lootScore;
    private boolean working;
    private boolean readingContainer;
    private boolean partlyUnloaded;
    private int screenTicks;
    private int ticks;
    private int openTicks;
    private int approachTicks;
    private int approachAttempts;
    private boolean touching;
    private int spawnersConfirmed;
    @Nullable
    private BlockPos containerPos;
    @Nullable
    private BlockPos approachTarget;
    private BaseDamage.Type damage = BaseDamage.Type.CLEAR;

    public boolean working() {
        return this.working;
    }

    public boolean touching() {
        return this.touching;
    }

    public BaseDamage.Type damage() {
        return this.damage;
    }

    public boolean owns(Screen screen) {
        return this.working && screen instanceof HandledScreen;
    }

    public void now(BaseSites.Spot now) {
        this.now = now;
    }

    public void stop(MinecraftClient client) {
        this.working = false;
        this.readingContainer = false;
        this.approachTarget = null;
        this.containerPos = null;
        if (client.player != null && client.currentScreen instanceof HandledScreen) {
            client.player.closeHandledScreen();
        }
    }

    public void begin(MinecraftClient client, ClientPlayerEntity player, BaseSites.Spot now, BaseSpawners baseSpawners, BaseExtent baseExtent) {
        this.now = now;
        this.baseSpawners = baseSpawners;
        this.containers.clear();
        this.done.clear();
        this.spawnersToVisit.clear();
        this.containerCount = this.blockedContainers = this.beaconCount = this.openedCount = this.lootedCount = this.lootScore = this.spawnersConfirmed = 0;
        this.ticks = this.openTicks = this.approachTicks = this.approachAttempts = 0;
        this.readingContainer = false;
        this.partlyUnloaded = false;
        this.touching = false;
        this.approachTarget = null;
        this.containerPos = null;
        this.damage = BaseDamage.Type.CLEAR;
        this.working = true;
        if (client.world != null) {
            this.scan(client.world, now, true);
            Vec3d entityPos = player.getEntityPos();
            this.spawnersToVisit.addAll(baseSpawners.of(now, BaseSpawners.Reason.OWN));
            this.spawnersToVisit.addAll(baseSpawners.of(now, BaseSpawners.Reason.DOUBT));
            this.spawnersToVisit.removeIf(spot -> baseExtent != null && baseExtent.shut(spot.x(), spot.z()));
            this.spawnersToVisit.sort(Comparator.comparingDouble(spot2 -> spot2.away(entityPos)));
            if (this.damage != BaseDamage.Type.CLEAR) {
                this.containers.clear();
                this.spawnersToVisit.clear();
                this.working = false;
            }
        }
    }

    private void scan(ClientWorld world, BaseSites.Spot spot, boolean flag3) {
        int x = MathHelper.floor(spot.x());
        int y = MathHelper.floor(spot.y());
        int z = MathHelper.floor(spot.z());
        BaseDamage baseDamage = new BaseDamage();
        List<BlockPos> pos = new ArrayList<>();
        int blockedContainers = 0;
        int beaconCount = 0;
        boolean partlyUnloaded = false;
        Mutable pos2 = new Mutable();

        for (int j = -14; j <= 14; j++) {
            for (int k = -24; k <= 24; k++) {
                for (int l = -24; l <= 24; l++) {
                    pos2.set(x + l, y + j, z + k);
                    if (!world.isOutOfHeightLimit(pos2)) {
                        if (!world.isChunkLoaded(pos2.getX() >> 4, pos2.getZ() >> 4)) {
                            if (Math.abs(l) <= 9 && Math.abs(k) <= 9) {
                                partlyUnloaded = true;
                            }
                        } else {
                            BlockState blockState = world.getBlockState(pos2);
                            Block block = blockState.getBlock();
                            boolean flag5 = block instanceof ChestBlock || block instanceof BarrelBlock || block instanceof ShulkerBoxBlock;
                            int i3 = blockState.isAir()
                                ? 1
                                : (blockState.isOf(Blocks.OBSIDIAN) ? 4 : (flag5 ? 3 : (blockState.isOpaqueFullCube() ? 2 : 5)));
                            baseDamage.put(l, j, k, (byte)i3);
                            if (!blockState.isAir()) {
                                if (block instanceof ShulkerBoxBlock) {
                                    BlockPos offset = pos2.offset(blockState.get(ShulkerBoxBlock.FACING));
                                    if (world.getBlockState(offset).getCollisionShape(world, offset).isEmpty()) {
                                        pos.add(pos2.toImmutable());
                                    } else {
                                        blockedContainers++;
                                    }
                                } else if (block instanceof BeaconBlock) {
                                    beaconCount++;
                                } else if (block instanceof BarrelBlock) {
                                    pos.add(pos2.toImmutable());
                                } else if (block instanceof ChestBlock && blockState.get(ChestBlock.CHEST_TYPE) != ChestType.RIGHT) {
                                    if (!(block instanceof TrappedChestBlock) && canOpenChest(world, pos2, blockState)) {
                                        pos.add(pos2.toImmutable());
                                    } else {
                                        blockedContainers++;
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        Box box = new Box(new BlockPos(x, y, z)).expand(24.0, 14.0, 24.0);

        for (Entity entity : world.getEntitiesByClass(
            Entity.class,
            box,
            entity2 -> entity2.isAlive()
                && (entity2 instanceof EndCrystalEntity || entity2 instanceof ItemEntity itemEntity && itemEntity.getStack().isOf(Items.END_CRYSTAL))
        )) {
            baseDamage.crystal(entity.getBlockX() - x, entity.getBlockY() - y, entity.getBlockZ() - z, entity instanceof ItemEntity);
        }

        this.damage = baseDamage.reason();
        this.partlyUnloaded = partlyUnloaded;
        this.blockedContainers = blockedContainers;
        this.beaconCount = beaconCount;
        if (flag3) {
            pos.sort(Comparator.comparingDouble(pos4 -> pos4.getSquaredDistance(x, y, z)));
            if (pos.size() > 40) {
                pos.subList(40, pos.size()).clear();
            }

            this.containers.clear();
            this.containers.addAll(pos);
            this.containerCount = pos.size();
        }
    }

    private static boolean canOpenChest(ClientWorld world, BlockPos pos, BlockState state) {
        return ChestBlock.isChestBlocked(world, pos)
            ? false
            : state.get(ChestBlock.CHEST_TYPE) == ChestType.SINGLE
                || !ChestBlock.isChestBlocked(world, pos.offset(ChestBlock.getFacing(state)));
    }

    private double targetCost(ClientWorld clientWorld, BlockPos vec, BlockPos vec2) {
        Block block = clientWorld.getBlockState(vec2).getBlock();
        double d = 8.0;
        int i = 0;

        for (BlockPos pos : this.done) {
            d = Math.min(d, Math.sqrt(pos.getSquaredDistance(vec2)));
            if (clientWorld.getBlockState(pos).isOf(block)) {
                i++;
            }
        }

        return Math.sqrt(vec2.getSquaredDistance(vec)) + 5.0 * i - 1.2 * d - (block instanceof ShulkerBoxBlock ? 16.0 : 0.0);
    }

    @Nullable
    private BlockPos chooseContainer(ClientWorld clientWorld, ClientPlayerEntity player) {
        BlockPos pos = null;
        double maxValue = Double.MAX_VALUE;
        BlockPos blockPos = player.getBlockPos();

        for (BlockPos container : this.containers) {
            double d = this.targetCost(clientWorld, blockPos, container);
            if (d < maxValue) {
                maxValue = d;
                pos = container;
            }
        }

        return pos;
    }

    public void tick(MinecraftClient client, ClientPlayerEntity player, BaseKit baseKit, BaseDescent baseDescent, BaseControls baseControls) {
        if (this.working && client.world != null) {
            if (++this.ticks > LOOK_TIMEOUT_TICKS) {
                baseDescent.stop();
                this.working = false;
            } else if (this.readingContainer) {
                this.readOpenContainer(client, player);
                baseControls.keys(false, false, false, false, false, false);
            } else {
                this.touching = !this.spawnersToVisit.isEmpty();
                boolean flag3 = !this.spawnersToVisit.isEmpty();
                BlockPos vec;
                if (flag3) {
                    BaseSpawners.Passed spot = this.spawnersToVisit.get(0);
                    vec = new BlockPos(spot.x(), spot.y(), spot.z());
                } else {
                    if (this.containerPos == null) {
                        this.containerPos = this.chooseContainer(client.world, player);
                    }

                    vec = this.containerPos;
                }

                if (vec == null) {
                    this.working = false;
                } else if (!flag3 && BaseBlocks.of(client.world.getBlockState(vec)) == 0) {
                    this.markDone(vec);
                } else {
                    BlockHitResult blockHitResult = flag3 ? null : findOpenHit(client.world, player, vec);
                    boolean flag4 = flag3
                        ? player.getEyePos().distanceTo(Vec3d.ofCenter(vec)) <= 4.2 && canSee(client.world, player, vec)
                        : blockHitResult != null;
                    if (!flag4) {
                        this.approach(client, player, baseKit, baseDescent, baseControls, vec, flag3);
                    } else {
                        baseDescent.stop();
                        this.approachTarget = null;
                        this.approachTicks = this.approachAttempts = 0;
                        baseControls.keys(false, false, false, false, player.isTouchingWater(), false);
                        if (flag3) {
                            baseControls.lookAt(player, Vec3d.ofCenter(vec), true);
                            BaseSpawners.Passed spot2 = this.spawnersToVisit.remove(0);
                            boolean isOf = client.world.getBlockState(vec).isOf(Blocks.SPAWNER);
                            this.baseSpawners.touched(spot2, isOf);
                            if (isOf) {
                                this.spawnersConfirmed++;
                            }

                            this.touching = !this.spawnersToVisit.isEmpty();
                        } else {
                            baseControls.lookAt(player, blockHitResult.getPos(), true);
                            this.openTicks++;
                            boolean flag6 = client.crosshairTarget instanceof BlockHitResult blockHitResult2
                                && blockHitResult2.getType() == HitResult.Type.BLOCK
                                && isSameChest(client.world, blockHitResult2.getBlockPos(), vec);
                            if (this.openTicks >= 4 && (flag6 || this.openTicks >= 15)) {
                                if (this.openTicks <= 45 && client.interactionManager != null && !player.isSneaking()) {
                                    BlockHitResult hitResult = flag6 ? (BlockHitResult)client.crosshairTarget : blockHitResult;
                                    client.interactionManager.interactBlock(player, Hand.MAIN_HAND, hitResult);
                                    player.swingHand(Hand.MAIN_HAND);
                                    this.readingContainer = true;
                                    this.screenTicks = 0;
                                    this.openTicks = 0;
                                } else {
                                    if (this.openTicks > 45) {
                                        this.markDone(vec);
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    private void approach(
        MinecraftClient client, ClientPlayerEntity player, BaseKit baseKit, BaseDescent baseDescent, BaseControls baseControls, BlockPos approachTarget, boolean flag3
    ) {
        this.openTicks = 0;
        if (++this.approachTicks > APPROACH_TIMEOUT_TICKS) {
            baseDescent.stop();
            this.giveUpOn(approachTarget, flag3);
        } else {
            if (baseDescent.state() == BaseDescent.State.IDLE || !approachTarget.equals(this.approachTarget)) {
                BlockPos pos = this.approachAttempts >= 2 ? side(player, approachTarget, this.approachAttempts - 2) : approachTarget;
                this.approachTarget = approachTarget;
                baseDescent.to(player, baseKit, pos.getX(), pos.getY(), pos.getZ(), this.approachAttempts >= 2 ? 0 : 3);
            }

            baseDescent.tick(client, player, baseKit, baseControls);
            if (baseDescent.state() == BaseDescent.State.STUCK || baseDescent.state() == BaseDescent.State.THERE) {
                baseDescent.stop();
                this.approachTarget = null;
                if (++this.approachAttempts >= 6) {
                    this.giveUpOn(approachTarget, flag3);
                }
            }
        }
    }

    private void giveUpOn(BlockPos pos, boolean flag3) {
        this.approachTicks = this.approachAttempts = 0;
        if (flag3) {
            if (!this.spawnersToVisit.isEmpty()) {
                this.spawnersToVisit.remove(0);
            }
        } else {
            this.markDone(pos);
        }
    }

    private void markDone(BlockPos pos) {
        this.containers.remove(pos);
        this.done.add(pos);
        this.containerPos = null;
        this.openTicks = 0;
        this.approachTicks = this.approachAttempts = 0;
    }

    private static BlockPos side(ClientPlayerEntity player, BlockPos pos, int i) {
        List<BlockPos> pos2 = new ArrayList<>(List.of(pos.north(), pos.south(), pos.west(), pos.east()));
        Vec3d entityPos = player.getEntityPos();
        pos2.sort(
            Comparator.comparingDouble(
                pos3 -> Math.abs(pos3.getX() + 0.5 - entityPos.x) + Math.abs(pos3.getY() - entityPos.y) + Math.abs(pos3.getZ() + 0.5 - entityPos.z)
            )
        );
        pos2.add(pos.up());
        return pos2.get(Math.min(i, pos2.size() - 1));
    }

    private static boolean isSameChest(ClientWorld clientWorld, BlockPos pos, BlockPos o) {
        if (pos.equals(o)) {
            return true;
        } else {
            BlockState blockState = clientWorld.getBlockState(o);
            return blockState.getBlock() instanceof ChestBlock
                && blockState.get(ChestBlock.CHEST_TYPE) != ChestType.SINGLE
                && pos.equals(o.offset(ChestBlock.getFacing(blockState)));
        }
    }

    @Nullable
    private static BlockHitResult findOpenHit(ClientWorld clientWorld, ClientPlayerEntity entity, BlockPos vec) {
        Vec3d eyePos = entity.getEyePos();
        Vec3d ofCenter = Vec3d.ofCenter(vec);
        if (eyePos.distanceTo(ofCenter) > 4.8) {
            return null;
        } else {
            BlockHitResult blockHitResult = null;
            double maxValue = Double.MAX_VALUE;

            for (Direction direction : Direction.values()) {
                for (double d : new double[]{0.0, -0.28, 0.28}) {
                    double d2 = 0.43;
                    double d3 = direction == Direction.UP ? 0.37 : 0.49;
                    Vec3d vec3 = ofCenter.add(
                        direction.getOffsetX() * d2 + (direction.getOffsetX() == 0 ? d : 0.0),
                        direction.getOffsetY() * d3,
                        direction.getOffsetZ() * d2 + (direction.getOffsetX() != 0 ? d : 0.0)
                    );
                    double distanceTo = eyePos.distanceTo(vec3);
                    if (!(distanceTo > 4.2) && !(distanceTo >= maxValue)) {
                        Vec3d end = vec3.add(vec3.subtract(eyePos).normalize().multiply(0.2));
                        BlockHitResult raycast = clientWorld.raycast(new RaycastContext(eyePos, end, ShapeType.OUTLINE, FluidHandling.NONE, entity));
                        if (raycast.getType() == HitResult.Type.BLOCK && isSameChest(clientWorld, raycast.getBlockPos(), vec)) {
                            blockHitResult = raycast;
                            maxValue = distanceTo;
                        }
                    }
                }
            }

            return blockHitResult;
        }
    }

    private static boolean canSee(ClientWorld clientWorld, ClientPlayerEntity entity, BlockPos vec) {
        Vec3d eyePos = entity.getEyePos();
        BlockHitResult blockHitResult = clientWorld.raycast(new RaycastContext(eyePos, Vec3d.ofCenter(vec), ShapeType.OUTLINE, FluidHandling.NONE, entity));
        return blockHitResult.getBlockPos().equals(vec) || blockHitResult.getType() == HitResult.Type.MISS;
    }

    private void readOpenContainer(MinecraftClient client, ClientPlayerEntity player) {
        this.screenTicks++;
        if (client.currentScreen instanceof HandledScreen && player.currentScreenHandler != player.playerScreenHandler) {
            ScreenHandler currentScreenHandler = player.currentScreenHandler;
            int i = 0;
            boolean flag3 = false;

            for (Slot slot : currentScreenHandler.slots) {
                if (slot.inventory != player.getInventory()) {
                    ItemStack stack = slot.getStack();
                    if (!stack.isEmpty()) {
                        flag3 = true;
                        i += worth(Registries.ITEM.getId(stack.getItem()).getPath());
                    }
                }
            }

            if (this.screenTicks >= 5 || flag3 && this.screenTicks >= 3) {
                this.openedCount++;
                if (i >= 3) {
                    this.lootedCount++;
                }

                this.lootScore = this.lootScore + Math.min(i, 8);
                if (this.containerPos != null) {
                    this.markDone(this.containerPos);
                }

                player.closeHandledScreen();
                this.readingContainer = false;
            }
        } else {
            if (this.screenTicks > 24) {
                this.readingContainer = false;
                if (this.containerPos != null) {
                    this.markDone(this.containerPos);
                }
            }
        }
    }

    public static int worth(String text) {
        if (text.equals("end_crystal") || text.equals("obsidian")) {
            return 0;
        } else if (!VALUABLE_ITEM_IDS.contains(text) && !text.endsWith("shulker_box") && !text.startsWith("netherite_")) {
            return !JUNK_ITEM_IDS.contains(text) && !text.endsWith("_sapling") && !text.endsWith("_leaves") ? 1 : 0;
        } else {
            return 100;
        }
    }

    public static int enough(int i) {
        return Math.clamp((long)(4 + (i - 8) / 5), 4, 9);
    }

    public Type finish(MinecraftClient client, BaseSites.Spot spot, boolean flag3) {
        this.working = false;
        this.readingContainer = false;
        if (client.player != null && client.currentScreen instanceof HandledScreen) {
            client.player.closeHandledScreen();
        }

        if (client.world == null) {
            return Type.UNSURE;
        } else {
            if (this.damage == BaseDamage.Type.CLEAR) {
                this.scan(client.world, spot, false);
            }

            if (this.damage != BaseDamage.Type.CLEAR) {
                return Type.RAIDED;
            } else if (this.partlyUnloaded) {
                return Type.UNSURE;
            } else if (flag3) {
                return Type.WHOLE;
            } else {
                int i = this.containers.size();
                int i2 = Math.max(this.containerCount, this.openedCount + i);
                int i3 = Math.min(i2, enough(i2));
                if (this.openedCount == 0 && this.containerCount == 0) {
                    return this.spawnersConfirmed <= 0 && this.beaconCount <= 0 && !spot.certain() ? Type.UNSURE : Type.WHOLE;
                } else if (this.openedCount < i3) {
                    return i > 0 ? Type.LOOK : Type.UNSURE;
                } else if (this.openedCount == 0) {
                    return Type.UNSURE;
                } else {
                    return (this.lootedCount * 2 <= this.openedCount || this.lootScore < Math.max(8, this.openedCount * 3))
                            && this.spawnersConfirmed <= 0
                            && this.beaconCount <= 0
                        ? Type.RAIDED
                        : Type.WHOLE;
                }
            }
        }
    }

    @Environment(EnvType.CLIENT)
    public static enum Type {
        WHOLE,
        RAIDED,
        LOOK,
        UNSURE;
    }
}
