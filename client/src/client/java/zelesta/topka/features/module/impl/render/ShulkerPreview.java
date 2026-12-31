package zelesta.topka.features.module.impl.render;

import com.mojang.datafixers.util.Pair;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.block.ShulkerBoxBlock;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.BundleContentsComponent;
import net.minecraft.component.type.ContainerComponent;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.ItemEntity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.data.DataTracker.SerializedEntry;
import net.minecraft.item.BlockItem;
import net.minecraft.item.BundleItem;
import net.minecraft.item.ItemStack;
import net.minecraft.network.packet.Packet;
import net.minecraft.network.packet.s2c.play.EntityEquipmentUpdateS2CPacket;
import net.minecraft.network.packet.s2c.play.EntityTrackerUpdateS2CPacket;
import net.minecraft.screen.slot.Slot;
import net.minecraft.util.collection.DefaultedList;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix3x2fStack;
import zelesta.topka.features.module.api.Category;
import zelesta.topka.features.module.api.Module;
import zelesta.topka.features.module.api.ModuleInfo;
import zelesta.topka.features.module.api.settings.impl.BooleanSetting;
import zelesta.topka.other.manager.event_impl.EventDisplay;
import zelesta.topka.other.manager.event_impl.EventPacket;
import zelesta.topka.other.manager.event_impl.WorldLoadEvent;
import zelesta.topka.other.manager.events.orbit.EventHandler;
import zelesta.topka.other.utils.colors.ColorChoice;
import zelesta.topka.other.utils.colors.ColorUtil;
import zelesta.topka.other.utils.other.Instance;
import zelesta.topka.other.utils.other.ProjectionUtil;

@ModuleInfo(
    name = "Shulker Preview",
    desc = "Container previews",
    category = Category.RENDER
)
@Environment(EnvType.CLIENT)
public class ShulkerPreview extends Module {
    private static final int MAX_SLOTS = 27;
    private static final int SLOT_SIZE = 18;
    private static final int MAX_CACHE_SIZE = 256;
    private static final double MAX_PREVIEW_DISTANCE = 64.0;
    private static final long DROPPED_CACHE_MS = 3000L;
    private static final long HELD_CACHE_MS = 5000L;
    public final BooleanSetting onGround = new BooleanSetting(this, "On ground", true);
    public final BooleanSetting onHover = new BooleanSetting(this, "On hover", true);
    private final ColorChoice colorChoice = new ColorChoice(this, "Border color", "Custom border color", -2542593).defaultTo("Custom");
    private final Map<Integer, CachedContents> droppedContents = new HashMap<>();
    private final Map<Integer, CachedContents> heldContents = new HashMap<>();

    public static ShulkerPreview get() {
        return Instance.get(ShulkerPreview.class);
    }

    @Override
    public void onDisable() {
        super.onDisable();
        this.droppedContents.clear();
        this.heldContents.clear();
    }

    @EventHandler
    public void onWorldLoad(WorldLoadEvent event) {
        this.droppedContents.clear();
        this.heldContents.clear();
    }

    @EventHandler
    public void onPacket(EventPacket event) {
        if (!event.isSend() && mc.player != null) {
            Packet<?> packet = event.getPacket();
            if (packet instanceof EntityTrackerUpdateS2CPacket entityTrackerUpdateS2CPacket) {
                for (SerializedEntry trackedValue : entityTrackerUpdateS2CPacket.trackedValues()) {
                    if (trackedValue.value() instanceof ItemStack stack && this.isContainerItem(stack)) {
                        List<ItemStack> stacks = this.readContents(stack);
                        if (!stacks.isEmpty()) {
                            if (this.droppedContents.size() >= 256) {
                                this.droppedContents.clear();
                            }

                            this.droppedContents.put(entityTrackerUpdateS2CPacket.id(), new CachedContents(stacks, System.currentTimeMillis()));
                        }
                    }
                }
            } else if (packet instanceof EntityEquipmentUpdateS2CPacket entityEquipmentUpdateS2CPacket) {
                for (Pair<EquipmentSlot, ItemStack> pair : entityEquipmentUpdateS2CPacket.getEquipmentList()) {
                    if (pair.getFirst() == EquipmentSlot.MAINHAND || pair.getFirst() == EquipmentSlot.OFFHAND) {
                        int i = entityEquipmentUpdateS2CPacket.getEntityId() * 2 + (pair.getFirst() == EquipmentSlot.OFFHAND ? 1 : 0);
                        if (this.isContainerItem(pair.getSecond())) {
                            List<ItemStack> contents = this.readContents(pair.getSecond());
                            if (!contents.isEmpty()) {
                                if (this.heldContents.size() >= 256) {
                                    this.heldContents.clear();
                                }

                                this.heldContents.put(i, new CachedContents(contents, System.currentTimeMillis()));
                            }
                        } else {
                            this.heldContents.remove(i);
                        }
                    }
                }
            }
        }
    }

    @EventHandler
    public void onDisplay(EventDisplay event) {
        if (this.onGround.getValue() && mc.player != null && mc.world != null && mc.currentScreen == null) {
            long currentTimeMillis = System.currentTimeMillis();
            this.droppedContents.values().removeIf(data -> currentTimeMillis - data.time() > 3000L);

            for (Entity entity : mc.world.getEntities()) {
                if (entity instanceof ItemEntity entity2 && entity2.isAlive()) {
                    ItemStack stack = entity2.getStack();
                    if (this.isContainerItem(stack)) {
                        double distanceTo = mc.player.distanceTo(entity2);
                        if (!(distanceTo > 64.0)) {
                            List<ItemStack> contents = this.resolveContents(stack, entity2, distanceTo);
                            if (!contents.isEmpty()) {
                                Vec3d worldSpaceToScreenSpace = ProjectionUtil.worldSpaceToScreenSpace(
                                    entity2.getEntityPos().add(0.0, entity2.getHeight() + 0.25, 0.0)
                                );
                                if (!(worldSpaceToScreenSpace.z <= 0.0) && !(worldSpaceToScreenSpace.z >= 1.0)) {
                                    float f = Math.max(0.5F, 1.1F - (float)distanceTo * 0.006F);
                                    this.drawPreview(event.getDrawContext(), (float)worldSpaceToScreenSpace.x, (float)worldSpaceToScreenSpace.y, f, contents);
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    public void renderHover(DrawContext context, Slot slot, int i, int i2) {
        if (this.isEnabled() && this.onHover.getValue() && mc.player != null && slot != null && slot.hasStack()) {
            ItemStack stack = slot.getStack();
            if (this.isContainerItem(stack)) {
                List<ItemStack> stacks = this.readContents(stack);
                if (!stacks.isEmpty()) {
                    this.drawPreview(context, i, i2 - 6.0F, 0.75F, stacks);
                }
            }
        }
    }

    private List<ItemStack> resolveContents(ItemStack stack, Entity entity, double d) {
        List<ItemStack> stacks = this.readContents(stack);
        if (!stacks.isEmpty()) {
            return stacks;
        } else {
            CachedContents data = this.droppedContents.get(entity.getId());
            if (data != null && System.currentTimeMillis() - data.time() <= 3000L) {
                return data.stacks();
            } else {
                CachedContents nearestHeldContents = this.nearestHeldContents(entity);
                return nearestHeldContents != null ? nearestHeldContents.stacks() : List.of();
            }
        }
    }

    private CachedContents nearestHeldContents(Entity entity) {
        long currentTimeMillis = System.currentTimeMillis();
        this.heldContents.values().removeIf(data -> currentTimeMillis - data.time() > HELD_CACHE_MS);
        if (!this.heldContents.isEmpty() && mc.world != null) {
            CachedContents data2 = null;
            double d = 64.0;

            for (Entry<Integer, CachedContents> entry : this.heldContents.entrySet()) {
                Entity entityById = mc.world.getEntityById(entry.getKey() / 2);
                if (entityById instanceof LivingEntity) {
                    double distanceTo = entityById.distanceTo(entity);
                    if (distanceTo < d) {
                        d = distanceTo;
                        data2 = entry.getValue();
                    }
                }
            }

            return data2;
        } else {
            return null;
        }
    }

    private boolean isContainerItem(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return false;
        } else {
            return stack.getItem() instanceof BundleItem
                ? true
                : stack.getItem() instanceof BlockItem blockItem && blockItem.getBlock() instanceof ShulkerBoxBlock;
        }
    }

    private List<ItemStack> readContents(ItemStack stack) {
        List<ItemStack> stacks = new ArrayList<>();
        ContainerComponent containerComponent = stack.get(DataComponentTypes.CONTAINER);
        if (containerComponent != null) {
            DefaultedList<ItemStack> stacks2 = DefaultedList.ofSize(27, ItemStack.EMPTY);
            containerComponent.copyTo(stacks2);

            for (ItemStack stack2 : stacks2) {
                if (!stack2.isEmpty()) {
                    stacks.add(stack2);
                }
            }

            return stacks;
        } else {
            BundleContentsComponent bundleContentsComponent = stack.get(DataComponentTypes.BUNDLE_CONTENTS);
            if (bundleContentsComponent != null) {
                bundleContentsComponent.iterateCopy().forEach(stacks::add);
            }

            return stacks;
        }
    }

    private void drawPreview(DrawContext context, float f, float f2, float f3, List<ItemStack> stacks) {
        int i = Math.min(stacks.size(), 27);
        int i2 = Math.max(2, (int)Math.ceil(Math.sqrt(i + 1.0)));
        int i3 = (int)Math.ceil((double)i / i2);
        int i4 = i2 * 18 + 8;
        int i5 = i3 * 18 + 8;
        int color = this.colorChoice.get();
        int color2 = ColorUtil.getColor(0, 0, 0, 190);
        int color3 = ColorUtil.getColor(255, 255, 255, 40);
        TextRenderer textRenderer = mc.textRenderer;
        Matrix3x2fStack matrices = context.getMatrices();
        matrices.pushMatrix();
        matrices.translate(f, f2);
        matrices.scale(f3, f3);
        context.fill(-i4 / 2 - 1, -i5 - 1, i4 / 2 + 1, 1, color);
        context.fill(-i4 / 2, -i5, i4 / 2, 0, color2);

        for (int j = 0; j < i; j++) {
            int x1 = -i4 / 2 + 4 + j % i2 * 18;
            int y1 = -i5 + 4 + j / i2 * 18;
            context.fill(x1, y1, x1 + 18, y1 + 18, color3);
            context.drawItem(stacks.get(j), x1 + 1, y1 + 1);
            context.drawStackOverlay(textRenderer, stacks.get(j), x1 + 1, y1 + 1);
        }

        matrices.popMatrix();
    }

    @Environment(EnvType.CLIENT)
    private record CachedContents(List<ItemStack> stacks, long time) {
    }
}
