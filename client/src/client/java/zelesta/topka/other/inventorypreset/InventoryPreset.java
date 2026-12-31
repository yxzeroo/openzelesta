package zelesta.topka.other.inventorypreset;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.PotionContentsComponent;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.Registries;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;

@Environment(EnvType.CLIENT)
public final class InventoryPreset {
    public static final int INVENTORY_SLOTS = 36;
    public static final int ARMOR_SLOTS = 4;
    public static final int OFFHAND_SLOT = 40;
    public static final int SLOT_COUNT = 41;
    private final String name;
    private final long createdAt;
    private final List<Entry> slots;

    public InventoryPreset(String name, long createdAt, List<Entry> entries) {
        this.name = name;
        this.createdAt = createdAt;
        ArrayList<Entry> entries2 = new ArrayList<>(41);

        for (int i = 0; i < 41; i++) {
            Entry entry = i < entries.size() ? entries.get(i) : Entry.EMPTY;
            entries2.add(entry == null ? Entry.EMPTY : entry);
        }

        this.slots = Collections.unmodifiableList(entries2);
    }

    public String name() {
        return this.name;
    }

    public long createdAt() {
        return this.createdAt;
    }

    public List<Entry> slots() {
        return this.slots;
    }

    public Entry slot(int i) {
        return i >= 0 && i < this.slots.size() ? this.slots.get(i) : Entry.EMPTY;
    }

    @Environment(EnvType.CLIENT)
    public record Entry(String itemId, int count, String displayName, String potionSignature, String potionData) {
        public static final Entry EMPTY = new Entry("", 0, "", "", "");
        public static final String LEGACY_NAME_PREFIX = "legacy-name:";

        public Entry(String itemId, int count, String displayName, String potionSignature, String potionData) {
            itemId = itemId == null ? "" : itemId;
            count = Math.max(0, count);
            displayName = displayName == null ? "" : displayName;
            potionSignature = potionSignature == null ? "" : potionSignature;
            potionData = potionData == null ? "" : potionData;
            this.itemId = itemId;
            this.count = count;
            this.displayName = displayName;
            this.potionSignature = potionSignature;
            this.potionData = potionData;
        }

        public static Entry fromStack(ItemStack stack) {
            if (stack != null && !stack.isEmpty()) {
                Identifier identifier = Registries.ITEM.getId(stack.getItem());
                PotionContentsComponent potionContentsComponent = stack.get(DataComponentTypes.POTION_CONTENTS);
                String potionSignature;
                if (potionContentsComponent != null) {
                    potionSignature = "potion:" + potionContentsComponent;
                } else if (identifier.getPath().endsWith("bundle")) {
                    potionSignature = "bundle:" + stack.getComponents();
                } else {
                    potionSignature = "";
                }

                return new Entry(
                    identifier.toString(), stack.getCount(), stack.getName().getString(), potionSignature, encodePotionContents(potionContentsComponent)
                );
            } else {
                return EMPTY;
            }
        }

        private static String encodePotionContents(PotionContentsComponent potionContentsComponent) {
            return potionContentsComponent == null
                ? ""
                : PotionContentsComponent.CODEC.encodeStart(JsonOps.INSTANCE, potionContentsComponent).result().map(JsonElement::toString).orElse("");
        }

        private static PotionContentsComponent decodePotionContents(String text) {
            if (text != null && !text.isBlank()) {
                try {
                    return PotionContentsComponent.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString(text)).result().orElse(null);
                } catch (Exception exception) {
                    return null;
                }
            } else {
                return null;
            }
        }

        public boolean isEmpty() {
            return this.itemId.isBlank() || this.count <= 0;
        }

        public boolean matches(ItemStack stack) {
            if (!this.isEmpty()) {
                return stack != null && !stack.isEmpty() && stack.getCount() >= this.count ? this.sameItem(stack) : false;
            } else {
                return stack == null || stack.isEmpty();
            }
        }

        public boolean sameItem(ItemStack stack) {
            if (!this.isEmpty() && stack != null && !stack.isEmpty()) {
                if (!Registries.ITEM.getId(stack.getItem()).toString().equals(this.itemId)) {
                    return false;
                } else if (this.potionSignature.isBlank()) {
                    return true;
                } else if (this.potionSignature.startsWith(LEGACY_NAME_PREFIX)) {
                    return this.potionSignature.substring(LEGACY_NAME_PREFIX.length()).equals(stack.getName().getString());
                } else if (this.potionSignature.startsWith("bundle:")) {
                    return this.potionSignature.equals("bundle:" + stack.getComponents());
                } else {
                    Object object = stack.get(DataComponentTypes.POTION_CONTENTS);
                    if (object == null) {
                        return false;
                    } else {
                        if (!this.potionSignature.equals(object.toString())) {
                            if (!this.potionSignature.equals("potion:" + object)) {
                                return false;
                            }
                        }

                        return true;
                    }
                }
            } else {
                return false;
            }
        }

        public String matchKey() {
            return this.itemId + "\u0000" + this.potionSignature;
        }

        public static boolean canHavePotionContents(String text) {
            return text.equals("minecraft:potion")
                || text.equals("minecraft:splash_potion")
                || text.equals("minecraft:lingering_potion")
                || text.equals("minecraft:tipped_arrow");
        }

        public ItemStack toStack() {
            if (this.isEmpty()) {
                return ItemStack.EMPTY;
            } else {
                Identifier id = Identifier.tryParse(this.itemId);
                if (id == null) {
                    return ItemStack.EMPTY;
                } else {
                    ItemStack stack = Registries.ITEM
                        .getOptionalValue(id)
                        .map(item -> new ItemStack(item, this.count))
                        .orElse(ItemStack.EMPTY);
                    if (stack.isEmpty()) {
                        return stack;
                    } else {
                        PotionContentsComponent potionContents = decodePotionContents(this.potionData);
                        if (potionContents != null) {
                            stack.set(DataComponentTypes.POTION_CONTENTS, potionContents);
                        }

                        if (!this.displayName.isBlank() && !this.displayName.equals(stack.getName().getString())) {
                            stack.set(DataComponentTypes.CUSTOM_NAME, Text.literal(this.displayName));
                        }

                        return stack;
                    }
                }
            }
        }
    }
}
