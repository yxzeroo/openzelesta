package zelesta.topka.features.module.impl.render;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.client.util.BufferAllocator;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.registry.Registries;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.BlockPos.Mutable;
import net.minecraft.util.math.Box;
import net.minecraft.world.chunk.ChunkSection;
import net.minecraft.world.chunk.WorldChunk;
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
import zelesta.topka.other.theme.ThemeProvider;
import zelesta.topka.other.utils.aura.ReloadTimer;
import zelesta.topka.other.utils.colors.ColorUtil;
import zelesta.topka.other.utils.math.ChatUtil;
import zelesta.topka.other.utils.other.Instance;
import zelesta.topka.other.utils.render.BoxRenderer;

@ModuleInfo(
    name = "Block ESP",
    desc = "Highlights chosen blocks",
    category = Category.RENDER
)
@Environment(EnvType.CLIENT)
public class BlockESP extends Module {
    public final BlockListSetting blocks = new BlockListSetting(this, "Blocks");
    public final SliderSetting range;
    public final ModeSetting colorMode;
    public final ColorSetting color;
    public final SliderSetting rainbowSpeed;
    public final BooleanSetting fill;
    public final SliderSetting fillAlpha;
    public final BooleanSetting outline;
    public final SliderSetting outlineAlpha;
    public final BooleanSetting notify;
    private volatile List<BlockPos> foundPositions;
    private final Set<BlockPos> notifiedPositions;
    private final AtomicBoolean scanning;
    private final ReloadTimer reloadTimer;
    private final BufferAllocator bufferAllocator;

    public BlockESP() {
        this.blocks.addId("minecraft:diamond_ore");
        this.blocks.addId("minecraft:deepslate_diamond_ore");
        this.blocks.addId("minecraft:ancient_debris");
        this.blocks.addId("minecraft:spawner");
        this.blocks.addId("minecraft:chest");
        this.range = new SliderSetting(this, "Range", 32.0F, 8.0F, 128.0F, 4.0F);
        this.colorMode = new ModeSetting(this, "Color Mode", "Theme", "Block Color", "Custom", "Rainbow");
        this.color = new ColorSetting(this, "Color", -16711732).setVisible(() -> this.colorMode.is("Custom"));
        this.rainbowSpeed = new SliderSetting(this, "Rainbow speed", 1.0F, 0.1F, 4.0F, 0.1F).setVisible(() -> this.colorMode.is("Rainbow"));
        this.fill = new BooleanSetting(this, "Fill", true);
        this.fillAlpha = new SliderSetting(this, "Fill alpha", 0.35F, 0.05F, 1.0F, 0.05F).setVisible(this.fill::getValue);
        this.outline = new BooleanSetting(this, "Outline", true);
        this.outlineAlpha = new SliderSetting(this, "Outline alpha", 0.85F, 0.1F, 1.0F, 0.05F).setVisible(this.outline::getValue);
        this.notify = new BooleanSetting(this, "Chat Notify", false);
        this.foundPositions = List.of();
        this.notifiedPositions = ConcurrentHashMap.newKeySet();
        this.scanning = new AtomicBoolean(false);
        this.reloadTimer = new ReloadTimer();
        this.bufferAllocator = new BufferAllocator(32768);
    }

    public static BlockESP get() {
        return Instance.get(BlockESP.class);
    }

    @Override
    protected void onEnable() {
        this.foundPositions = List.of();
        this.notifiedPositions.clear();
        this.scanning.set(false);
    }

    @Override
    protected void onDisable() {
        this.foundPositions = List.of();
        this.notifiedPositions.clear();
        this.scanning.set(false);
    }

    @EventHandler
    public void onWorldLoad(WorldLoadEvent event) {
        this.foundPositions = List.of();
        this.notifiedPositions.clear();
    }

    @EventHandler
    public void onUpdate(EventUpdate event) {
        if (mc.player != null && mc.world != null) {
            if (this.reloadTimer.finished(400.0) && this.scanning.compareAndSet(false, true)) {
                Set<Block> resolveBlocks = this.blocks.resolveBlocks();
                if (resolveBlocks.isEmpty()) {
                    this.foundPositions = List.of();
                    this.scanning.set(false);
                } else {
                    BlockPos blockPos = mc.player.getBlockPos();
                    int i = Math.round(this.range.getValue());
                    double d = (double)i * i;
                    int i2 = (i >> 4) + 1;
                    int i3 = blockPos.getX() >> 4;
                    int i4 = blockPos.getZ() >> 4;
                    ClientWorld world = mc.world;
                    CompletableFuture.runAsync(
                        () -> {
                            try {
                                List<BlockPos> foundPositions = new ArrayList<>();
                                Mutable mutable = new Mutable();
                                int i5 = Math.max(world.getBottomY(), blockPos.getY() - i);
                                int i6 = Math.min(world.getTopYInclusive(), blockPos.getY() + i);
                                if (i5 <= i6) {
                                    for (int j = i3 - i2; j <= i3 + i2; j++) {
                                        for (int k = i4 - i2; k <= i4 + i2; k++) {
                                            if (world.isChunkLoaded(j, k)) {
                                                WorldChunk worldChunk = world.getChunkManager().getWorldChunk(j, k, false);
                                                if (worldChunk != null) {
                                                    int i7 = j << 4;
                                                    int i8 = k << 4;
                                                    boolean[] flags = wantedSections(worldChunk, resolveBlocks, i5, i6);

                                                    for (int l = 0; l < 16; l++) {
                                                        for (int m = 0; m < 16; m++) {
                                                            int x = i7 + l;
                                                            int z = i8 + m;
                                                            double d2 = x + 0.5 - blockPos.getX();
                                                            double d3 = z + 0.5 - blockPos.getZ();
                                                            if (!(d2 * d2 + d3 * d3 > d)) {
                                                                for (int n = i5; n <= i6; n++) {
                                                                    if (!flags[(n >> 4) - (i5 >> 4)]) {
                                                                        n |= 15;
                                                                    } else {
                                                                        BlockState blockState = worldChunk.getBlockState(
                                                                            mutable.set(x, n, z)
                                                                        );
                                                                        if (resolveBlocks.contains(blockState.getBlock())) {
                                                                            BlockPos immutable = mutable.toImmutable();
                                                                            foundPositions.add(immutable);
                                                                            if (this.notify.getValue() && this.notifiedPositions.add(immutable)) {
                                                                                ChatUtil.addChatMessage(
                                                                                    "Found "
                                                                                        + blockState.getBlock().getName().getString()
                                                                                        + " at "
                                                                                        + x
                                                                                        + ", "
                                                                                        + n
                                                                                        + ", "
                                                                                        + z
                                                                                );
                                                                            }
                                                                        }
                                                                    }
                                                                }
                                                            }
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }

                                    if (mc.world == world) {
                                        this.foundPositions = foundPositions;
                                    }

                                    return;
                                }

                                this.foundPositions = List.of();
                            } catch (Exception exception) {
                                return;
                            } finally {
                                this.scanning.set(false);
                                this.reloadTimer.reset();
                            }
                        }
                    );
                }
            }
        }
    }

    private static boolean[] wantedSections(WorldChunk worldChunk, Set<Block> set2, int i, int i2) {
        boolean[] flags = new boolean[(i2 >> 4) - (i >> 4) + 1];

        for (int j = 0; j < flags.length; j++) {
            ChunkSection section = worldChunk.getSection(worldChunk.sectionCoordToIndex((i >> 4) + j));
            flags[j] = section.hasAny(state -> set2.contains(state.getBlock()));
        }

        return flags;
    }

    @EventHandler
    public void onRender(EventRender3D event) {
        if (mc.player != null && !this.foundPositions.isEmpty()) {
            int i = (int)(this.fillAlpha.getValue() * 255.0F);
            int i2 = (int)(this.outlineAlpha.getValue() * 255.0F);
            List<BlockPos> foundPositions = this.foundPositions;
            List<Box> boxs = new ArrayList<>(foundPositions.size());
            int[] ints = new int[foundPositions.size()];

            for (int j = 0; j < foundPositions.size(); j++) {
                BlockPos pos = foundPositions.get(j);
                ints[j] = this.getColor(pos);
                boxs.add(new Box(pos));
            }

            BoxRenderer.draw(
                event,
                this.bufferAllocator,
                boxs,
                i3 -> ints[i3],
                this.fill.getValue(),
                this.outline.getValue(),
                true,
                0.35F,
                1.5F,
                i,
                i2,
                true
            );
        }
    }

    private int getColor(BlockPos pos) {
        switch (this.colorMode.getValue()) {
            case "Rainbow" -> {
                return ColorUtil.getGlobalRainbow(this.rainbowSpeed.getValue());
            }
            case "Theme" -> {
                return ThemeProvider.getVisualColor();
            }
            case "Custom" -> {
                return this.color.getValue();
            }
        }

        int swatchColor;
        if (mc.world != null) {
            Block block = mc.world.getBlockState(pos).getBlock();
            String toString = Registries.BLOCK.getId(block).toString();
            swatchColor = this.blocks.swatchColor(toString);
        } else {
            swatchColor = ThemeProvider.getVisualColor();
        }

        return swatchColor;
    }
}
