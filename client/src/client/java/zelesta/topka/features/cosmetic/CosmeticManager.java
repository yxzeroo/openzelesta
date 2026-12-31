package zelesta.topka.features.cosmetic;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.fabricmc.fabric.api.client.rendering.v1.LivingEntityFeatureRendererRegistrationCallback;
import net.minecraft.client.render.entity.PlayerEntityRenderer;
import zelesta.engine.Client;
import zelesta.topka.features.cosmetic.backpack.BackpackCosmetic;
import zelesta.topka.features.cosmetic.cape.CapeCosmetic;
import zelesta.topka.features.cosmetic.cape.CapePhysics;
import zelesta.topka.features.cosmetic.hat.HatCosmetic;
import zelesta.topka.features.cosmetic.melee.MeleeHand;
import zelesta.topka.features.cosmetic.melee.MeleeModels;
import zelesta.topka.features.cosmetic.melee.MeleeSkin;
import zelesta.topka.features.cosmetic.skin.SkinAddon;
import zelesta.topka.features.cosmetic.wings.Wing;
import zelesta.topka.features.module.api.Module;
import zelesta.topka.features.module.impl.render.Capes;
import zelesta.topka.features.module.impl.render.Chams;
import zelesta.topka.features.module.impl.render.Hats;
import zelesta.topka.features.module.impl.render.Wings;

@Environment(EnvType.CLIENT)
public final class CosmeticManager {
    private static final Map<CosmeticSlot, List<? extends Cosmetic>> CATALOG = new EnumMap<>(CosmeticSlot.class);
    private static final Map<CosmeticSlot, Cosmetic> EQUIPPED = new EnumMap<>(CosmeticSlot.class);
    private static boolean meleeFirstPerson = true;
    private static boolean meleeThirdPerson = true;
    private static float meleeViewScale = 1.0F;
    private static int inspectKey = 72;
    private static boolean patPatEnabled;
    private static int patPatKey = 86;
    private static boolean skinWheelEnabled;
    private static int skinWheelKey = 82;
    private static final CapePhysics capePhysics = new CapePhysics();

    private CosmeticManager() {
    }

    public static void init() {
        LivingEntityFeatureRendererRegistrationCallback.EVENT.register((entityType, livingEntityRenderer, registrationHelper, context) -> {
            if (livingEntityRenderer instanceof PlayerEntityRenderer playerEntityRenderer) {
                registrationHelper.register(new CosmeticFeatureRenderer(playerEntityRenderer));
            }
        });
        Client.eventHandler().subscribe(new CosmeticController());
    }

    public static List<? extends Cosmetic> catalog(CosmeticSlot cosmeticSlot) {
        return CATALOG.getOrDefault(cosmeticSlot, List.of());
    }

    public static <T extends Cosmetic> T equipped(CosmeticSlot cosmeticSlot) {
        return (T)EQUIPPED.get(cosmeticSlot);
    }

    public static boolean isEquipped(Cosmetic cosmetic) {
        return EQUIPPED.get(cosmetic.slot()) == cosmetic;
    }

    public static void toggle(Cosmetic cosmetic) {
        if (isEquipped(cosmetic)) {
            unequip(cosmetic.slot());
        } else {
            equip(cosmetic);
        }
    }

    public static void equip(Cosmetic cosmetic) {
        EQUIPPED.put(cosmetic.slot(), cosmetic);
        onEquipmentChanged(cosmetic.slot());
        disableModulesFor(cosmetic.slot());
    }

    public static void unequip(CosmeticSlot cosmeticSlot) {
        EQUIPPED.remove(cosmeticSlot);
        onEquipmentChanged(cosmeticSlot);
    }

    private static void onEquipmentChanged(CosmeticSlot cosmeticSlot) {
        if (cosmeticSlot == CosmeticSlot.CAPES) {
            capePhysics.reset();
        }

        if (cosmeticSlot == CosmeticSlot.MELEE) {
            MeleeSkin meleeSkin = equipped(CosmeticSlot.MELEE);
            MeleeModels.retainOnly(meleeSkin);
            if (meleeSkin != null) {
                MeleeModels.preload(meleeSkin);
            }

            MeleeHand.resetAll();
        }
    }

    private static void disableModulesFor(CosmeticSlot enabledInternal) {
        List<Module> modules = switch (enabledInternal) {
            case SKINS -> List.of(Chams.getInstance(), Hats.get());
            case WINGS -> List.of(Chams.getInstance(), Wings.get());
            case CAPES -> List.of(Capes.get());
            case BACKPACKS -> List.of(Chams.getInstance());
            case HATS -> List.of(Hats.get());
            default -> List.of();
        };

        for (Module module : modules) {
            if (module.isEnabled()) {
                module.setEnabled(false, true);
            }
        }
    }

    public static CapePhysics capePhysics() {
        return capePhysics;
    }

    public static boolean meleeFirstPerson() {
        return meleeFirstPerson;
    }

    public static void setMeleeFirstPerson(boolean meleeFirstPerson2) {
        meleeFirstPerson = meleeFirstPerson2;
    }

    public static boolean meleeThirdPerson() {
        return meleeThirdPerson;
    }

    public static void setMeleeThirdPerson(boolean meleeThirdPerson2) {
        meleeThirdPerson = meleeThirdPerson2;
    }

    public static float meleeViewScale() {
        return meleeViewScale;
    }

    public static void setMeleeViewScale(float meleeViewScale2) {
        meleeViewScale = Math.clamp(meleeViewScale2, 0.5F, 1.5F);
    }

    public static int inspectKey() {
        return inspectKey;
    }

    public static void setInspectKey(int inspectKey2) {
        inspectKey = inspectKey2;
    }

    public static boolean patPatEnabled() {
        return patPatEnabled;
    }

    public static void setPatPatEnabled(boolean patPatEnabled2) {
        patPatEnabled = patPatEnabled2;
    }

    public static int patPatKey() {
        return patPatKey;
    }

    public static void setPatPatKey(int patPatKey2) {
        patPatKey = patPatKey2;
    }

    public static boolean skinWheelEnabled() {
        return skinWheelEnabled;
    }

    public static void setSkinWheelEnabled(boolean skinWheelEnabled2) {
        skinWheelEnabled = skinWheelEnabled2;
    }

    public static int skinWheelKey() {
        return skinWheelKey;
    }

    public static void setSkinWheelKey(int skinWheelKey2) {
        skinWheelKey = skinWheelKey2;
    }

    public static JsonObject toJson() {
        JsonObject json = new JsonObject();
        JsonObject json2 = new JsonObject();

        for (Entry<CosmeticSlot, Cosmetic> entry : EQUIPPED.entrySet()) {
            json2.addProperty(entry.getKey().name(), entry.getValue().key());
        }

        json.add("equipped", json2);
        json.addProperty("meleeFirstPerson", meleeFirstPerson);
        json.addProperty("meleeThirdPerson", meleeThirdPerson);
        json.addProperty("meleeViewScale", meleeViewScale);
        json.addProperty("inspectKey", inspectKey);
        json.addProperty("patPatEnabled", patPatEnabled);
        json.addProperty("patPatKey", patPatKey);
        json.addProperty("skinWheelEnabled", skinWheelEnabled);
        json.addProperty("skinWheelKey", skinWheelKey);
        return json;
    }

    public static void fromJson(JsonObject json) {
        EQUIPPED.clear();
        if (json.has("equipped") && json.get("equipped").isJsonObject()) {
            for (Entry<String, JsonElement> entry : json.getAsJsonObject("equipped").entrySet()) {
                CosmeticSlot cosmeticSlot = parseSlot(entry.getKey());
                if (cosmeticSlot != null) {
                    String text = entry.getValue().getAsString();

                    for (Cosmetic cosmetic : catalog(cosmeticSlot)) {
                        if (cosmetic.key().equals(text)) {
                            EQUIPPED.put(cosmeticSlot, cosmetic);
                            break;
                        }
                    }
                }
            }
        }

        if (json.has("meleeFirstPerson")) {
            meleeFirstPerson = json.get("meleeFirstPerson").getAsBoolean();
        }

        if (json.has("meleeThirdPerson")) {
            meleeThirdPerson = json.get("meleeThirdPerson").getAsBoolean();
        }

        if (json.has("meleeViewScale")) {
            setMeleeViewScale(json.get("meleeViewScale").getAsFloat());
        }

        if (json.has("inspectKey")) {
            inspectKey = json.get("inspectKey").getAsInt();
        }

        if (json.has("patPatEnabled")) {
            patPatEnabled = json.get("patPatEnabled").getAsBoolean();
        }

        if (json.has("patPatKey")) {
            patPatKey = json.get("patPatKey").getAsInt();
        }

        if (json.has("skinWheelEnabled")) {
            skinWheelEnabled = json.get("skinWheelEnabled").getAsBoolean();
        }

        if (json.has("skinWheelKey")) {
            skinWheelKey = json.get("skinWheelKey").getAsInt();
        }

        for (CosmeticSlot cosmeticSlot2 : CosmeticSlot.values()) {
            onEquipmentChanged(cosmeticSlot2);
        }
    }

    private static CosmeticSlot parseSlot(String text) {
        for (CosmeticSlot cosmeticSlot : CosmeticSlot.values()) {
            if (cosmeticSlot.name().equals(text)) {
                return cosmeticSlot;
            }
        }

        return null;
    }

    static {
        CATALOG.put(CosmeticSlot.CAPES, CapeCosmetic.ALL);
        CATALOG.put(CosmeticSlot.WINGS, Wing.ALL);
        CATALOG.put(CosmeticSlot.BACKPACKS, BackpackCosmetic.ALL);
        CATALOG.put(CosmeticSlot.HATS, HatCosmetic.ALL);
        CATALOG.put(CosmeticSlot.SKINS, SkinAddon.ALL);
        CATALOG.put(CosmeticSlot.MELEE, MeleeSkin.ALL);
    }
}
