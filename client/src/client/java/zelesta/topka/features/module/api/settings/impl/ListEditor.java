package zelesta.topka.features.module.api.settings.impl;

import java.util.List;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.Registries;
import net.minecraft.util.Identifier;
import zelesta.topka.other.utils.animation.satoshi.Animation;

@Environment(EnvType.CLIENT)
public interface ListEditor {
    List<String> getIds();

    String getInput();

    void setInput(String input);

    boolean addId(String text);

    boolean addCurrentInput();

    void remove(String text);

    boolean isPickerOpen();

    void setPickerOpen(boolean pickerOpen);

    Animation getPickerAnim();

    List<String> search(String text);

    String displayName(String text);

    int swatchColor(String text);

    default ItemStack stackFor(String id) {
        Identifier identifier = Identifier.tryParse(id);
        return identifier == null ? ItemStack.EMPTY : new ItemStack(Registries.ITEM.get(identifier));
    }

    default boolean containsId(String text) {
        return this.getIds().contains(text);
    }

    default boolean toggle(String text) {
        if (this.containsId(text)) {
            this.remove(text);
            return false;
        } else {
            this.addId(text);
            return true;
        }
    }
}
