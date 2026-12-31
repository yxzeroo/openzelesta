package zelesta.topka.features.module.impl.render;

import java.util.List;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.CustomModelDataComponent;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.util.HeldItemContext;
import zelesta.topka.features.cosmetic.melee.MeleeRenderer;
import zelesta.topka.features.module.api.Category;
import zelesta.topka.features.module.api.Module;
import zelesta.topka.features.module.api.ModuleInfo;
import zelesta.topka.features.module.api.settings.impl.BooleanSetting;
import zelesta.topka.features.module.api.settings.impl.ModeSetting;
import zelesta.topka.other.utils.other.Instance;

@ModuleInfo(
    name = "Custom Swords",
    desc = "Custom 3D sword models",
    category = Category.RENDER
)
@Environment(EnvType.CLIENT)
public class CustomSwords extends Module {
    private static CustomSwords customSwords;
    public final BooleanSetting selfOnly = new BooleanSetting(this, "Self Only", true);
    public final ModeSetting weapon = new ModeSetting(
        this,
        "Weapon",
        "Abominable Blade",
        "Abominable Great Saber",
        "Abominable Scythe",
        "Acidic Cleaver",
        "Amethyst Shuriken",
        "Ancient Royal Great Sword",
        "Aquatic Sacred Blade",
        "Arcanethyst",
        "Ashura's Blade",
        "Awakened Lichblade",
        "Blood Edge",
        "Bloody Death",
        "Bramblethorn",
        "Brimstone Claymore",
        "Carian Knight's Sword",
        "Chrono Blade",
        "Corrupted Mythic Blade",
        "Creation Splitter",
        "Crescent Rose",
        "Cyber Katana",
        "Cyber Mantis Blade",
        "Cyber Sword",
        "Cybernetic Chainsaw Blade",
        "Cybernetic Katana",
        "Cybernetic Knife",
        "Dainsleif",
        "Dark Blade",
        "Dark Cleaver",
        "Death Knight's Dagger",
        "Death Knight's Sword",
        "Demigod's Unholy Blade",
        "Demigod's Unholy Halberd",
        "Demon Lord's Great Axe",
        "Demon Lord's Sword",
        "Demonic Blade",
        "Demonic Cleaver",
        "Divine Axe Rhitta",
        "Divine Justice",
        "Divine Punisher",
        "Divine Reaper",
        "Dragon Slaying blade",
        "Edge Of The Astral Plane",
        "Emberblade",
        "Enigma",
        "Epic Sword",
        "Estoc",
        "Fallen God's Spear",
        "Fallen God's Sword",
        "Floral Longsword",
        "Floral Sabre",
        "Forest Guardian's Glaive",
        "Frost Axe",
        "Frost Blade",
        "Frost Scythe",
        "Hearthflame",
        "Hero Sword",
        "Holy Moonlight Sword",
        "Hornet's Needle",
        "Icewhisper",
        "Jade Halberd",
        "Katana",
        "Legendary Sword",
        "Longsword",
        "Magi Scythe",
        "Masamune",
        "Mjolnir",
        "Molten Blade",
        "Molten Sword",
        "Muramasa",
        "Mystical Spellblade",
        "Mythic Blade",
        "Ocean's Rage",
        "Partisan",
        "Pharaoh's Treasure",
        "Pheonix Grace",
        "Plague Longsword",
        "Power Fuse Hammer",
        "Power Fuse Sword",
        "Requiem of the Ninth Abyss",
        "Ribbon Cleaver",
        "Righteous Relic",
        "Rivers Of Blood",
        "Royal Chakram",
        "Royal Rapier",
        "Sabre",
        "Scissor Blade",
        "Sculk Cleaver",
        "Sculk Scythe",
        "Sculk Sword",
        "Sentinel's Will",
        "Silverine Blade",
        "Soul Claws",
        "Soul Collector",
        "Soul Devourer",
        "Soul Edge",
        "Soul Harvester",
        "Soul Stealer",
        "Soulrender",
        "Star's Edge",
        "Steel Sword",
        "Stop Sign",
        "Storm Bringer",
        "Storm's Edge",
        "Sunbreak",
        "Tengen's Blade",
        "Terra Blade",
        "Thousand Demon Daggers",
        "Thunder Bringer",
        "Thunderbrand",
        "True Excalibur",
        "Vampiric Needle",
        "Wakizashi",
        "Watcher Claymore",
        "Watching Warglaive",
        "Waxweaver",
        "Whisperwind",
        "Wickpiercer",
        "Wraith Scythe",
        "Yoru"
    );

    public CustomSwords() {
        customSwords = this;
    }

    public static CustomSwords get() {
        if (customSwords == null) {
            customSwords = Instance.get(CustomSwords.class);
        }

        return customSwords;
    }

    public static ItemStack remap(ItemStack stack, HeldItemContext heldItemContext) {
        CustomSwords customSwords2 = customSwords;
        if (customSwords2 == null || !customSwords2.isEnabled()) {
            return stack;
        } else if (stack == null || stack.isEmpty()) {
            return stack;
        } else if (stack.contains(DataComponentTypes.CUSTOM_MODEL_DATA)) {
            return stack;
        } else if (MeleeRenderer.active()) {
            return stack;
        } else if (stack.getItem() != Items.WOODEN_SWORD
            && stack.getItem() != Items.STONE_SWORD
            && stack.getItem() != Items.IRON_SWORD
            && stack.getItem() != Items.GOLDEN_SWORD
            && stack.getItem() != Items.DIAMOND_SWORD
            && stack.getItem() != Items.NETHERITE_SWORD) {
            return stack;
        } else if (!customSwords2.selfOnly.getValue() || heldItemContext != null && heldItemContext.getEntity() == mc.player) {
            ItemStack stack2 = stack.copy();
            stack2.set(
                DataComponentTypes.CUSTOM_MODEL_DATA,
                new CustomModelDataComponent(List.of(), List.of(), List.of(customSwords2.weapon.getValue()), List.of())
            );
            return stack2;
        } else {
            return stack;
        }
    }
}
