package zelesta.topka.other.screen.clickgui;

import java.util.List;
import java.util.Locale;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import zelesta.topka.features.module.api.Category;
import zelesta.topka.features.module.api.Module;

@Environment(EnvType.CLIENT)
final class ModuleGroups {
    private ModuleGroups() {
    }

    static String categoryIcon(Category category) {
        return switch (category) {
            case COMBAT -> "A";
            case MOVEMENT -> "B";
            case PLAYER -> "C";
            case RENDER -> "D";
            case OTHER -> "E";
        };
    }

    static List<String> order(Category category) {
        return switch (category) {
            case COMBAT -> List.of("Melee", "Equipment", "Crystals", "Traps", "Projectiles", "Movement", "Utility");
            case MOVEMENT -> List.of("Ground", "Flight", "Jumps", "Terrain", "Utility");
            case PLAYER -> List.of("Inventory", "Blocks", "Session", "Controls", "Automation");
            case RENDER -> List.of("ESP", "World", "Effects", "View", "Markers", "Lighting", "Motion", "Interface", "Models", "Other");
            case OTHER -> List.of("Items", "World", "Social", "Server", "Utility");
        };
    }

    static String group(Module module) {
        String name = module.getName().toLowerCase(Locale.ROOT);

        return switch (module.getCategory()) {
            case COMBAT -> switch (name) {
                case "targetpearl", "arrowcart", "clickpearl", "bowspam", "bowaimbot", "autocart" -> "Projectiles";
                case "trapescaper", "autoweb", "antitrap", "autodripstone", "autotrap" -> "Traps";
                case "attackaura", "hitboxes", "shielddesync", "shieldbreaker", "maceaura", "maceexploit", "aimassist", "hitboxexpander", "criticals", "backtrack", "triggerbot" -> "Melee";
                case "elytratarget", "sprintreset", "targetstrafe", "maceelytratarget", "velocity" -> "Movement";
                case "anchormacro", "antianchor", "crystalaura", "antibed", "autoanchor", "crystalmacro" -> "Crystals";
                case "attributeswap", "noslotchange", "autoexp", "autogapple", "autosoup", "autoswap", "autototem" -> "Equipment";
                default -> "Utility";
            };
            case MOVEMENT -> switch (name) {
                case "longjump", "antilevitation", "highjump", "nofall", "airjump", "antivoid", "windhop", "autojump", "edgejump" -> "Jumps";
                case "tridentfly", "flight", "boatfly", "superfirework", "elytrafly", "elytraboost" -> "Flight";
                case "noclip", "scaffold", "spider", "jesus", "phase", "boatcontrol", "waterspeed" -> "Terrain";
                case "noslow", "sprint", "strafe", "step", "noweb", "speed", "movefix", "autowalk", "safewalk" -> "Ground";
                default -> "Utility";
            };
            case PLAYER -> switch (name) {
                case "autoreconnect", "autorespawn", "stashfinder", "deathcoords", "autoaccept", "autoleave", "useworldtracker" -> "Session";
                case "elytrahelper", "inventorymove", "xcarry", "chestswap", "autotool", "autoarmor" -> "Inventory";
                case "ghosthand", "airplace", "fastbreak", "fastplace", "reach", "autosign", "nointeract" -> "Blocks";
                case "freelook", "multitask", "nopush", "freecam", "mousetweaks", "clickhelper", "nodelay" -> "Controls";
                default -> "Automation";
            };
            case RENDER -> renderGroup(module);
            case OTHER -> switch (name) {
                case "suschunks", "fakeplayer", "basefinder", "nuker", "watersteal" -> "World";
                case "nameprotect", "soundblocker", "voiceassistant", "coordsmask", "discordrpc", "fpsoptimizer" -> "Social";
                case "anticheatdetect", "antivanish", "clientspoofer", "donutsmp", "flagdetector" -> "Server";
                case "antihunger", "antikostka", "inventorytweaks", "cheststealer", "antykostka", "autopotion", "inventorycleaner" -> "Items";
                default -> "Utility";
            };
        };
    }

    private static String renderGroup(Module module) {
        switch (module.getBigName()) {
            case "Hit Color":
            case "ClickEffect":
            case "Explosion Wave":
            case "Hit Effect":
            case "Critical Hit Effect":
            case "Potion Effects":
            case "Kill Effect":
            case "Hit Particles":
            case "Totem Pop":
                return "Effects";
            case "Waypoints":
            case "Storage Tracker":
            case "Block ESP":
            case "TNT Timer":
            case "Block Highlight":
            case "Logout Spots":
                return "Markers";
            case "Animations":
            case "Cross Hair":
            case "Trident HUD":
            case "Removals":
            case "Text Lyrics":
            case "HUD":
            case "Click Gui":
            case "Shulker Preview":
                return "Interface";
            case "Smooth Camera":
            case "Item Chams":
            case "Aspect Ratio":
            case "CameraClip":
            case "Blur":
            case "Zoom":
            case "ViewModel":
            case "Motion Blur":
            case "Echo Hand":
                return "View";
            case "Wet World":
            case "Chunk Animator":
            case "Custom Fog":
            case "Shader Sky":
            case "Storm Effects":
            case "Raindrops":
            case "Wind Sway":
                return "World";
            case "Ambience":
            case "Full Bright":
            case "Time":
            case "Color Grade":
            case "Saturation":
                return "Lighting";
            case "Target Esp":
            case "See Invisibles":
            case "Chams":
            case "Entity Esp":
            case "Tracers":
            case "Ghosted":
            case "Name Tag":
            case "Arrows":
                return "ESP";
            case "Trails":
            case "World Particles":
            case "Fire Flies":
            case "Trajectories":
            case "World Cubes":
            case "Jump Particles":
            case "Jump Circle":
            case "Jump Effect":
                return "Motion";
            case "End Crystals":
            case "AnimatedPet":
            case "Item Replacer":
            case "Hats":
            case "Capes":
            case "Wings":
            case "Custom Swords":
            case "BabyMod":
            case "Liquid Armor":
            case "Emotes":
                return "Models";
        }

        return "Other";
    }

    static String groupIcon(String text, Module module) {
        return switch (text) {
            case "Models", "Blocks" -> "#14";
            case "Motion" -> "#17";
            case "Automation" -> "#28";
            case "Server" -> "M";
            case "Crystals" -> "#19";
            case "Social" -> "#30";
            case "Markers" -> "#13";
            case "Interface" -> "#16";
            case "Equipment" -> "#18";
            case "Session" -> "#26";
            case "Controls" -> "#27";
            case "Effects" -> "#8";
            case "Movement", "Flight" -> "#21";
            case "Inventory" -> "#24";
            case "ESP" -> "#3";
            case "View" -> "#9";
            case "Items" -> "U";
            case "Jumps" -> "#22";
            case "Melee" -> "#48";
            case "Other" -> "#15";
            case "Traps" -> "#25";
            case "World" -> module.getCategory() == Category.OTHER ? "#29" : "#4";
            case "Terrain" -> "#23";
            case "Projectiles" -> "#20";
            case "Lighting" -> "#12";
            case "Ground" -> "B";
            default -> "#43";
        };
    }
}
