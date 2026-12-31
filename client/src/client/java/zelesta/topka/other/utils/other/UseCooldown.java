package zelesta.topka.other.utils.other;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.BiConsumer;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.PotionContentsComponent;
import net.minecraft.entity.effect.StatusEffect;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.registry.entry.RegistryEntry;
import zelesta.topka.other.manager.event_impl.EventUpdate;
import zelesta.topka.other.utils.annotation.IMinecraft;
import zelesta.topka.other.utils.notification.NotificationManager;

@Environment(EnvType.CLIENT)
public final class UseCooldown implements IMinecraft {
    private static final int EARLY_RELEASE_TICKS = 8;
    public static boolean debug;
    private static final UseCooldown INSTANCE = new UseCooldown();
    private static final Map<UUID, Map<Consumable, Long>> COOLDOWNS = new HashMap<>();
    private static final Map<UUID, UseState> USE_STATES = new HashMap<>();
    private static final List<BiConsumer<PlayerEntity, Consumable>> LISTENERS = new ArrayList<>();
    private static EventUpdate eventUpdate;

    private UseCooldown() {
    }

    public static void listen(BiConsumer<PlayerEntity, Consumable> biConsumer) {
        LISTENERS.add(biConsumer);
    }

    public static void tick(EventUpdate event) {
        if (event != eventUpdate) {
            eventUpdate = event;
            if (mc.player != null && mc.world != null) {
                Set<UUID> set = new HashSet<>();

                for (PlayerEntity player : mc.world.getPlayers()) {
                    if (player != mc.player) {
                        set.add(player.getUuid());
                        UseState ifAbsent = USE_STATES.computeIfAbsent(player.getUuid(), uuid -> new UseState());
                        boolean usingItem = player.isUsingItem();
                        if (usingItem && !ifAbsent.active) {
                            ItemStack activeItem = player.getActiveItem();
                            if (activeItem.isEmpty()) {
                                activeItem = player.getMainHandStack();
                            }

                            if (activeItem.isEmpty()) {
                                activeItem = player.getOffHandStack();
                            }

                            ifAbsent.stack = activeItem.copy();
                            ifAbsent.ticks = 0;
                        }

                        if (usingItem) {
                            ifAbsent.ticks++;
                        }

                        if (!usingItem && ifAbsent.active) {
                            int i = ifAbsent.stack.isEmpty() ? 0 : ifAbsent.stack.getMaxUseTime(player);
                            if (debug && i > 0) {
                                NotificationManager.send(
                                    player.getName().getString()
                                        + ": "
                                        + ifAbsent.stack.getItem().getName().getString()
                                        + " "
                                        + ifAbsent.ticks
                                        + "/"
                                        + i,
                                    NotificationManager.Type.INFO
                                );
                            }

                            if (i > 0 && ifAbsent.ticks >= i - EARLY_RELEASE_TICKS) {
                                onItemConsumed(player, ifAbsent.stack);
                            }

                            ifAbsent.stack = ItemStack.EMPTY;
                            ifAbsent.ticks = 0;
                        }

                        ifAbsent.active = usingItem;
                    }
                }

                USE_STATES.keySet().retainAll(set);
                cleanup();
            }
        }
    }

    private static void onItemConsumed(PlayerEntity player, ItemStack stack) {
        if (stack.isOf(Items.ENCHANTED_GOLDEN_APPLE)) {
            trigger(player, Consumable.NOTCH);
        } else if (stack.isOf(Items.GOLDEN_APPLE)) {
            trigger(player, Consumable.GAPPLE);
        } else if (stack.isOf(Items.CHORUS_FRUIT)) {
            trigger(player, Consumable.CHORUS);
        } else if (stack.isOf(Items.DRIED_KELP)) {
            trigger(player, Consumable.KELP);
        } else if (stack.isOf(Items.NETHERITE_SCRAP)) {
            trigger(player, Consumable.SCRAP);
        } else if (stack.isOf(Items.POTION)) {
            PotionContentsComponent potionContentsComponent = stack.get(DataComponentTypes.POTION_CONTENTS);
            if (potionContentsComponent == null) {
                return;
            }

            for (StatusEffectInstance effect : potionContentsComponent.getEffects()) {
                if (effect.getEffectType().value() == StatusEffects.INSTANT_HEALTH.value()) {
                    trigger(player, Consumable.HEAL);
                }

                if (effect.getEffectType().value() == StatusEffects.NAUSEA.value()) {
                    trigger(player, Consumable.NAUSEA);
                }
            }
        }
    }

    public static void trigger(PlayerEntity player, Consumable type) {
        COOLDOWNS.computeIfAbsent(player.getUuid(), uuid -> new EnumMap<>(Consumable.class))
            .put(type, System.currentTimeMillis() + type.seconds * 1000L);

        for (BiConsumer<PlayerEntity, Consumable> biConsumer : LISTENERS) {
            biConsumer.accept(player, type);
        }
    }

    public static int remaining(UUID uuid, Consumable type) {
        if (uuid == null) {
            return 0;
        } else {
            Map<Consumable, Long> map = COOLDOWNS.get(uuid);
            if (map == null) {
                return 0;
            } else {
                Long l = map.get(type);
                return l == null ? 0 : (int)Math.max(0.0, Math.ceil((l - System.currentTimeMillis()) / 1000.0));
            }
        }
    }

    public static Map<Consumable, Long> of(UUID uuid) {
        Map map = uuid == null ? null : COOLDOWNS.get(uuid);
        return map == null ? Map.of() : map;
    }

    public static int players() {
        return COOLDOWNS.size();
    }

    public static String format(int i) {
        return String.format("%d:%02d", i / 60, i % 60);
    }

    private static void cleanup() {
        long currentTimeMillis = System.currentTimeMillis();
        COOLDOWNS.values().forEach(map -> map.values().removeIf(l -> l <= currentTimeMillis));
        COOLDOWNS.entrySet().removeIf(entry -> entry.getValue().isEmpty());
    }

    public static void clear() {
        COOLDOWNS.clear();
        USE_STATES.clear();
    }

    @Environment(EnvType.CLIENT)
    private static class UseState {
        boolean active;
        ItemStack stack = ItemStack.EMPTY;
        int ticks;
    }

    @Environment(EnvType.CLIENT)
    public static enum Type {
        STRENGTH("Strength", StatusEffects.STRENGTH, -43691),
        SPEED("Speed", StatusEffects.SPEED, -11141121),
        RESISTANCE("Resistance", StatusEffects.RESISTANCE, -7829249),
        REGENERATION("Regen", StatusEffects.REGENERATION, -43521),
        FIRE_RESISTANCE("Fire Resistance", StatusEffects.FIRE_RESISTANCE, -22016),
        ABSORPTION("Absorption", StatusEffects.ABSORPTION, -171);

        public final String label;
        public final RegistryEntry<StatusEffect> effect;
        public final int color;

        private Type(String label, RegistryEntry<StatusEffect> effect, int color) {
            this.label = label;
            this.effect = effect;
            this.color = color;
        }
    }

    @Environment(EnvType.CLIENT)
    public static enum Consumable {
        NOTCH("Enchanted", 150, Items.ENCHANTED_GOLDEN_APPLE),
        GAPPLE("Healing", 30, Items.GOLDEN_APPLE),
        HEAL("Healing", 20, Items.POTION),
        NAUSEA("Nausea", 60, Items.POTION),
        CHORUS("Chorus", 20, Items.CHORUS_FRUIT),
        KELP("Plate", 20, Items.DRIED_KELP),
        SCRAP("Trap", 15, Items.NETHERITE_SCRAP);

        public final String label;
        public final int seconds;
        public final Item icon;

        private Consumable(String label, int seconds, Item icon) {
            this.label = label;
            this.seconds = seconds;
            this.icon = icon;
        }
    }
}
