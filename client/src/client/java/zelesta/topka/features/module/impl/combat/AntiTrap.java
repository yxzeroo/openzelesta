package zelesta.topka.features.module.impl.combat;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.passive.AbstractHorseEntity;
import net.minecraft.entity.vehicle.AbstractBoatEntity;
import net.minecraft.entity.vehicle.AbstractMinecartEntity;
import zelesta.topka.features.module.api.Category;
import zelesta.topka.features.module.api.Module;
import zelesta.topka.features.module.api.ModuleInfo;
import zelesta.topka.features.module.api.settings.impl.BooleanSetting;
import zelesta.topka.other.utils.other.Instance;

@ModuleInfo(
    name = "AntiTrap",
    desc = "Hides trap entities",
    category = Category.COMBAT
)
@Environment(EnvType.CLIENT)
public class AntiTrap extends Module {
    public final BooleanSetting armorStands = new BooleanSetting(this, "Armor stands", true);
    public final BooleanSetting paintings = new BooleanSetting(this, "Paintings", true);
    public final BooleanSetting itemFrames = new BooleanSetting(this, "Item frames", true);
    public final BooleanSetting minecarts = new BooleanSetting(this, "Minecarts", true);
    public final BooleanSetting fallingBlocks = new BooleanSetting(this, "Falling blocks", true);
    public final BooleanSetting villagers = new BooleanSetting(this, "Villagers", false);
    public final BooleanSetting horses = new BooleanSetting(this, "Horses", false);
    public final BooleanSetting boats = new BooleanSetting(this, "Boats", false);
    public final BooleanSetting crystals = new BooleanSetting(this, "End crystals", false);

    public static AntiTrap get() {
        return Instance.get(AntiTrap.class);
    }

    public static boolean shouldIgnore(Entity entity) {
        if (entity == null) {
            return false;
        } else {
            AntiTrap antiTrap = get();
            return antiTrap != null && antiTrap.isEnabled() ? antiTrap.isIgnoredEntity(entity) : false;
        }
    }

    public static boolean shouldIgnore(EntityType<?> entityType) {
        if (entityType == null) {
            return false;
        } else {
            AntiTrap antiTrap = get();
            return antiTrap != null && antiTrap.isEnabled() ? antiTrap.isIgnoredType(entityType) : false;
        }
    }

    public boolean isIgnoredEntity(Entity entity) {
        return entity == null ? false : this.isIgnoredType(entity.getType());
    }

    public boolean isIgnoredType(EntityType<?> entityType) {
        if (entityType == EntityType.ARMOR_STAND) {
            return this.armorStands.getValue();
        } else if (entityType == EntityType.ITEM_FRAME || entityType == EntityType.GLOW_ITEM_FRAME) {
            return this.itemFrames.getValue();
        } else if (entityType == EntityType.PAINTING) {
            return this.paintings.getValue();
        } else if (entityType == EntityType.FALLING_BLOCK) {
            return this.fallingBlocks.getValue();
        } else if (entityType == EntityType.VILLAGER) {
            return this.villagers.getValue();
        } else if (entityType == EntityType.END_CRYSTAL) {
            return this.crystals.getValue();
        } else {
            Class<? extends Entity> baseClass = entityType.getBaseClass();
            if (baseClass != null) {
                if (this.boats.getValue() && AbstractBoatEntity.class.isAssignableFrom(baseClass)) {
                    return true;
                }

                if (this.minecarts.getValue() && AbstractMinecartEntity.class.isAssignableFrom(baseClass)) {
                    return true;
                }

                if (this.horses.getValue() && AbstractHorseEntity.class.isAssignableFrom(baseClass)) {
                    return true;
                }
            }

            return false;
        }
    }
}
