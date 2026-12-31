package zelesta.topka.features.module.impl.render;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.block.BlockState;
import net.minecraft.block.BlockWithEntity;
import net.minecraft.client.gui.screen.ingame.GenericContainerScreen;
import net.minecraft.client.util.BufferAllocator;
import net.minecraft.client.util.InputUtil;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.network.packet.c2s.play.PlayerInteractBlockC2SPacket;
import net.minecraft.screen.slot.Slot;
import net.minecraft.util.collection.DefaultedList;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import zelesta.topka.features.module.api.Category;
import zelesta.topka.features.module.api.Module;
import zelesta.topka.features.module.api.ModuleInfo;
import zelesta.topka.features.module.api.settings.impl.BindSetting;
import zelesta.topka.features.module.api.settings.impl.BooleanSetting;
import zelesta.topka.features.module.api.settings.impl.ColorSetting;
import zelesta.topka.features.module.api.settings.impl.ModeSetting;
import zelesta.topka.features.module.api.settings.impl.SliderSetting;
import zelesta.topka.other.manager.event_impl.EventPacket;
import zelesta.topka.other.manager.event_impl.EventRender3D;
import zelesta.topka.other.manager.event_impl.EventTick;
import zelesta.topka.other.manager.event_impl.WorldLoadEvent;
import zelesta.topka.other.manager.events.orbit.EventHandler;
import zelesta.topka.other.theme.ThemeProvider;
import zelesta.topka.other.utils.colors.ColorUtil;
import zelesta.topka.other.utils.math.StopWatchShadow;
import zelesta.topka.other.utils.other.Instance;
import zelesta.topka.other.utils.render.BoxRenderer;

@ModuleInfo(
    name = "Storage Tracker",
    desc = "Tracks chest contents",
    category = Category.RENDER
)
@Environment(EnvType.CLIENT)
public class StorageTracker extends Module {
    private final SliderSetting maxContainers = new SliderSetting(this, "Max containers", 128.0F, 16.0F, 512.0F, 8.0F);
    private final BindSetting findKey = new BindSetting(this, "Find key", -1);
    private final BooleanSetting showRemembered = new BooleanSetting(this, "Show remembered", true);
    public final ModeSetting colorMode = new ModeSetting(this, "Color", "Theme", "Rainbow", "Custom");
    public final SliderSetting rainbowSpeed = new SliderSetting(this, "Rainbow speed", 1.0F, 0.1F, 4.0F, 0.1F)
        .setVisible(() -> this.colorMode.is("Rainbow"));
    public final ColorSetting customColor = new ColorSetting(this, "Custom color", -10040065).setVisible(() -> this.colorMode.is("Custom"));
    private final Map<BlockPos, Set<Item>> containerContents = new ConcurrentHashMap<>();
    private final BufferAllocator bufferAllocator = new BufferAllocator(16384);
    private final StopWatchShadow stopWatchShadow = new StopWatchShadow();
    private BlockPos openedContainerPos;

    public static StorageTracker get() {
        return Instance.get(StorageTracker.class);
    }

    @Override
    public void onDisable() {
        super.onDisable();
        this.containerContents.clear();
        this.openedContainerPos = null;
    }

    @EventHandler
    public void onWorldLoad(WorldLoadEvent event) {
        this.containerContents.clear();
        this.openedContainerPos = null;
    }

    @EventHandler
    public void onPacket(EventPacket event) {
        if (event.isSend() && mc.player != null && mc.world != null) {
            if (event.getPacket() instanceof PlayerInteractBlockC2SPacket playerInteractBlockC2SPacket) {
                BlockState blockState = mc.world.getBlockState(playerInteractBlockC2SPacket.getBlockHitResult().getBlockPos());
                if (blockState.getBlock() instanceof BlockWithEntity) {
                    this.openedContainerPos = playerInteractBlockC2SPacket.getBlockHitResult().getBlockPos().toImmutable();
                    this.stopWatchShadow.reset();
                }
            }
        }
    }

    @EventHandler
    public void onTick(EventTick event) {
        if (mc.player != null && mc.world != null) {
            if (mc.currentScreen instanceof GenericContainerScreen genericContainerScreen) {
                if (this.openedContainerPos != null && !this.stopWatchShadow.finished(2000.0)) {
                    if (!this.containerContents.containsKey(this.openedContainerPos)) {
                        Set<Item> items = this.collectItems(genericContainerScreen);
                        if (!items.isEmpty()) {
                            this.containerContents.put(this.openedContainerPos, items);
                            this.trimContainers();
                            this.openedContainerPos = null;
                        }
                    }
                }
            }
        }
    }

    private Set<Item> collectItems(GenericContainerScreen genericContainerScreen) {
        Set<Item> set = new HashSet<>();
        int i = genericContainerScreen.getScreenHandler().getRows() * 9;
        List<Slot> slots = genericContainerScreen.getScreenHandler().slots;

        for (int j = 0; j < i && j < slots.size(); j++) {
            ItemStack stack = slots.get(j).getStack();
            if (!stack.isEmpty()) {
                set.add(stack.getItem());
            }
        }

        return set;
    }

    private void trimContainers() {
        int intValue = this.maxContainers.getValue().intValue();
        if (this.containerContents.size() > intValue) {
            Iterator<BlockPos> iterator = this.containerContents.keySet().iterator();

            while (this.containerContents.size() > intValue && iterator.hasNext()) {
                iterator.next();
                iterator.remove();
            }
        }
    }

    @EventHandler
    public void onRender3D(EventRender3D event) {
        if (mc.player != null && mc.world != null && !this.containerContents.isEmpty()) {
            if (this.showRemembered.getValue() || this.findKey.getValue() != -1) {
                boolean flag = this.findKey.getValue() != -1 && InputUtil.isKeyPressed(mc.getWindow(), this.findKey.getValue());
                Item item = mc.player.getMainHandStack().getItem();
                int color = this.resolveColor();
                int i2 = ColorUtil.replAlpha(color, 70);
                int i3 = ColorUtil.replAlpha(color, 220);
                List<Box> boxs = new ArrayList<>();
                List<Box> boxs2 = new ArrayList<>();

                for (Entry<BlockPos, Set<Item>> entry : this.containerContents.entrySet()) {
                    BlockPos pos = entry.getKey();
                    if (((Set)entry.getValue()).contains(item)) {
                        boxs.add(this.blockBox(pos));
                    } else if (this.showRemembered.getValue()) {
                        boxs2.add(this.blockBox(pos));
                    }
                }

                BoxRenderer.draw(event, this.bufferAllocator, boxs2, i2, false, true, false, 0.35F, 1.2F, 40, 180);
                if (flag) {
                    BoxRenderer.draw(event, this.bufferAllocator, boxs, i4 -> i3, true, true, true, 0.35F, 1.6F, 40, 180, true);
                }
            }
        }
    }

    private int resolveColor() {
        return switch (this.colorMode.getValue()) {
            case "Rainbow" -> ColorUtil.getGlobalRainbow(this.rainbowSpeed.getValue());
            case "Custom" -> this.customColor.getValue();
            default -> ThemeProvider.getVisualColor();
        };
    }

    private Box blockBox(BlockPos pos) {
        return new Box(pos.getX(), pos.getY(), pos.getZ(), pos.getX() + 1, pos.getY() + 1, pos.getZ() + 1);
    }
}
