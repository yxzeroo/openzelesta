package zelesta.topka.features.module.api.settings.impl;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Supplier;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.item.BlockItem;
import net.minecraft.item.Item;
import net.minecraft.item.ItemConvertible;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.Registries;
import net.minecraft.util.Identifier;
import zelesta.topka.features.module.api.Module;
import zelesta.topka.features.module.api.settings.Setting;
import zelesta.topka.other.utils.animation.satoshi.Animation;
import zelesta.topka.other.utils.animation.satoshi.EaseAnimation;

@Environment(EnvType.CLIENT)
public class ItemListSetting extends Setting<List<String>> implements ListEditor {
    public String input = "";
    public boolean pickerOpen = false;
    public final Animation pickerAnim = new EaseAnimation(220, 1.0);
    private static List<String> allIds;
    private static String[] searchKeys;
    private static final Map<String, String> NAME_CACHE = new HashMap<>();
    private static final Map<String, Integer> COLOR_CACHE = new HashMap<>();

    public ItemListSetting(Module module, String name) {
        super(module, name, new ArrayList<>());
    }

    @Override
    public List<String> getIds() {
        return this.getValue();
    }

    @Override
    public boolean addId(String text) {
        String normalize2 = normalize(text);
        if (normalize2 != null && !this.getValue().contains(normalize2)) {
            this.getValue().add(normalize2);
            return true;
        } else {
            return false;
        }
    }

    @Override
    public boolean addCurrentInput() {
        if (this.addId(this.input)) {
            this.input = "";
            return true;
        } else {
            return false;
        }
    }

    @Override
    public void remove(String text) {
        this.getValue().remove(text);
    }

    @Override
    public boolean containsId(String text) {
        String normalize2 = normalize(text);
        return normalize2 != null && this.getValue().contains(normalize2);
    }

    @Override
    public boolean toggle(String text) {
        String normalize2 = normalize(text);
        if (normalize2 == null) {
            return false;
        } else if (this.getValue().contains(normalize2)) {
            this.getValue().remove(normalize2);
            return false;
        } else {
            this.getValue().add(normalize2);
            return true;
        }
    }

    public Set<Item> resolveItems() {
        Set<Item> set = new HashSet<>();

        for (String id : this.getValue()) {
            Identifier tryParse = Identifier.tryParse(id);
            if (tryParse != null) {
                Registries.ITEM.getOptionalValue(tryParse).ifPresent(set::add);
            }
        }

        return set;
    }

    public static String normalize(String text) {
        if (text == null) {
            return null;
        } else {
            String toLowerCase = text.trim().toLowerCase();
            if (toLowerCase.isEmpty()) {
                return null;
            } else {
                if (!toLowerCase.contains(":")) {
                    toLowerCase = "minecraft:" + toLowerCase;
                }

                Identifier id = Identifier.tryParse(toLowerCase);
                return id != null && Registries.ITEM.containsId(id) ? toLowerCase : null;
            }
        }
    }

    public static String shortName(String text) {
        int i = text.indexOf(58);
        return i >= 0 ? text.substring(i + 1) : text;
    }

    private static void loadItems() {
        List<String> allIds2 = new ArrayList<>();

        try {
            for (Identifier identifier : Registries.ITEM.getIds()) {
                allIds2.add(identifier.toString());
            }
        } catch (Exception ignored) {
        }

        allIds2.sort(String::compareTo);
        String[] textArray = new String[allIds2.size()];

        for (int i = 0; i < allIds2.size(); i++) {
            String text = allIds2.get(i);

            String displayName;
            try {
                displayName = lookupDisplayName(text);
            } catch (Exception exception) {
                displayName = shortName(text);
            }

            int i2;
            try {
                i2 = mapColor(text);
            } catch (Exception exception2) {
                i2 = -7631989;
            }

            NAME_CACHE.put(text, displayName);
            COLOR_CACHE.put(text, i2);
            textArray[i] = (shortName(text) + " " + displayName + " " + text).toLowerCase();
        }

        searchKeys = textArray;
        allIds = allIds2;
    }

    public static List<String> allIds() {
        if (allIds == null) {
            loadItems();
        }

        return allIds;
    }

    @Override
    public List<String> search(String text) {
        if (allIds == null) {
            loadItems();
        }

        String text2 = text == null ? "" : text.trim().toLowerCase();
        if (text2.isEmpty()) {
            return allIds;
        } else {
            List<String> texts = new ArrayList<>();

            for (int i = 0; i < allIds.size(); i++) {
                if (searchKeys[i].contains(text2)) {
                    texts.add(allIds.get(i));
                }
            }

            return texts;
        }
    }

    @Override
    public String displayName(String text) {
        return NAME_CACHE.computeIfAbsent(text, ItemListSetting::lookupDisplayName);
    }

    @Override
    public int swatchColor(String text) {
        return COLOR_CACHE.computeIfAbsent(text, ItemListSetting::mapColor);
    }

    private static String lookupDisplayName(String id) {
        Identifier tryParse = Identifier.tryParse(id);
        if (tryParse != null) {
            Optional<Item> optionalValue = Registries.ITEM.getOptionalValue(tryParse);
            if (optionalValue.isPresent()) {
                return new ItemStack((ItemConvertible)optionalValue.get()).getName().getString();
            }
        }

        return shortName(id);
    }

    private static int mapColor(String id) {
        Identifier tryParse = Identifier.tryParse(id);
        if (tryParse != null) {
            Optional<Item> optionalValue = Registries.ITEM.getOptionalValue(tryParse);
            if (optionalValue.isPresent() && optionalValue.get() instanceof BlockItem blockItem) {
                int color = blockItem.getBlock().getDefaultMapColor().color;
                if (color != 0) {
                    return 0xFF000000 | color & 16777215;
                }
            }
        }

        return -7631989;
    }

    public ItemListSetting setVisible(Supplier<Boolean> visible) {
        return (ItemListSetting)super.setVisible(visible);
    }

    @Override
    public String getInput() {
        return this.input;
    }

    @Override
    public void setInput(String input) {
        this.input = input == null ? "" : input;
    }

    @Override
    public boolean isPickerOpen() {
        return this.pickerOpen;
    }

    @Override
    public void setPickerOpen(boolean pickerOpen) {
        this.pickerOpen = pickerOpen;
    }

    @Override
    public Animation getPickerAnim() {
        return this.pickerAnim;
    }
}
