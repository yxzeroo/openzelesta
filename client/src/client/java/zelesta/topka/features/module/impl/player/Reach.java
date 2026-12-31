package zelesta.topka.features.module.impl.player;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.entity.attribute.EntityAttributeInstance;
import net.minecraft.entity.attribute.EntityAttributeModifier;
import net.minecraft.entity.attribute.EntityAttributeModifier.Operation;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.util.Identifier;
import zelesta.topka.features.module.api.Category;
import zelesta.topka.features.module.api.Module;
import zelesta.topka.features.module.api.ModuleInfo;
import zelesta.topka.features.module.api.settings.impl.SliderSetting;
import zelesta.topka.other.manager.event_impl.EventUpdate;
import zelesta.topka.other.manager.events.orbit.EventHandler;
import zelesta.topka.other.utils.other.Instance;

@ModuleInfo(
    name = "Reach",
    desc = "Extended reach range",
    category = Category.PLAYER
)
@Environment(EnvType.CLIENT)
public class Reach extends Module {
    private static final Identifier BLOCK_REACH_ID = Identifier.of("zelesta", "reach_block");
    private static final Identifier ENTITY_REACH_ID = Identifier.of("zelesta", "reach_entity");
    private final SliderSetting blockReach = new SliderSetting(this, "Block reach", 4.5F, 4.5F, 8.0F, 0.05F);
    private final SliderSetting entityReach = new SliderSetting(this, "Entity reach", 3.0F, 3.0F, 6.0F, 0.05F);

    public static Reach get() {
        return Instance.get(Reach.class);
    }

    @Override
    public void onDisable() {
        super.onDisable();
        if (mc.player != null) {
            this.removeModifier(mc.player.getAttributeInstance(EntityAttributes.BLOCK_INTERACTION_RANGE), BLOCK_REACH_ID);
            this.removeModifier(mc.player.getAttributeInstance(EntityAttributes.ENTITY_INTERACTION_RANGE), ENTITY_REACH_ID);
        }
    }

    @EventHandler
    public void onUpdate(EventUpdate event) {
        if (mc.player != null) {
            float f = Math.max(0.0F, this.blockReach.getValue() - 4.5F);
            float f2 = Math.max(0.0F, this.entityReach.getValue() - 3.0F);
            this.applyModifier(mc.player.getAttributeInstance(EntityAttributes.BLOCK_INTERACTION_RANGE), BLOCK_REACH_ID, f);
            this.applyModifier(mc.player.getAttributeInstance(EntityAttributes.ENTITY_INTERACTION_RANGE), ENTITY_REACH_ID, f2);
        }
    }

    private void applyModifier(EntityAttributeInstance entityAttributeInstance, Identifier id, float value) {
        if (entityAttributeInstance != null) {
            entityAttributeInstance.removeModifier(id);
            if (value > 0.0F) {
                entityAttributeInstance.addTemporaryModifier(new EntityAttributeModifier(id, value, Operation.ADD_VALUE));
            }
        }
    }

    private void removeModifier(EntityAttributeInstance entityAttributeInstance, Identifier id) {
        if (entityAttributeInstance != null) {
            entityAttributeInstance.removeModifier(id);
        }
    }
}
