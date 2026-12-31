package zelesta.topka.features.module.impl.player.basefinder;

import java.util.Set;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;

@Environment(EnvType.CLIENT)
public enum BaseKind {
    NOTHING,
    STORAGE,
    OWN_STORAGE,
    SPAWNER,
    TRANSFER,
    AUTOMATION,
    SOIL,
    MACHINE,
    FARM,
    BUILT,
    WEB,
    RAIL,
    TIMBER,
    TORCH,
    MOSSY,
    COBBLE,
    COPPER,
    TUFF,
    SCULK,
    CITY,
    STRONGHOLD,
    WORN,
    GEODE,
    PORTAL,
    DOUBT;

    private static final Set<String> MACHINE_IDS = Set.of(
        "furnace",
        "blast_furnace",
        "smoker",
        "brewing_stand",
        "enchanting_table",
        "smithing_table",
        "grindstone",
        "stonecutter",
        "loom",
        "cartography_table",
        "fletching_table",
        "composter",
        "beacon",
        "respawn_anchor",
        "lodestone",
        "jukebox",
        "note_block",
        "ender_chest",
        "comparator",
        "repeater",
        "daylight_detector",
        "conduit",
        "target",
        "redstone_block",
        "slime_block",
        "honey_block",
        "bookshelf",
        "crafting_table",
        "scaffolding",
        "item_frame",
        "armor_stand",
        "redstone_lamp",
        "beehive"
    );
    private static final Set<String> FARM_IDS = Set.of(
        "kelp",
        "kelp_plant",
        "wheat",
        "carrots",
        "potatoes",
        "beetroots",
        "melon_stem",
        "pumpkin_stem",
        "attached_melon_stem",
        "attached_pumpkin_stem",
        "torchflower_crop",
        "pitcher_crop",
        "nether_wart",
        "sugar_cane",
        "bamboo",
        "melon",
        "pumpkin",
        "cactus",
        "cocoa",
        "sweet_berry_bush",
        "hay_block",
        "dried_kelp_block"
    );

    public static BaseKind of(String text) {
        if (text.equals("air")
            || text.equals("cave_air")
            || text.equals("deepslate")
            || text.equals("stone")
            || text.equals("tuff")
            || text.endsWith("_ore")) {
            return NOTHING;
        } else if (text.endsWith("shulker_box") || text.equals("trapped_chest") || text.endsWith("copper_chest")) {
            return OWN_STORAGE;
        } else if (text.equals("chest") || text.equals("barrel")) {
            return STORAGE;
        } else if (text.equals("hopper") || text.equals("dispenser") || text.equals("dropper")) {
            return TRANSFER;
        } else if (text.equals("observer") || text.equals("piston") || text.equals("sticky_piston") || text.equals("crafter")) {
            return AUTOMATION;
        } else if (text.equals("farmland")) {
            return SOIL;
        } else if (text.equals("spawner")) {
            return SPAWNER;
        } else if (MACHINE_IDS.contains(text) || text.endsWith("anvil")) {
            return MACHINE;
        } else if (FARM_IDS.contains(text)) {
            return FARM;
        } else {
            switch (text) {
                case "wall_torch", "iron_chain", "lantern", "chain", "torch" -> {
                    return TORCH;
                }
                case "magma_block", "crying_obsidian", "netherrack" -> {
                    return PORTAL;
                }
                case "soul_fire", "soul_sand", "reinforced_deepslate", "soul_lantern", "blue_ice", "packed_ice" -> {
                    return CITY;
                }
                case "end_portal_frame", "iron_bars" -> {
                    return STRONGHOLD;
                }
                case "smooth_basalt", "budding_amethyst", "amethyst_cluster", "calcite", "amethyst_block" -> {
                    return GEODE;
                }
                case "mossy_cobblestone" -> {
                    return MOSSY;
                }
                case "cobweb" -> {
                    return WEB;
                }
                case "decorated_pot", "trial_spawner", "vault", "oxidized_copper_grate" -> {
                    return COPPER;
                }
                case "powered_rail", "activator_rail", "rail", "detector_rail" -> {
                    return RAIL;
                }
                case "cobblestone" -> {
                    return COBBLE;
                }
            }

            if (text.startsWith("sculk")) {
                return SCULK;
            } else if (text.startsWith("waxed_")) {
                return COPPER;
            } else if (text.contains("tuff_brick") || text.startsWith("polished_tuff") || text.startsWith("chiseled_tuff")) {
                return TUFF;
            } else if (text.startsWith("deepslate_brick")
                || text.startsWith("deepslate_tile")
                || text.startsWith("polished_deepslate")
                || text.startsWith("chiseled_deepslate")
                || text.startsWith("cracked_deepslate")
                || text.startsWith("cobbled_deepslate")) {
                return CITY;
            } else if (text.contains("stone_brick")) {
                return !text.startsWith("mossy") && !text.startsWith("cracked") && !text.startsWith("infested") ? STRONGHOLD : WORN;
            } else if (!text.startsWith("oak_") && !text.startsWith("dark_oak_")) {
                return isBuildingBlock(text) ? BUILT : NOTHING;
            } else if (!text.endsWith("planks")
                && !text.endsWith("fence")
                && !text.endsWith("log")
                && !text.endsWith("slab")
                && !text.endsWith("stairs")) {
                return !text.endsWith("leaves") && !text.endsWith("sapling") ? BUILT : NOTHING;
            } else {
                return TIMBER;
            }
        }
    }

    private static boolean isBuildingBlock(String text) {
        return text.endsWith("_planks")
            || text.endsWith("_wool")
            || text.endsWith("_carpet") && !text.endsWith("moss_carpet")
            || text.endsWith("glass")
            || text.endsWith("glass_pane")
            || text.endsWith("_bed")
            || text.endsWith("concrete")
            || text.endsWith("_powder") && text.contains("concrete")
            || text.endsWith("glazed_terracotta")
            || text.contains("quartz") && !text.contains("ore")
            || text.endsWith("_bricks")
            || text.equals("bricks")
            || text.endsWith("_stairs")
            || text.endsWith("_slab")
            || text.endsWith("_wall")
            || text.endsWith("_door")
            || text.endsWith("trapdoor")
            || text.endsWith("_fence")
            || text.endsWith("fence_gate")
            || text.equals("ladder")
            || text.endsWith("_sign")
            || text.endsWith("_banner")
            || text.endsWith("_button")
            || text.endsWith("pressure_plate")
            || text.equals("lever")
            || text.startsWith("redstone_") && !text.endsWith("ore")
            || text.equals("sea_lantern")
            || text.equals("glowstone")
            || text.equals("shroomlight")
            || text.endsWith("froglight")
            || text.endsWith("candle")
            || text.endsWith("_head")
            || text.endsWith("_skull")
            || text.startsWith("smooth_stone")
            || text.startsWith("polished_")
            || text.endsWith("end_rod")
            || text.equals("campfire")
            || text.equals("soul_campfire")
            || text.endsWith("_shelf")
            || text.equals("iron_block")
            || text.equals("gold_block")
            || text.equals("diamond_block")
            || text.equals("emerald_block")
            || text.equals("netherite_block")
            || text.endsWith("_log")
            || text.endsWith("_wood");
    }

    public static boolean keep(BaseKind baseKind, String text) {
        return baseKind == STORAGE
            || baseKind == OWN_STORAGE
            || baseKind == TRANSFER
            || text.equals("ender_chest")
            || baseKind == SPAWNER
            || text.equals("beacon")
            || text.equals("enchanting_table")
            || text.endsWith("anvil")
            || text.equals("trial_spawner")
            || text.equals("vault")
            || text.equals("respawn_anchor")
            || text.equals("tnt");
    }
}
